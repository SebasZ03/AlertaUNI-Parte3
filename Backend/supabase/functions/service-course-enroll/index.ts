import { endpoint, body, checked, text, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {supabase}) => {
  const v = await body(req)
  const data = await checked(supabase.rpc('course_by_code', {
    p_code: text(v.class_code,'class_code'), p_confirm_course: text(v.course_catalog_id,'course_catalog_id')
  }))
  if (!data) throw new ApiError(404,'INVALID_CODE','Código inválido o inscripciones cerradas.')
  return {data}
}))
