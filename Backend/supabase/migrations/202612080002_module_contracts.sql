-- Additive completion of the module contract. Do not replay migration 001.
begin;
alter table public.post add column comment_count integer not null default 0 check(comment_count>=0);
update public.post p set comment_count=(select count(*) from public.comment c where c.post_id=p.post_id);

create function private.update_comment_count() returns trigger
language plpgsql security definer set search_path='' as $$
begin
  if tg_op='DELETE' or (tg_op='UPDATE' and old.post_id<>new.post_id) then
    update public.post set comment_count=greatest(0,comment_count-1) where post_id=old.post_id;
  end if;
  if tg_op='INSERT' or (tg_op='UPDATE' and old.post_id<>new.post_id) then
    update public.post set comment_count=comment_count+1 where post_id=new.post_id;
  end if;
  return null;
end;
$$;
revoke all on function private.update_comment_count() from public,anon,authenticated;
create trigger comment_count_changed after insert or delete or update of post_id on public.comment
for each row execute function private.update_comment_count();

-- Preserve the existing view's column names, types and positions exactly.
create or replace view public.posts_view with (security_invoker=true) as
 select p.post_id,p.request_id,p.course_catalog_id,p.author_id,p.title,p.content,
 p.is_private,p.receiver_private,p.allow_comments,p.created_at,
 u.firstname||' '||u.surname as author_name,u.user_type as author_type,u.email,
 c.course_code,c.course_name,p.comment_count as count_comments,
 to_char(p.created_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as published
 from public.post p join public.user_profile u on u.user_profile_id=p.author_id
 join public.course_catalog_view c using(course_catalog_id);

alter table public.notification_outbox add column lease_token uuid;
alter table public.notification_outbox add column lease_expires_at timestamptz;
create index outbox_expired_lease on public.notification_outbox(lease_expires_at) where status='processing';

-- Trusted FCM worker only: bounded claim, SKIP LOCKED and fencing token.
create function public.claim_notification_events(p_limit integer default 10)
returns setof public.notification_outbox language plpgsql security definer set search_path='' as $$
begin
  if p_limit is null or p_limit not between 1 and 50 then
    raise exception using errcode='22023',message='INVALID_BATCH_SIZE'; end if;
  -- A crashed eighth attempt must not stay processing forever.
  update public.notification_outbox set status='failed',next_attempt_at='infinity',
    lease_token=null,lease_expires_at=null,locked_at=null,last_error='MAX_ATTEMPTS'
  where status='processing' and lease_expires_at<=now() and attempts>=8;
  return query
    with candidates as (
      select event_id from public.notification_outbox
      where attempts<8 and (
        (status in ('pending','failed') and next_attempt_at<=now()) or
        (status='processing' and lease_expires_at<=now()))
      order by next_attempt_at,event_id for update skip locked limit p_limit
    )
    update public.notification_outbox o set status='processing',attempts=o.attempts+1,
      locked_at=now(),lease_token=gen_random_uuid(),lease_expires_at=now()+interval '2 minutes'
    from candidates c where o.event_id=c.event_id returning o.*;
end;
$$;

create function public.prepare_notification_deliveries(p_event_id bigint,p_lease_token uuid)
returns table(installation_id uuid,fcm_token text) language plpgsql security definer set search_path='' as $$
declare target_post bigint;
begin
  select post_id into target_post from public.notification_outbox
  where event_id=p_event_id and status='processing' and lease_token=p_lease_token
    and lease_expires_at>now() for update;
  if not found then raise exception using errcode='42501',message='LEASE_LOST'; end if;
  insert into public.notification_delivery(event_id,installation_id)
    select p_event_id,r.installation_id from public.notification_recipients(target_post) r
    on conflict do nothing;
  return query
    select r.installation_id,r.fcm_token from public.notification_recipients(target_post) r
    join public.notification_delivery d on d.installation_id=r.installation_id and d.event_id=p_event_id
    where d.status<>'sent';
end;
$$;

create function public.record_notification_delivery(p_event_id bigint,p_lease_token uuid,
 p_installation_id uuid,p_success boolean,p_provider_message_id text default null,p_error text default null)
returns boolean language plpgsql security definer set search_path='' as $$
begin
  if p_success is null then raise exception using errcode='22023',message='RESULT_REQUIRED'; end if;
  perform 1 from public.notification_outbox where event_id=p_event_id and status='processing'
    and lease_token=p_lease_token and lease_expires_at>now() for update;
  if not found then raise exception using errcode='42501',message='LEASE_LOST'; end if;
  update public.notification_delivery set status=case when p_success then 'sent' else 'failed' end,
    attempts=attempts+1,provider_message_id=left(p_provider_message_id,500),
    last_error=case when p_success then null else left(p_error,1000) end,
    sent_at=case when p_success then now() else null end
  where event_id=p_event_id and installation_id=p_installation_id and status<>'sent';
  return exists(select 1 from public.notification_delivery
    where event_id=p_event_id and installation_id=p_installation_id);
end;
$$;

create function public.finish_notification_event(p_event_id bigint,p_lease_token uuid,
 p_success boolean,p_error text default null,p_retryable boolean default true)
returns boolean language plpgsql security definer set search_path='' as $$
begin
  if p_success is null or p_retryable is null then
    raise exception using errcode='22023',message='RESULT_REQUIRED'; end if;
  update public.notification_outbox set status=case when p_success then 'sent' else 'failed' end,
    last_error=case when p_success then null else left(p_error,1000) end,
    next_attempt_at=case when p_success then next_attempt_at
      when not p_retryable or attempts>=8 then 'infinity'::timestamptz
      else now()+make_interval(secs=>least(3600,30*power(2,attempts-1))::integer) end,
    locked_at=null,lease_token=null,lease_expires_at=null
  where event_id=p_event_id and status='processing' and lease_token=p_lease_token
    and lease_expires_at>now();
  return found;
end;
$$;

revoke all on function public.claim_notification_events(integer),
 public.prepare_notification_deliveries(bigint,uuid),
 public.record_notification_delivery(bigint,uuid,uuid,boolean,text,text),
 public.finish_notification_event(bigint,uuid,boolean,text,boolean) from public,anon,authenticated;
grant execute on function public.claim_notification_events(integer),
 public.prepare_notification_deliveries(bigint,uuid),
 public.record_notification_delivery(bigint,uuid,uuid,boolean,text,text),
 public.finish_notification_event(bigint,uuid,boolean,text,boolean) to service_role;
commit;
