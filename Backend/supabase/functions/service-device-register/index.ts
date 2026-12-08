import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  await checked(supabase.rpc('register_device',{p_installation_id:uuid(v.installation_id,'installation_id'),p_fcm_token:text(v.fcm_token,'fcm_token')}))
  return {success:true}
}))
