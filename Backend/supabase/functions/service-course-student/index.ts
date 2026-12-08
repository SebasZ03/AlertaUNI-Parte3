import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  const id=text(v.course_catalog_id,'course_catalog_id')
  const course=await checked(supabase.from('course_catalog').select('professor_id').eq('course_catalog_id',id).single())
  if(user_type!==1 || course.professor_id!==user.id) throw new ApiError(403,'COURSE_FORBIDDEN','Solo el docente del curso puede listar destinatarios.')
  return {data:await checked(supabase.from('student_course_view').select('*').eq('course_catalog_id',id).order('surname'))}
}))
