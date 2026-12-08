import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const p = await checked(supabase.from('user_profile').select('*').eq('user_profile_id',user.id).single())
  return {data:{user_id:user.id,user_email:p.email,user_type:user_type===1?'PROFESSOR':'STUDENT',firstname:p.firstname,surname:p.surname}}
}))
