import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  return {data:await checked(supabase.from('course_catalog_view').select('course_catalog_id,course_code,course_name').order('course_code'))}
}))
