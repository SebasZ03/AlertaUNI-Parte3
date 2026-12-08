-- Optional hosted team fixture, not a schema migration. Safe to rerun.
-- Run before creating the eight Auth users, then once more afterward.
-- Contains no passwords. Preserves the two evaluation accounts and their IDs.
begin;

insert into private.account_allowlist(email,user_type,firstname,surname,student_code)
select format('%s%s@example.com',r.prefix,i),r.user_type,r.firstname,
       format('Integrante %s',i),case when r.user_type=2 then format('PRUEBA-2026B-%s',i) end
from generate_series(1,4) i
cross join (values ('docente',1::smallint,'Docente'),('estudiante',2::smallint,'Estudiante'))
  r(prefix,user_type,firstname)
on conflict(email) do nothing;

-- Abort rather than silently accepting an existing identity with another role.
do $check$
begin
  if exists (
    select 1 from generate_series(1,4) i
    cross join (values ('docente',1),('estudiante',2)) r(prefix,user_type)
    join private.account_allowlist a on a.email=format('%s%s@example.com',r.prefix,i)
    where a.user_type<>r.user_type or not a.enabled
  ) then raise exception 'Team fixture account authorization conflicts with existing data'; end if;
end;
$check$;

select private.provision_approved_account(u.id,u.email,u.email_confirmed_at)
from auth.users u join private.account_allowlist a on a.email=lower(u.email)
where u.email ~ '^(docente|estudiante)[1-4]@example[.]com$' and a.enabled;

insert into public.course(course_id,code,name) values
 ('1704252','1704252','Gestión de Proyectos de Software'),
 ('1704254','1704254','Calidad de Software'),
 ('1704255','1704255','Auditoría de Sistemas'),
 ('1704256','1704256','Diseño y Arquitectura de Software'),
 ('1704257','1704257','Negocios Electrónicos (E)'),
 ('1704258','1704258','Introducción al Desarrollo de Software de Entretenimiento (E)'),
 ('IDNP','1704259','Introducción al Desarrollo de Nuevas Plataformas (E)'),
 ('1704260','1704260','Aspectos Formales de Especificación y Verificación')
on conflict(course_id) do update set code=excluded.code,name=excluded.name;

-- Two subjects per test professor. The existing evaluation offering IDNP-2026B-A
-- keeps its owner and enrollments; the fourth test professor gets group B of IDNP.
with assignments(course_id,catalog_id,member_id,group_type) as (values
 ('1704252','1704252-2026B-A',1,'A'),
 ('1704254','1704254-2026B-A',1,'A'),
 ('1704255','1704255-2026B-A',2,'A'),
 ('1704256','1704256-2026B-A',2,'A'),
 ('1704257','1704257-2026B-A',3,'A'),
 ('1704258','1704258-2026B-A',3,'A'),
 ('IDNP','1704259-2026B-B',4,'B'),
 ('1704260','1704260-2026B-A',4,'A')
)
insert into public.course_catalog(course_catalog_id,course_id,professor_id,semester,course_type,group_type)
select a.catalog_id,a.course_id,p.professor_id,'2026-B','TEORIA',a.group_type
from assignments a join public.user_profile u on u.email=format('docente%s@example.com',a.member_id)
join public.professor p on p.professor_id=u.user_profile_id
on conflict(course_catalog_id) do nothing;

-- Professor 1 teaches students 1/2; 2 teaches 2/3; 3 teaches 3/4; 4 teaches 4/1.
-- Each student has four courses, peers for private-message exclusion, and foreign courses.
insert into public.student_enrollment(student_id,course_catalog_id)
select s.student_id,c.course_catalog_id
from generate_series(1,4) i
join public.user_profile teacher on teacher.email=format('docente%s@example.com',i)
join public.course_catalog c on c.professor_id=teacher.user_profile_id and c.semester='2026-B'
cross join lateral (values (i), (i % 4 + 1)) member_id(student_number)
join public.user_profile learner on learner.email=format('estudiante%s@example.com',member_id.student_number)
join public.student s on s.student_id=learner.user_profile_id
where c.course_catalog_id in (
 '1704252-2026B-A','1704254-2026B-A','1704255-2026B-A','1704256-2026B-A',
 '1704257-2026B-A','1704258-2026B-A','1704259-2026B-B','1704260-2026B-A'
)
on conflict do nothing;

commit;
