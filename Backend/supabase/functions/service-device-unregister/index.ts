import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  await checked(supabase.rpc('unregister_device',{p_installation_id:uuid(v.installation_id,'installation_id')}))
  return {success:true}
}, false))
