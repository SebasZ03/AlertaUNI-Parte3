-- AlertaUNI Parte 3. PostgreSQL 15+ / Supabase. Apply once, in order.
begin;
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
grant usage on schema private to authenticated;

-- Administration only. A Google claim / Android form never grants a role.
create table private.account_allowlist (
  email text primary key check (email = lower(trim(email))),
  user_type smallint not null check (user_type in (1,2)),
  firstname text not null,
  surname text not null default '',
  student_code text unique,
  enabled boolean not null default true,
  check (user_type <> 2 or student_code is not null)
);
-- No client policies: only the owner / trusted administration may use this list.
alter table private.account_allowlist enable row level security;
create table public.user_profile (
  user_profile_id uuid primary key references auth.users(id) on delete cascade,
  email text not null unique,
  firstname text not null,
  surname text not null default '',
  user_type smallint not null check (user_type in (1,2)),
  status smallint not null default 1 check (status in (0,1)),
  is_full_profile boolean not null default true,
  created_at timestamptz not null default now()
);
create table public.student (
  student_id uuid primary key references public.user_profile on delete cascade,
  codigo text not null unique
);
create table public.professor (
  professor_id uuid primary key references public.user_profile on delete cascade
);
create table public.course (
  course_id text primary key,
  code text not null unique,
  name text not null check (length(trim(name)) > 0)
);
create table public.course_catalog (
  course_catalog_id text primary key,
  course_id text not null references public.course,
  professor_id uuid not null references public.professor,
  semester text not null,
  course_type text not null default 'TEORIA',
  group_type text not null default 'A',
  status smallint not null default 1 check (status in (0,1)),
  class_code text unique,
  class_code_enable boolean not null default false,
  unique(course_id,semester,course_type,group_type)
);
create table public.student_enrollment (
  student_id uuid not null references public.student on delete cascade,
  course_catalog_id text not null references public.course_catalog on delete cascade,
  created_at timestamptz not null default now(),
  primary key(student_id,course_catalog_id)
);
create index enrollment_course on public.student_enrollment(course_catalog_id,student_id);
create index catalog_professor on public.course_catalog(professor_id);

create table public.post (
  post_id bigint generated always as identity primary key,
  request_id uuid not null,
  course_catalog_id text not null references public.course_catalog,
  author_id uuid not null references public.professor,
  title text not null check (length(trim(title)) between 1 and 200),
  content text not null check (length(trim(content)) between 1 and 20000),
  is_private boolean not null default false,
  receiver_private uuid references public.student,
  allow_comments boolean not null default true,
  created_at timestamptz not null default now(),
  unique(author_id,request_id),
  check (is_private = (receiver_private is not null))
);
create index post_course_order on public.post(course_catalog_id,created_at desc,post_id desc);
create index post_private_recipient on public.post(receiver_private) where is_private;
create table public.comment (
  comment_id bigint generated always as identity primary key,
  post_id bigint not null references public.post on delete cascade,
  author_id uuid not null references public.user_profile,
  request_id uuid not null,
  content text not null check (length(trim(content)) between 1 and 5000),
  created_at timestamptz not null default now(),
  unique(author_id,request_id)
);
create index comment_post_order on public.comment(post_id,created_at,comment_id);
create table public.device_registration (
  installation_id uuid primary key,
  user_id uuid not null references public.user_profile on delete cascade,
  fcm_token text not null unique check (length(fcm_token) between 20 and 4096),
  updated_at timestamptz not null default now()
);
create index device_user on public.device_registration(user_id);
-- Only the future trusted FCM sender (member 4) may access these tables.
create table public.notification_outbox (
  event_id bigint generated always as identity primary key,
  post_id bigint not null unique references public.post on delete cascade,
  status text not null default 'pending' check (status in ('pending','processing','sent','failed')),
  attempts integer not null default 0 check (attempts >= 0),
  next_attempt_at timestamptz not null default now(),
  locked_at timestamptz,
  last_error text,
  created_at timestamptz not null default now()
);
create index outbox_pending on public.notification_outbox(next_attempt_at) where status in ('pending','failed');
create table public.notification_delivery (
  event_id bigint not null references public.notification_outbox on delete cascade,
  installation_id uuid not null references public.device_registration on delete cascade,
  status text not null default 'pending' check (status in ('pending','sent','failed')),
  attempts integer not null default 0,
  provider_message_id text,
  last_error text,
  sent_at timestamptz,
  primary key(event_id,installation_id)
);

-- These fixed-purpose helpers avoid recursive RLS; no caller-supplied user ID.
create function private.active_role() returns smallint
language sql stable security definer set search_path = '' as $$
  select user_type from public.user_profile
  where user_profile_id = auth.uid() and status = 1 and is_full_profile;
