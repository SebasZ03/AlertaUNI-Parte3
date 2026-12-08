import { endpoint, body, checked, postId } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {supabase}) => {
  const v=await body(req)
  return {data:await checked(supabase.from('comments_view')
    .select('id,post_id,author_name,content,email,published_date,request_id,author_id,created_at')
    .eq('id',postId(v.comment_id)).single())}
}))
