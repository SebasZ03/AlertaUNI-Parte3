import { authProfile } from './http.ts'
export async function requireFullProfile(req: Request) {
  const { user, user_type, supabase } = await authProfile(req)
  return { userId: user.id, userEmail: user.email, userType: user_type, supabase }
}
