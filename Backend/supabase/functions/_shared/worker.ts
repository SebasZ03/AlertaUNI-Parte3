/** Server-only dispatcher authentication. Never accepts a user's JWT as authority. */
export function workerEndpoint(handler: (req: Request) => Promise<unknown>) {
  const response = (value: unknown, status = 200) => new Response(JSON.stringify(value), {
    status, headers: { 'Content-Type': 'application/json; charset=utf-8' },
  })
  return async (req: Request): Promise<Response> => {
    if (req.method !== 'POST') return response({ code: 'METHOD_NOT_ALLOWED' }, 405)
    const secret = Deno.env.get('FCM_DISPATCH_SECRET')
    if (!secret) return response({ code: 'DISPATCH_NOT_CONFIGURED' }, 503)
    const authorization = req.headers.get('Authorization') ?? ''
    const token = /^Bearer\s+(\S+)$/i.exec(authorization)?.[1] ?? ''
    if (!token || token.length > 4096) return response({ code: 'WORKER_AUTH_REQUIRED' }, 401)
    const digest = async (value: string) => new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value)))
    const [actual, expected] = await Promise.all([digest(token), digest(secret)])
    let mismatch = 0
    for (let i = 0; i < actual.length; i++) mismatch |= actual[i] ^ expected[i]
    if (mismatch) return response({ code: 'WORKER_AUTH_REQUIRED' }, 401)
    try {
      return response(await handler(req))
    } catch {
      // Never serialize provider exceptions, credentials, device tokens or payloads.
      return response({ code: 'DISPATCH_ERROR' }, 500)
    }
  }
}
