import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  const p=await checked(supabase.rpc('update_my_profile',{p_firstname:text(v.firstname,'firstname'),p_surname:typeof v.surname==='string'?v.surname:''}))
  return {data:{email:p.email,user_type:p.user_type,created_at:p.created_at}}
}))
