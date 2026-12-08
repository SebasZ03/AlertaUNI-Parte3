import type { SupabaseClient } from 'https://esm.sh/@supabase/supabase-js@2.49.8'
import { checked } from './http.ts'
export async function getCourseCatalogIDs(_userType: number,_userId: string,supabase: SupabaseClient) {
  return await checked(supabase.from('course_catalog').select('course_catalog_id'))
}
export async function getUserType(userId: string,supabase: SupabaseClient): Promise<number|null> {
  const p=await checked(supabase.from('user_profile').select('user_type').eq('user_profile_id',userId).maybeSingle())
  return p?.user_type??null
}
