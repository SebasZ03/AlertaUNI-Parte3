begin;
alter table public.post add column archived boolean not null default false;

-- El archivo organiza el muro del docente sin retirar el acceso de los alumnos.
create or replace view public.posts_view with (security_invoker=true) as
 select p.post_id,p.request_id,p.course_catalog_id,p.author_id,p.title,p.content,
 p.is_private,p.receiver_private,p.allow_comments,p.created_at,
 u.firstname||' '||u.surname as author_name,u.user_type as author_type,u.email,
 c.course_code,c.course_name,p.comment_count as count_comments,
 to_char(p.created_at at time zone 'UTC','YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as published,
 p.archived,
 (select r.firstname||' '||r.surname from public.user_profile r
   where r.user_profile_id=p.receiver_private and p.author_id=auth.uid()) as recipient_name
 from public.post p join public.user_profile u on u.user_profile_id=p.author_id
 join public.course_catalog_view c using(course_catalog_id);

create function public.manage_announcement(p_id bigint,p_action text)
returns void language plpgsql security definer set search_path='' as $$
begin
  if p_action is null or p_action not in ('archive','restore','close','open') then
    raise exception using errcode='22023',message='INVALID_ACTION';
  end if;
  update public.post set
    archived=case p_action when 'archive' then true when 'restore' then false else archived end,
    allow_comments=case p_action when 'open' then true when 'close' then false else allow_comments end
    where post_id=p_id and author_id=auth.uid() and private.owns_course(course_catalog_id);
  if not found then raise exception using errcode='42501',message='POST_FORBIDDEN'; end if;
end $$;
revoke all on function public.manage_announcement(bigint,text) from public,anon;
grant execute on function public.manage_announcement(bigint,text) to authenticated;
commit;
