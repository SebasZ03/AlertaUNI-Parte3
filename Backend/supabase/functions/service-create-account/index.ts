import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  throw new ApiError(403,'ACCOUNT_ADMIN_ONLY','Las cuentas y roles se preparan administrativamente.')
}))
