import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  const c=await checked(supabase.rpc('add_comment',{p_post_id:postId(v.post_id),p_content:text(v.content,'content'),p_request_id:uuid(v.request_id,'request_id')}))
  return {success:true,data:{comment_id:c.comment_id,post_id:c.post_id,request_id:c.request_id,created_at:c.created_at}}
}))
