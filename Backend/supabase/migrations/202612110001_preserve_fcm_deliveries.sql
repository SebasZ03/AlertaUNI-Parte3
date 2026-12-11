-- Re-registering the same account must not cascade-delete delivery receipts.
create or replace function public.register_device(p_installation_id uuid,p_fcm_token text)
returns void language plpgsql security definer set search_path='' as $$
begin
  if private.active_role() is null then
    raise exception using errcode='42501',message='PROFILE_REQUIRED';
  end if;
  -- Keep the existing cleanup on account changes and token moves.
  delete from public.device_registration
    where (installation_id=p_installation_id and user_id<>auth.uid())
       or (fcm_token=p_fcm_token and installation_id<>p_installation_id);
  insert into public.device_registration(installation_id,user_id,fcm_token,updated_at)
    values(p_installation_id,auth.uid(),p_fcm_token,now())
    on conflict (installation_id) do update
      set user_id=excluded.user_id,fcm_token=excluded.fcm_token,updated_at=excluded.updated_at;
end;
$$;
