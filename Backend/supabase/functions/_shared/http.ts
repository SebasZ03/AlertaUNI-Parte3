import { createClient, type SupabaseClient, type User } from 'https://esm.sh/@supabase/supabase-js@2.49.8'

const cors = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, apikey, x-client-info, content-type',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
}
export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) { super(message) }
}
export const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status, headers: { ...cors, 'Content-Type': 'application/json; charset=utf-8' },
})
export interface Identity { user: User; user_type: number; supabase: SupabaseClient }
export async function authProfile(req: Request, requireProfile = true): Promise<Identity> {
  const header = req.headers.get('Authorization') ?? ''
  if (!/^Bearer\s+\S+$/i.test(header)) throw new ApiError(401, 'UNAUTHENTICATED', 'Inicia sesión.')
  const url = Deno.env.get('SUPABASE_URL')
  const key = Deno.env.get('SUPABASE_ANON_KEY')
  if (!url || !key) throw new ApiError(500, 'SERVER_CONFIGURATION', 'Configuración del servidor incompleta.')
  const supabase = createClient(url, key, {
    global: { headers: { Authorization: header } },
    auth: { persistSession: false, autoRefreshToken: false },
  })
  const { data: { user }, error } = await supabase.auth.getUser(header.replace(/^Bearer\s+/i, ''))
  if (error || !user) throw new ApiError(401, 'UNAUTHENTICATED', 'Sesión inválida o expirada.')
  const profile = await checked(supabase.from('user_profile')
    .select('user_type,status,is_full_profile').eq('user_profile_id', user.id).maybeSingle())
  if (requireProfile && (!profile || profile.status !== 1 || !profile.is_full_profile || ![1, 2].includes(profile.user_type))) {
    throw new ApiError(403, 'PROFILE_NOT_AUTHORIZED', 'La cuenta requiere habilitación del administrador.')
  }
  return { user, user_type: profile?.user_type ?? 0, supabase }
}
export async function body(req: Request): Promise<Record<string, unknown>> {
  try {
    const value = await req.json()
    if (!value || typeof value !== 'object' || Array.isArray(value)) throw new Error()
    return value
  } catch { throw new ApiError(400, 'INVALID_JSON', 'Se requiere un objeto JSON.') }
}
export function text(value: unknown, field: string): string {
  if (typeof value !== 'string' || !value.trim()) throw new ApiError(400, 'INVALID_FIELD', `Campo requerido: ${field}`)
  return value.trim()
}
export function uuid(value: unknown, field: string): string {
  const result = text(value, field)
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(result)) {
    throw new ApiError(400, 'INVALID_FIELD', `UUID inválido: ${field}`)
  }
  return result
}
export function postId(value: unknown): string {
  if (typeof value === 'number' && !Number.isSafeInteger(value)) {
    throw new ApiError(400, 'INVALID_FIELD', 'Usa texto decimal para IDs grandes.')
  }
  const id = String(value)
  if (!/^[1-9]\d*$/.test(id) || BigInt(id) > 9223372036854775807n) {
    throw new ApiError(400, 'INVALID_FIELD', 'post_id inválido.')
  }
  return id
}
export async function checked<T>(query: PromiseLike<{ data: T; error: { code?: string; message: string } | null }>): Promise<T> {
  const { data, error } = await query
  if (error) {
    const status = error.code === '42501' ? 403 : error.code === 'PGRST116' ? 404
      : error.code === '22023' || error.code === '23505' ? 409
      : ['23503', '23514', '23502', '22P02'].includes(error.code ?? '') ? 400 : 500
    const safe = /^[A-Z_]+$/.test(error.message) ? error.message : 'DATABASE_ERROR'
    throw new ApiError(status, safe, status === 403 ? 'Operación no autorizada.' : 'No se pudo completar la operación.')
  }
  return data
}
export function endpoint(handler: (req: Request, identity: Identity) => Promise<unknown>, requireProfile = true) {
  return async (req: Request): Promise<Response> => {
    if (req.method === 'OPTIONS') return new Response(null, { status: 204, headers: cors })
    try {
      if (req.method !== 'POST') throw new ApiError(405, 'METHOD_NOT_ALLOWED', 'Usa POST.')
      return json(await handler(req, await authProfile(req, requireProfile)))
    } catch (error) {
      if (error instanceof ApiError) return json({ code: error.code, message: error.message }, error.status)
      return json({ code: 'INTERNAL_ERROR', message: 'Error interno del servicio.' }, 500)
    }
  }
}
