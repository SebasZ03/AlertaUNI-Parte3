import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  // RLS limits students to their courses and teachers to their assigned courses.
  return {data:await checked(supabase.from('student_enrollment_view').select('course_catalog_id,course_id,course_code,course_name,semester,course_type,group_type,firstname,surname,email').order('course_code'))}
}))
