import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  return {data:await checked(supabase.from('posts_view').select('*').eq('post_id',postId(v.post_id)).single())}
}))
