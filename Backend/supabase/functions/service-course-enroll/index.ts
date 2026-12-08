import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  throw new ApiError(403,'ENROLLMENT_ADMIN_ONLY','Las matrículas se preparan administrativamente en esta etapa.')
}))
