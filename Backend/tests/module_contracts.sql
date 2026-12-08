\set ON_ERROR_STOP on
create function pg_temp.ok(value boolean,label text) returns void language plpgsql as $$
begin
 if value is distinct from true then raise exception 'FAIL: %',label; end if;
 raise notice 'PASS: %',label;
end; $$;
create function pg_temp.denied(statement text,expected_state text,label text) returns void language plpgsql as $$
begin
 begin execute statement;
 exception when others then
   if sqlstate=expected_state then raise notice 'PASS: %',label; return; end if;
   raise;
 end;
 raise exception 'FAIL: operation allowed: %',label;
end; $$;

select pg_temp.ok((select comment_count=1 from public.post where title='Privado'),'comment retry increments counter once');
select pg_temp.ok((select count_comments=1 from public.posts_view where title='Privado'),'existing view exposes maintained counter');
set role authenticated;
set request.jwt.claim.sub='00000000-0000-0000-0000-000000000001';
select public.register_device('30000000-0000-0000-0000-000000000002','test-token-teacher-1234567890');
select pg_temp.denied('select public.claim_notification_events(1)','42501','client cannot claim FCM work');
select pg_temp.denied('select public.finish_notification_event(1,gen_random_uuid(),true)','42501','client cannot acknowledge FCM event');
select public.add_comment((select post_id from public.post where title='Privado'),'Docente responde','20000000-0000-0000-0000-000000000099');
select pg_temp.ok((select comment_count=2 from public.post where title='Privado'),'new comment updates parent record for Realtime');
reset role;
delete from public.comment where request_id='20000000-0000-0000-0000-000000000099';
select pg_temp.ok((select comment_count=1 from public.post where title='Privado'),'administrative delete maintains counter');
select pg_temp.ok((select count(*)=3 from public.notification_outbox),'comment counter update does not enqueue announcement push');

set role service_role;
select * from public.claim_notification_events(1) \gset first_
select pg_temp.ok(:'first_status'='processing' and :'first_attempts'::integer=1,'claim gives bounded lease and attempt');
select * from public.claim_notification_events(1) \gset other_
select pg_temp.ok(:'first_event_id'<>:'other_event_id','second worker cannot claim a live lease');
select pg_temp.ok((select count(*)=2 from public.prepare_notification_deliveries(:'first_event_id',:'first_lease_token')),'delivery preparation uses authorized device audience');
select pg_temp.ok((select count(*)=2 from public.prepare_notification_deliveries(:'first_event_id',:'first_lease_token')),'delivery preparation is repeatable');
select pg_temp.ok((select count(*)=2 from public.notification_delivery where event_id=:'first_event_id'),'one delivery per event and installation');
select public.record_notification_delivery(:'first_event_id',:'first_lease_token','30000000-0000-0000-0000-000000000002',true,'provider-id');
select public.record_notification_delivery(:'first_event_id',:'first_lease_token','30000000-0000-0000-0000-000000000002',true,'provider-id');
select pg_temp.ok((select attempts=1 from public.notification_delivery where event_id=:'first_event_id' and installation_id='30000000-0000-0000-0000-000000000002'),'repeated success acknowledgement does not increment attempts');
select pg_temp.ok(not public.finish_notification_event(:'first_event_id',gen_random_uuid(),true),'wrong lease cannot complete work');
reset role;
update public.notification_outbox set lease_expires_at=now()-interval '1 second' where event_id=:'first_event_id';
-- Isolate one event for deterministic retry checks.
update public.notification_outbox set status='sent',lease_token=null,lease_expires_at=null where event_id<>:'first_event_id';
set role service_role;
select pg_temp.denied(format('select public.prepare_notification_deliveries(%s,%L)',:'first_event_id',:'first_lease_token'),'42501','expired lease cannot resolve recipients');
select * from public.claim_notification_events(1) \gset recovered_
select pg_temp.ok(:'recovered_event_id'=:'first_event_id' and :'recovered_lease_token'<>:'first_lease_token','expired work is recovered with a new fencing token');
select pg_temp.ok(not public.finish_notification_event(:'first_event_id',:'first_lease_token',true),'old worker cannot acknowledge a reclaimed event');
select pg_temp.ok((select count(*)=1 from public.prepare_notification_deliveries(:'recovered_event_id',:'recovered_lease_token')),'retry excludes deliveries already marked sent');
select public.record_notification_delivery(:'recovered_event_id',:'recovered_lease_token','30000000-0000-0000-0000-000000000001',false,null,'UNAVAILABLE');
select pg_temp.ok(public.finish_notification_event(:'recovered_event_id',:'recovered_lease_token',false,'UNAVAILABLE'),'retryable error acknowledges current lease');
select pg_temp.ok((select status='failed' and next_attempt_at>now() and attempts=2 from public.notification_outbox where event_id=:'first_event_id'),'retry uses backoff and tracks attempts');
select pg_temp.ok((select count(*)=0 from public.claim_notification_events(10)),'backoff prevents immediate retry');
reset role;
update public.notification_outbox set next_attempt_at=now()-interval '1 second' where event_id=:'first_event_id';
set role service_role;
select * from public.claim_notification_events(1) \gset final_
select public.record_notification_delivery(:'final_event_id',:'final_lease_token','30000000-0000-0000-0000-000000000001',true,'provider-id-2');
select pg_temp.ok(public.finish_notification_event(:'final_event_id',:'final_lease_token',true),'completed event is acknowledged');
select pg_temp.ok((select count(*)=0 from public.claim_notification_events(10)),'sent events are not claimed again');
reset role;
update public.notification_outbox set status='processing',attempts=8,lease_expires_at=now()-interval '1 second' where event_id=:'first_event_id';
set role service_role;
select public.claim_notification_events(10);
select pg_temp.ok((select status='failed' and next_attempt_at='infinity'::timestamptz from public.notification_outbox where event_id=:'first_event_id'),'exhausted crashed work becomes terminal failure');
reset role;
