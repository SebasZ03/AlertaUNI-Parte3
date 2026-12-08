import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  // A separate authorized lookup rejects inaccessible IDs before the list query.
  await checked(supabase.from('post').select('post_id').eq('post_id',postId(v.post_id)).single())
  return {data:await checked(supabase.from('comments_view').select('id,post_id,author_name,content,email,published_date,request_id,author_id,created_at').eq('post_id',postId(v.post_id)).order('created_at').order('id'))}
}))
