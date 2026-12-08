import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  // Preserves lookup for already authorized courses. New enrollment needs admin approval.
  return {data:await checked(supabase.from('student_enrollment_view').select('course_catalog_id,course_id,course_code,course_name,semester,course_type,group_type,firstname,surname,email').eq('class_code',text(v.class_code,'class_code')).eq('class_code_enable',true).single())}
}))
