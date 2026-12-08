import { endpoint, body, checked, text, uuid, postId, ApiError } from '../_shared/http.ts'

Deno.serve(endpoint(async (req, {user,user_type,supabase}) => {
  const v=await body(req)
  if(v.allow_comments!==undefined && typeof v.allow_comments!=='boolean') throw new ApiError(400,'INVALID_FIELD','allow_comments debe ser booleano.')
  const p=await checked(supabase.rpc('publish_post',{
    p_request_id:uuid(v.request_id,'request_id'),p_course_catalog_id:text(v.course_catalog_id,'course_catalog_id'),
    p_title:text(v.title,'title'),p_content:text(v.content,'content'),
    p_is_private:true,p_receiver_private:uuid(v.receiver_private,'receiver_private'),p_allow_comments:v.allow_comments??true,
  }))
  return {success:true,data:{post_id:p.post_id,request_id:p.request_id,created_at:p.created_at,published:p.created_at}}
}))