$$;
create function private.owns_course(p_course text) returns boolean
language sql stable security definer set search_path = '' as $$
  select private.active_role() = 1 and exists (
    select 1 from public.course_catalog where course_catalog_id=p_course
    and professor_id=auth.uid() and status=1);
$$;
create function private.has_course(p_course text) returns boolean
language sql stable security definer set search_path = '' as $$
  select coalesce(private.owns_course(p_course),false) or
    (private.active_role()=2 and exists (
      select 1 from public.student_enrollment e join public.course_catalog c using(course_catalog_id)
      where e.student_id=auth.uid() and e.course_catalog_id=p_course and c.status=1));
$$;
create function private.can_read_post(p_post bigint) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists(select 1 from public.post p where p.post_id=p_post
    and private.has_course(p.course_catalog_id)
    and (not p.is_private or p.author_id=auth.uid() or p.receiver_private=auth.uid()));
$$;
create function private.can_read_profile(p_user uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select private.active_role() is not null and (
    p_user=auth.uid() or exists (
      select 1 from public.course_catalog c
      where private.has_course(c.course_catalog_id) and c.professor_id=p_user
    ) or exists (
      select 1 from public.student_enrollment e
      where e.student_id=p_user and private.owns_course(e.course_catalog_id)
    ) or exists (
      select 1 from public.comment c where c.author_id=p_user and private.can_read_post(c.post_id)
    ));
$$;

-- Approved, verified identities only. Never read user_metadata for authorization.
create function private.provision_approved_account(p_id uuid,p_email text,p_verified timestamptz) returns void
language plpgsql security definer set search_path = '' as $$
declare a private.account_allowlist%rowtype;
begin
  if p_verified is null then return; end if;
  select * into a from private.account_allowlist where email=lower(p_email) and enabled;
  if not found then return; end if;
  insert into public.user_profile(user_profile_id,email,firstname,surname,user_type)
  values(p_id,lower(p_email),a.firstname,a.surname,a.user_type)
  on conflict(user_profile_id) do nothing;
  if a.user_type=1 then
    insert into public.professor values(p_id) on conflict do nothing;
  else
    insert into public.student values(p_id,a.student_code) on conflict do nothing;
  end if;
end;
$$;
create function private.sync_approved_account() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  -- Changing an authenticated identity's email never transfers its old role.
  if tg_op='UPDATE' and old.email is distinct from new.email then
    update public.user_profile set status=0 where user_profile_id=new.id;
    return new;
  end if;
  perform private.provision_approved_account(new.id,new.email,new.email_confirmed_at);
  return new;
end;
$$;
create trigger on_approved_auth_user after insert or update of email_confirmed_at,email
  on auth.users for each row execute function private.sync_approved_account();

-- SELECT is available for authorized Realtime / PostgREST consumers.
-- All client mutations use the narrow RPCs below; no arbitrary role changes.
alter table public.user_profile enable row level security;
alter table public.student enable row level security;
alter table public.professor enable row level security;
alter table public.course enable row level security;
alter table public.course_catalog enable row level security;
alter table public.student_enrollment enable row level security;
alter table public.post enable row level security;
alter table public.comment enable row level security;
alter table public.device_registration enable row level security;
alter table public.notification_outbox enable row level security;
alter table public.notification_delivery enable row level security;
create policy profile_read on public.user_profile for select to authenticated
  using(private.can_read_profile(user_profile_id));
create policy student_read on public.student for select to authenticated
  using(private.can_read_profile(student_id));
create policy professor_read on public.professor for select to authenticated
  using(private.can_read_profile(professor_id));
create policy course_read on public.course for select to authenticated
  using(exists(select 1 from public.course_catalog c where c.course_id=course.course_id));
create policy catalog_read on public.course_catalog for select to authenticated
  using(private.has_course(course_catalog_id));
create policy enrollment_read on public.student_enrollment for select to authenticated
  using((student_id=auth.uid() and private.has_course(course_catalog_id)) or private.owns_course(course_catalog_id));
create policy post_read on public.post for select to authenticated using(private.can_read_post(post_id));
create policy comment_read on public.comment for select to authenticated using(private.can_read_post(post_id));
create policy device_read on public.device_registration for select to authenticated
  using(user_id=auth.uid() and private.active_role() is not null);

revoke all on public.user_profile, public.student, public.professor, public.course,
  public.course_catalog, public.student_enrollment, public.post, public.comment,
  public.device_registration, public.notification_outbox, public.notification_delivery
  from anon, authenticated;
grant select on public.user_profile, public.student, public.professor, public.course,
  public.course_catalog, public.student_enrollment, public.post, public.comment,
  public.device_registration to authenticated;
grant all on public.user_profile, public.student, public.professor, public.course,
  public.course_catalog, public.student_enrollment, public.post, public.comment,
  public.device_registration, public.notification_outbox, public.notification_delivery to service_role;
grant usage,select on all sequences in schema public to service_role;

-- INVOKER views keep RLS, including comments and private posts.
create view public.course_catalog_view with (security_invoker=true) as
 select c.*,s.code as course_code,s.name as course_name from public.course_catalog c
 join public.course s using(course_id);
create view public.student_enrollment_view with (security_invoker=true) as
 select c.*,p.firstname,p.surname,p.email from public.course_catalog_view c
 join public.user_profile p on p.user_profile_id=c.professor_id;
create view public.student_course_view with (security_invoker=true) as
 select e.course_catalog_id,e.student_id,s.codigo,p.firstname,p.surname,p.email
 from public.student_enrollment e join public.student s using(student_id)
 join public.user_profile p on p.user_profile_id=e.student_id;
create view public.posts_view with (security_invoker=true) as
 select p.*,u.firstname||' '||u.surname as author_name,u.user_type as author_type,u.email,
 c.course_code,c.course_name,
 (select count(*)::integer from public.comment x where x.post_id=p.post_id) as count_comments,
 to_char(p.created_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as published
 from public.post p join public.user_profile u on u.user_profile_id=p.author_id
 join public.course_catalog_view c using(course_catalog_id);
create view public.comments_view with (security_invoker=true) as
 select c.comment_id as id,c.*,u.firstname||' '||u.surname as author_name,u.email,
 u.user_type as author_type,p.is_private,
 to_char(c.created_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as published_date
 from public.comment c join public.user_profile u on u.user_profile_id=c.author_id
 join public.post p using(post_id);
revoke all on public.course_catalog_view,public.student_enrollment_view,public.student_course_view,
 public.posts_view,public.comments_view from anon,authenticated;
grant select on public.course_catalog_view,public.student_enrollment_view,public.student_course_view,
 public.posts_view,public.comments_view to authenticated,service_role;

-- Compatibility with the teacher's GET_POSTS call. Parameters narrow access only.
create function public.get_posts_fun(course_ids text[],receiver_sender uuid)
returns setof public.posts_view language sql stable security invoker set search_path='' as $$
 select * from public.posts_view where auth.uid()=receiver_sender
 and course_catalog_id=any(course_ids) order by created_at desc,post_id desc;
$$;

create function public.publish_post(p_request_id uuid,p_course_catalog_id text,p_title text,
 p_content text,p_is_private boolean default false,p_receiver_private uuid default null,
 p_allow_comments boolean default true)
returns public.post language plpgsql security definer set search_path='' as $$
declare result public.post;
begin
  if not coalesce(private.owns_course(p_course_catalog_id),false) then
    raise exception using errcode='42501',message='COURSE_FORBIDDEN';
  end if;
  if p_request_id is null then raise exception using errcode='22023',message='REQUEST_ID_REQUIRED'; end if;
  if p_is_private is null or p_is_private <> (p_receiver_private is not null) then
    raise exception using errcode='22023',message='INVALID_RECIPIENT';
  end if;
  if p_is_private and not exists(select 1 from public.student_enrollment e
    join public.user_profile u on u.user_profile_id=e.student_id
    where e.course_catalog_id=p_course_catalog_id and e.student_id=p_receiver_private
    and u.status=1 and u.user_type=2) then
    raise exception using errcode='42501',message='RECIPIENT_NOT_ENROLLED';
  end if;
  insert into public.post(request_id,course_catalog_id,author_id,title,content,is_private,
    receiver_private,allow_comments)
  values(p_request_id,p_course_catalog_id,auth.uid(),trim(p_title),trim(p_content),p_is_private,
    p_receiver_private,p_allow_comments)
  on conflict(author_id,request_id) do nothing returning * into result;
  if result.post_id is null then
    select * into result from public.post where author_id=auth.uid() and request_id=p_request_id;
    if row(result.course_catalog_id,result.title,result.content,result.is_private,
       result.receiver_private,result.allow_comments) is distinct from
       row(p_course_catalog_id,trim(p_title),trim(p_content),p_is_private,p_receiver_private,p_allow_comments) then
      raise exception using errcode='22023',message='IDEMPOTENCY_CONFLICT';
    end if;
  end if;
  return result;
end;
$$;
create function public.add_comment(p_post_id bigint,p_content text,p_request_id uuid)
returns public.comment language plpgsql security definer set search_path='' as $$
declare result public.comment;
begin
  if not private.can_read_post(p_post_id) then
    raise exception using errcode='42501',message='POST_FORBIDDEN'; end if;
  if not (select allow_comments from public.post where post_id=p_post_id) then
    raise exception using errcode='42501',message='COMMENTS_DISABLED'; end if;
  insert into public.comment(post_id,author_id,content,request_id)
  values(p_post_id,auth.uid(),trim(p_content),p_request_id)
  on conflict(author_id,request_id) do nothing returning * into result;
  if result.comment_id is null then
    select * into result from public.comment where author_id=auth.uid() and request_id=p_request_id;
    if result.post_id<>p_post_id or result.content<>trim(p_content) then
      raise exception using errcode='22023',message='IDEMPOTENCY_CONFLICT'; end if;
  end if;
  return result;
end;
$$;
create function public.register_device(p_installation_id uuid,p_fcm_token text)
returns void language plpgsql security definer set search_path='' as $$
begin
  if private.active_role() is null then raise exception using errcode='42501',message='PROFILE_REQUIRED'; end if;
  -- Rebind the installation atomically on account switch. No token is returned.
  delete from public.device_registration where installation_id=p_installation_id or fcm_token=p_fcm_token;
  insert into public.device_registration values(p_installation_id,auth.uid(),p_fcm_token,now());
end;
$$;
create function public.unregister_device(p_installation_id uuid)
returns void language sql security definer set search_path='' as $$
 delete from public.device_registration where installation_id=p_installation_id and user_id=auth.uid();
$$;
create function public.update_my_profile(p_firstname text,p_surname text)
returns public.user_profile language plpgsql security definer set search_path='' as $$
declare result public.user_profile;
begin
  if private.active_role() is null then raise exception using errcode='42501',message='PROFILE_REQUIRED'; end if;
  if p_firstname is null or length(trim(p_firstname)) not between 1 and 100
     or p_surname is null or length(trim(p_surname))>100 then
    raise exception using errcode='22023',message='INVALID_NAME'; end if;
  update public.user_profile set firstname=trim(p_firstname),surname=trim(p_surname)
  where user_profile_id=auth.uid() returning * into result;
  return result;
end;
$$;
create function private.queue_post_notification() returns trigger
language plpgsql security definer set search_path='' as $$
begin
  insert into public.notification_outbox(post_id) values(new.post_id);
  return new;
end;
$$;
create trigger post_notification after insert on public.post
for each row execute function private.queue_post_notification();

-- RPC used by the trusted sender: audience is derived here, never from Android.
create function public.notification_recipients(p_post_id bigint)
returns table(installation_id uuid,fcm_token text,user_id uuid)
language sql stable security definer set search_path='' as $$
 select d.installation_id,d.fcm_token,d.user_id from public.device_registration d
 join public.user_profile u on u.user_profile_id=d.user_id and u.status=1 and u.is_full_profile
 join public.post p on p.post_id=p_post_id
 join public.course_catalog c on c.course_catalog_id=p.course_catalog_id and c.status=1
 where d.user_id=p.author_id or
 (u.user_type=2 and exists(select 1 from public.student_enrollment e
   where e.student_id=d.user_id and e.course_catalog_id=p.course_catalog_id)
   and (not p.is_private or p.receiver_private=d.user_id));
$$;
revoke all on all functions in schema private from public,anon,authenticated;
grant execute on function private.active_role(),private.owns_course(text),private.has_course(text),
 private.can_read_post(bigint),private.can_read_profile(uuid) to authenticated;
revoke all on function public.get_posts_fun(text[],uuid),
 public.publish_post(uuid,text,text,text,boolean,uuid,boolean),public.add_comment(bigint,text,uuid),
 public.register_device(uuid,text),public.unregister_device(uuid),public.update_my_profile(text,text),public.notification_recipients(bigint)
 from public,anon,authenticated;
grant execute on function public.get_posts_fun(text[],uuid),
 public.publish_post(uuid,text,text,text,boolean,uuid,boolean),public.add_comment(bigint,text,uuid),
 public.register_device(uuid,text),public.unregister_device(uuid),public.update_my_profile(text,text) to authenticated;
grant execute on function public.notification_recipients(bigint) to service_role;

-- Supabase creates this publication. Local PostgreSQL tests create it too.
do $$ begin
  if exists(select 1 from pg_publication where pubname='supabase_realtime') then
    alter publication supabase_realtime add table public.post,public.comment;
  end if;
end $$;
commit;
