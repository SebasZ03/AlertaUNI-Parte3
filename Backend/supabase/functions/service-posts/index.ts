import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const fields='post_id,author_name,author_type,course_code,course_name,title,content,allow_comments,count_comments,is_private,published,receiver_private,request_id,course_catalog_id,author_id,created_at,archived'
  return {data:await checked(supabase.from('posts_view').select(fields).order('created_at',{ascending:false}).order('post_id',{ascending:false}))}
}))
