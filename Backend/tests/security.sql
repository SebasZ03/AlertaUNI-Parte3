\set ON_ERROR_STOP on
create function pg_temp.assert_true(value boolean,label text) returns void language plpgsql as $$
begin
 if value is distinct from true then raise exception 'FAIL: %',label; end if;
 raise notice 'PASS: %',label;
end; $$;
create function pg_temp.denied(statement text,expected_state text,label text) returns void language plpgsql as $$
begin
 begin
   execute statement;
 exception when others then
   if sqlstate=expected_state then raise notice 'PASS: %',label; return; end if;
   raise;
 end;
 raise exception 'FAIL: operation allowed: %',label;
end; $$;

insert into private.account_allowlist(email,user_type,firstname,student_code) values
 ('teacher@example.test',1,'Teacher',null),('student@example.test',2,'Student','S1'),
 ('classmate@example.test',2,'Classmate','S2'),('otherteacher@example.test',1,'Other',null),
 ('outside@example.test',2,'Outside','S3');
insert into auth.users values
 ('00000000-0000-0000-0000-000000000001','teacher@example.test',now()),
 ('00000000-0000-0000-0000-000000000002','student@example.test',now()),
 ('00000000-0000-0000-0000-000000000003','classmate@example.test',now()),
 ('00000000-0000-0000-0000-000000000004','otherteacher@example.test',now()),
 ('00000000-0000-0000-0000-000000000005','outside@example.test',now()),
 ('00000000-0000-0000-0000-000000000006','unknown@example.test',now()),
 ('00000000-0000-0000-0000-000000000007','unverified@example.test',null);
select pg_temp.assert_true((select count(*)=5 from public.user_profile),'only approved verified identities get a profile');
insert into public.course values('IDNP','IDNP','Nuevas Plataformas') on conflict do nothing;
insert into public.course_catalog(course_catalog_id,course_id,professor_id,semester,group_type) values
 ('IDNP-A','IDNP','00000000-0000-0000-0000-000000000001','TEST','A'),
 ('IDNP-B','IDNP','00000000-0000-0000-0000-000000000004','TEST','B');
insert into public.student_enrollment(student_id,course_catalog_id) values
 ('00000000-0000-0000-0000-000000000002','IDNP-A'),
 ('00000000-0000-0000-0000-000000000003','IDNP-A'),
 ('00000000-0000-0000-0000-000000000005','IDNP-B');

set role authenticated;
set request.jwt.claim.sub='00000000-0000-0000-0000-000000000001';
select pg_temp.assert_true((select count(*)=1 from public.course_catalog),'teacher sees own course only');
select pg_temp.assert_true((select count(*)=2 from public.student_course_view),'teacher sees own enrolled students');
select public.publish_post('10000000-0000-0000-0000-000000000001','IDNP-A','Publico','Contenido');
select public.publish_post('10000000-0000-0000-0000-000000000002','IDNP-A','Privado','Secreto',true,'00000000-0000-0000-0000-000000000002');
select public.publish_post('10000000-0000-0000-0000-000000000003','IDNP-A','Cerrado','Sin comentarios',false,null,false);
select public.publish_post('10000000-0000-0000-0000-000000000001','IDNP-A','Publico','Contenido');
select pg_temp.assert_true((select count(*)=3 from public.post),'publication retry creates one row');
select pg_temp.denied($q$select public.publish_post('10000000-0000-0000-0000-000000000001','IDNP-A','Cambiado','Contenido')$q$,'22023','same key with different payload rejected');
select pg_temp.denied($q$select public.publish_post(gen_random_uuid(),'IDNP-B','Ajeno','Contenido')$q$,'42501','teacher cannot publish to another course');
select pg_temp.denied($q$select public.publish_post(gen_random_uuid(),'IDNP-A','Privado','Contenido',true,'00000000-0000-0000-0000-000000000005')$q$,'42501','private recipient must be enrolled');
select pg_temp.denied($q$select public.publish_post(gen_random_uuid(),'IDNP-A','Privado','Contenido',true,null)$q$,'22023','private announcement requires recipient');
select pg_temp.denied($q$select * from public.notification_outbox$q$,'42501','clients cannot read notification queue');
select pg_temp.denied($q$select * from public.notification_recipients(1)$q$,'42501','clients cannot enumerate device recipients');
select pg_temp.assert_true((select count(*)=0 from public.get_posts_fun(array['IDNP-A'],'00000000-0000-0000-0000-000000000002')),'RPC cannot impersonate another identity');

