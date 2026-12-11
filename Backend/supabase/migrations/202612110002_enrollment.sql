begin;
-- Las vistas de catálogo son visibles para matriculados. El PIN solo lo lee el titular.
create table private.course_invite (
  course_id text primary key references public.course_catalog on delete cascade,
  code text unique not null check(code ~ '^[A-Z0-9]{6}$')
);
revoke all on private.course_invite from public,anon,authenticated;

create function public.course_invite(p_course text,p_action text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare pin text; enabled boolean;
begin
  select class_code_enable into enabled from public.course_catalog
    where course_catalog_id=p_course and professor_id=auth.uid() and status=1
      and private.active_role()=1 for update;
  if not found then raise exception using errcode='42501',message='COURSE_FORBIDDEN'; end if;
  select code into pin from private.course_invite where course_id=p_course;
  if p_action='rotate' or (p_action='open' and pin is null) then
    loop
      pin := (select string_agg(substr('23456789ABCDEFGHJKLMNPQRSTUVWXYZ',
        (get_byte(uuid_send(gen_random_uuid()),0)%32)+1,1),'') from generate_series(1,6));
      exit when not exists(select from private.course_invite where code=pin);
    end loop;
    insert into private.course_invite values(p_course,pin)
      on conflict(course_id) do update set code=excluded.code;
  end if;
  if p_action in ('open','close','rotate') then
    enabled := p_action <> 'close';
    update public.course_catalog set class_code_enable=enabled where course_catalog_id=p_course;
  elsif p_action is distinct from 'read' then
    raise exception using errcode='22023',message='INVALID_ACTION';
  end if;
  return jsonb_build_object('code',pin,'enabled',enabled);
end $$;

-- La confirmación vuelve a validar el PIN bajo el mismo bloqueo que la rotación.
create function public.course_by_code(p_code text,p_confirm_course text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare cid text; result jsonb; joined timestamptz;
begin
  if private.active_role() is distinct from 2 then
    raise exception using errcode='42501',message='STUDENT_REQUIRED';
  end if;
  select course_id into cid from private.course_invite where code=upper(trim(p_code));
  perform 1 from public.course_catalog where course_catalog_id=cid and status=1
    and class_code_enable for share;
  if not found or not exists(select from private.course_invite where course_id=cid and code=upper(trim(p_code)))
    or (p_confirm_course is not null and cid<>p_confirm_course) then
    return null;
  end if;
  if p_confirm_course is null then
    select to_jsonb(t) into result from (
      select c.course_catalog_id,c.course_id,s.code course_code,s.name course_name,
        c.semester,c.course_type,c.group_type,u.firstname,u.surname,'' as email,
        exists(select from public.student_enrollment where student_id=auth.uid() and course_catalog_id=cid) as enrolled
      from public.course_catalog c join public.course s using(course_id)
      join public.user_profile u on u.user_profile_id=c.professor_id where c.course_catalog_id=cid
    ) t;
    return result;
  end if;
  insert into public.student_enrollment(student_id,course_catalog_id) values(auth.uid(),cid)
    on conflict do nothing returning created_at into joined;
  return jsonb_build_object('already',joined is null);
end $$;
revoke all on function public.course_invite(text,text),public.course_by_code(text,text) from public,anon;
grant execute on function public.course_invite(text,text),public.course_by_code(text,text) to authenticated;
commit;
