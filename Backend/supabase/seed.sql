-- Administrative preparation. No passwords or invented Google credentials.
-- Safe to rerun. Run BEFORE creating the two Auth users, then rerun afterward.
begin;
insert into private.account_allowlist(email,user_type,firstname,surname,student_code) values
 ('esuarezlo@unsa.edu.pe',1,'Docente','Evaluación',null),
 ('esuarezlo@gmail.com',2,'Estudiante','Evaluación','EVALUACION-001')
on conflict(email) do nothing;

-- Also handles accounts created before this migration / allowlist.
select private.provision_approved_account(u.id,u.email,u.email_confirmed_at)
from auth.users u join private.account_allowlist a on a.email=lower(u.email) where a.enabled;

insert into public.course(course_id,code,name)
values('IDNP','IDNP','Introducción al Desarrollo de Nuevas Plataformas') on conflict do nothing;
insert into public.course_catalog(course_catalog_id,course_id,professor_id,semester,course_type,group_type)
select 'IDNP-2026B-A','IDNP',p.professor_id,'2026-B','TEORIA','A'
from public.professor p join public.user_profile u on u.user_profile_id=p.professor_id
where u.email='esuarezlo@unsa.edu.pe' on conflict do nothing;
insert into public.student_enrollment(student_id,course_catalog_id)
select s.student_id,c.course_catalog_id from public.student s
join public.user_profile u on u.user_profile_id=s.student_id
cross join public.course_catalog c
where u.email='esuarezlo@gmail.com' and c.course_catalog_id='IDNP-2026B-A'
on conflict do nothing;
commit;