set request.jwt.claim.sub='00000000-0000-0000-0000-000000000002';
select pg_temp.assert_true((select count(*)=3 from public.posts_view),'recipient reads public and private announcements');
select pg_temp.assert_true((select count(*)=1 from public.student_enrollment),'student reads own enrollments');
select public.add_comment((select post_id from public.post where title='Privado'),'Respuesta privada','20000000-0000-0000-0000-000000000001');
select public.add_comment((select post_id from public.post where title='Privado'),'Respuesta privada','20000000-0000-0000-0000-000000000001');
select pg_temp.assert_true((select count(*)=1 from public.comments_view),'comment retry uses real unique identity');
select pg_temp.denied($q$select public.add_comment((select post_id from public.post where title='Cerrado'),'No',gen_random_uuid())$q$,'42501','allow_comments enforced');
select pg_temp.denied($q$select public.publish_post(gen_random_uuid(),'IDNP-A','Estudiante','Contenido')$q$,'42501','student cannot publish');
select pg_temp.denied($q$update public.user_profile set user_type=1 where user_profile_id=auth.uid()$q$,'42501','client cannot promote own role');
select pg_temp.denied($q$insert into public.professor values(auth.uid())$q$,'42501','client cannot create professor record');
select public.register_device('30000000-0000-0000-0000-000000000001','test-token-student-1234567890');

set request.jwt.claim.sub='00000000-0000-0000-0000-000000000003';
select pg_temp.assert_true((select count(*)=2 from public.post),'classmate cannot read private row directly');
select pg_temp.assert_true((select count(*)=2 from public.posts_view),'classmate cannot read private row through view');
select pg_temp.assert_true((select count(*)=0 from public.comments_view),'classmate cannot read private comments');
select pg_temp.denied($q$select public.add_comment((select min(post_id)+1 from public.post),'Ataque',gen_random_uuid())$q$,'42501','commenting by private ID denied');
select pg_temp.assert_true((select count(*)=0 from public.device_registration),'device tokens are account scoped');
select public.register_device('30000000-0000-0000-0000-000000000001','test-token-student-1234567890');
select pg_temp.assert_true((select count(*)=1 from public.device_registration where user_id=auth.uid()),'installation rebinds on account switch');

set request.jwt.claim.sub='00000000-0000-0000-0000-000000000005';
select pg_temp.assert_true((select count(*)=0 from public.posts_view),'another course sees no announcements');
select pg_temp.assert_true((select count(*)=0 from public.comments_view),'another course sees no comments');
set request.jwt.claim.sub='00000000-0000-0000-0000-000000000006';
select pg_temp.assert_true((select count(*)=0 from public.course_catalog),'unapproved account has no courses');
select pg_temp.denied($q$select public.register_device(gen_random_uuid(),'test-token-unapproved-1234567890')$q$,'42501','unapproved account cannot register device');

reset role;
insert into private.account_allowlist(email,user_type,firstname,student_code)
values('unverified@example.test',2,'Awaiting verification','S4');
select pg_temp.assert_true(not exists(select 1 from public.user_profile where user_profile_id='00000000-0000-0000-0000-000000000007'),'approved email alone does not bypass verification');
update auth.users set email_confirmed_at=now() where id='00000000-0000-0000-0000-000000000007';
select pg_temp.assert_true(exists(select 1 from public.student where student_id='00000000-0000-0000-0000-000000000007'),'verified approved account is provisioned');
update auth.users set email='changed@example.test' where id='00000000-0000-0000-0000-000000000007';
select pg_temp.assert_true((select status=0 from public.user_profile where user_profile_id='00000000-0000-0000-0000-000000000007'),'email change suspends previous authorization');
select pg_temp.assert_true((select count(*)=3 from public.notification_outbox),'retry creates no extra notification event');
set role service_role;
select pg_temp.assert_true((select count(*)=1 from public.notification_recipients((select post_id from public.post where title='Publico'))),'public audience includes enrolled device');
select pg_temp.assert_true((select count(*)=0 from public.notification_recipients((select post_id from public.post where title='Privado'))),'private audience excludes device rebound to classmate');
reset role;
update public.user_profile set status=0 where user_profile_id='00000000-0000-0000-0000-000000000002';
set role authenticated;
set request.jwt.claim.sub='00000000-0000-0000-0000-000000000002';
select pg_temp.assert_true((select count(*)=0 from public.post),'disabled profile loses announcement access');
set role anon;
select pg_temp.denied($q$select * from public.post$q$,'42501','anonymous users cannot read posts');
select pg_temp.denied($q$select public.publish_post(gen_random_uuid(),'IDNP-A','Anon','Contenido')$q$,'42501','anonymous users cannot call publication RPC');
reset role;
