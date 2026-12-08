-- TEST ONLY: bootstrap.sql supplies the simplified Auth table.
-- Exercise the same before/after-Auth lifecycle as the hosted administrator.
\ir ../supabase/seeds/team_testing_2026B.sql

insert into auth.users(id,email,email_confirmed_at)
select md5(format('team-fixture-%s-%s',r.prefix,i))::uuid,
       format('%s%s@example.com',r.prefix,i),now()
from generate_series(1,4) i cross join (values ('docente'),('estudiante')) r(prefix);

\ir ../supabase/seeds/team_testing_2026B.sql
\ir ../supabase/seeds/team_testing_2026B.sql

do $test$
begin
  assert (select count(*) from public.user_profile
          where email ~ '^(docente|estudiante)[1-4]@example[.]com$')=8,
         'All eight confirmed Auth identities must receive profiles';
  assert (select count(*) from public.course
          where code in ('1704252','1704254','1704255','1704256','1704257','1704258','1704259','1704260'))=8,
         'Exactly the eight subjects supplied by the user must exist';
  assert not exists (
    select u.email from public.user_profile u
    left join public.course_catalog c on c.professor_id=u.user_profile_id
    where u.email ~ '^docente[1-4]@example[.]com$'
    group by u.email having count(c.course_catalog_id)<>2
  ), 'Each team professor must have two assigned offerings';
  assert not exists (
    select u.email from public.user_profile u
    left join public.student_enrollment e on e.student_id=u.user_profile_id
    where u.email ~ '^estudiante[1-4]@example[.]com$'
    group by u.email having count(e.course_catalog_id)<>4
  ), 'Each team student must have four enrollments even after repeated fixture runs';
  assert exists (
    select 1 from public.course_catalog c
    join public.user_profile p on p.user_profile_id=c.professor_id
    join public.student_enrollment e using(course_catalog_id)
    join public.user_profile s on s.user_profile_id=e.student_id
    where c.course_catalog_id='IDNP-2026B-A' and p.email='esuarezlo@unsa.edu.pe'
      and s.email='esuarezlo@gmail.com'
  ), 'The original evaluation offering and membership must be preserved';
  raise notice 'PASS: team fixture provisions eight identities, eight subjects and repeated enrollments safely';
end;
$test$;

set role authenticated;
select set_config('request.jwt.claim.sub',md5('team-fixture-estudiante-1')::uuid::text,false);
do $rls$
begin
  assert (select count(*) from public.course_catalog)=4,
    'The team student must only see their four offerings';
  assert not exists(select 1 from public.course_catalog where course_catalog_id='1704255-2026B-A'),
    'The team student must not see a course without enrollment';
  raise notice 'PASS: team fixture real membership matrix respects course RLS';
end;
$rls$;
reset role;
