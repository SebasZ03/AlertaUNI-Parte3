import { createClient } from 'https://esm.sh/@supabase/supabase-js@2.49.8'
import { workerEndpoint } from '../_shared/worker.ts'

interface ServiceAccount {
  client_email: string
  private_key: string
  project_id?: string
}

interface NotificationEvent {
  event_id: number | string
  post_id: number | string
  lease_token: string
}

interface Delivery {
  installation_id: string
  fcm_token: string
}

interface PostContent {
  title: string
  content: string
}

interface SendResult {
  success: boolean
  retryable: boolean
  errorCode?: string
  providerMessageId?: string
}

const REQUEST_TIMEOUT_MS = 8_000
const SOFT_DEADLINE_MS = 45_000
const SEND_CONCURRENCY = 8
const FCM_SCOPE = 'https://www.googleapis.com/auth/firebase.messaging'
const TOKEN_URL = 'https://oauth2.googleapis.com/token'

let cachedAccessToken: string | undefined
let accessTokenExpiresAt = 0
let accessTokenRequest: Promise<string> | undefined

function requiredEnv(name: string): string {
  const value = Deno.env.get(name)
  if (!value) throw new Error(`${name}_MISSING`)
  return value
}

function encodeBase64Url(value: Uint8Array): string {
  let binary = ''
  for (const byte of value) binary += String.fromCharCode(byte)
  return btoa(binary).replace(/=/g, '').replace(/\+/g, '-').replace(/\//g, '_')
}

function encodeJsonBase64Url(value: unknown): string {
  return encodeBase64Url(new TextEncoder().encode(JSON.stringify(value)))
}

function privateKeyBytes(pem: string): Uint8Array {
  const encoded = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, '')
  const binary = atob(encoded)
  return Uint8Array.from(binary, (character) => character.charCodeAt(0))
}

function parseServiceAccount(): ServiceAccount {
  const account = JSON.parse(requiredEnv('FCM_SERVICE_ACCOUNT_JSON')) as Partial<ServiceAccount>
  if (typeof account.client_email !== 'string' || typeof account.private_key !== 'string') {
    throw new Error('FCM_SERVICE_ACCOUNT_INVALID')
  }
  const projectId = requiredEnv('FCM_PROJECT_ID')
  if (account.project_id && account.project_id !== projectId) {
    throw new Error('FCM_PROJECT_MISMATCH')
  }
  return { ...account, project_id: projectId } as ServiceAccount
}

async function createAccessToken(account: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000)
  const header = encodeJsonBase64Url({ alg: 'RS256', typ: 'JWT' })
  const claims = encodeJsonBase64Url({
    iss: account.client_email,
    scope: FCM_SCOPE,
    aud: TOKEN_URL,
    iat: now,
    exp: now + 3600,
  })
  const unsignedAssertion = `${header}.${claims}`
  const key = await crypto.subtle.importKey(
    'pkcs8',
    privateKeyBytes(account.private_key),
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['sign'],
  )
  const signature = new Uint8Array(await crypto.subtle.sign(
    'RSASSA-PKCS1-v1_5',
    key,
    new TextEncoder().encode(unsignedAssertion),
  ))
  const assertion = `${unsignedAssertion}.${encodeBase64Url(signature)}`
  const response = await fetch(TOKEN_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion,
    }),
    signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
  })
  if (!response.ok) throw new Error(`OAUTH_HTTP_${response.status}`)
  const result = await response.json() as { access_token?: string; expires_in?: number }
  if (!result.access_token || typeof result.expires_in !== 'number') {
    throw new Error('OAUTH_RESPONSE_INVALID')
  }
  cachedAccessToken = result.access_token
  accessTokenExpiresAt = Date.now() + Math.max(0, result.expires_in - 60) * 1000
  return result.access_token
}

function getAccessToken(account: ServiceAccount): Promise<string> {
  if (cachedAccessToken && Date.now() < accessTokenExpiresAt) {
    return Promise.resolve(cachedAccessToken)
  }
  if (!accessTokenRequest) {
    accessTokenRequest = createAccessToken(account).finally(() => {
      accessTokenRequest = undefined
    })
  }
  return accessTokenRequest
}

function errorCodeFromResponse(value: unknown, fallback: string): string {
  if (typeof value !== 'object' || value === null) return fallback
  const error = (value as { error?: unknown }).error
  if (typeof error !== 'object' || error === null) return fallback
  const details = (error as { details?: unknown }).details
  if (Array.isArray(details)) {
    for (const detail of details) {
      if (typeof detail !== 'object' || detail === null) continue
      const code = (detail as { errorCode?: unknown }).errorCode
      if (typeof code === 'string' && /^[A-Z0-9_]+$/.test(code)) return code
    }
  }
  const status = (error as { status?: unknown }).status
  return typeof status === 'string' && /^[A-Z0-9_]+$/.test(status) ? status : fallback
}

function isRetryableHttpStatus(status: number): boolean {
  return status === 408 || status === 429 || status >= 500
}

async function sendToFcm(
  projectId: string,
  accessToken: string,
  delivery: Delivery,
  event: NotificationEvent,
  post: PostContent,
): Promise<SendResult> {
  const summary = Array.from(post.content.replace(/\s+/g, ' ').trim()).slice(0, 160).join('')
  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/messages:send`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        message: {
          token: delivery.fcm_token,
          data: {
            event_id: String(event.event_id),
            post_id: String(event.post_id),
            title: post.title,
            summary,
          },
          android: { priority: 'HIGH' },
        },
      }),
      signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS),
    },
  )
  if (response.ok) {
    const result = await response.json() as { name?: unknown }
    return {
      success: true,
      retryable: false,
      providerMessageId: typeof result.name === 'string' ? result.name : undefined,
    }
  }

  const responseBody = await response.json().catch(() => null)
  const errorCode = errorCodeFromResponse(responseBody, `FCM_HTTP_${response.status}`)
  return {
    success: false,
    retryable: isRetryableHttpStatus(response.status),
    errorCode,
  }
}

function throwOnRpcError(error: { code?: string } | null): void {
  if (error) throw new Error(error.code ?? 'DATABASE_RPC_FAILED')
}

async function recordDelivery(
  client: ReturnType<typeof createClient>,
  event: NotificationEvent,
  delivery: Delivery,
  result: SendResult,
): Promise<void> {
  const { error } = await client.rpc('record_notification_delivery', {
    p_event_id: event.event_id,
    p_lease_token: event.lease_token,
    p_installation_id: delivery.installation_id,
    p_success: result.success,
    p_provider_message_id: result.providerMessageId ?? null,
    p_error: result.errorCode ?? null,
  })
  throwOnRpcError(error)
}

async function removeInvalidToken(
  client: ReturnType<typeof createClient>,
  installationId: string,
): Promise<void> {
  const { error } = await client.from('device_registration')
    .delete()
    .eq('installation_id', installationId)
  if (error) throw new Error(error.code ?? 'DEVICE_CLEANUP_FAILED')
}

async function finishEvent(
  client: ReturnType<typeof createClient>,
  event: NotificationEvent,
  success: boolean,
  errorCode: string | null,
  retryable: boolean,
): Promise<boolean> {
  const { data, error } = await client.rpc('finish_notification_event', {
    p_event_id: event.event_id,
    p_lease_token: event.lease_token,
    p_success: success,
    p_error: errorCode,
    p_retryable: retryable,
  })
  throwOnRpcError(error)
  return data === true
}

async function dispatchEvent(
  client: ReturnType<typeof createClient>,
  account: ServiceAccount,
  event: NotificationEvent,
  deadline: number,
): Promise<{ sent: number; failed: number; lostLease: boolean }> {
  let sent = 0
  let failed = 0
  let retryableFailure = false
  let permanentFailure = false

  try {
    const { data: deliveries, error: prepareError } = await client.rpc(
      'prepare_notification_deliveries',
      { p_event_id: event.event_id, p_lease_token: event.lease_token },
    )
    throwOnRpcError(prepareError)

    const { data: post, error: postError } = await client.from('post')
      .select('title,content')
      .eq('post_id', event.post_id)
      .maybeSingle()
    throwOnRpcError(postError)
    if (!post) throw new Error('POST_NOT_FOUND')

    const recipients = (deliveries ?? []) as Delivery[]
    const accessToken = recipients.length > 0 ? await getAccessToken(account) : ''
    let nextRecipient = 0
    let deadlineReached = false
    let stopWorkers = false
    let fatalError: unknown
    let lostLease = false

    const sendWorker = async () => {
      while (!stopWorkers && nextRecipient < recipients.length) {
        if (Date.now() >= deadline) {
          deadlineReached = true
          return
        }
        const index = nextRecipient++
        const delivery = recipients[index]
        let result: SendResult
        try {
          result = await sendToFcm(
            account.project_id!,
            accessToken,
            delivery,
            event,
            post as PostContent,
          )
        } catch (error) {
          result = {
            success: false,
            retryable: true,
            errorCode: error instanceof Error && error.name === 'TimeoutError'
              ? 'FCM_TIMEOUT'
              : 'FCM_UNAVAILABLE',
          }
        }

        try {
          await recordDelivery(client, event, delivery, result)
          if (result.success) {
            sent++
          } else if (result.errorCode === 'UNREGISTERED') {
            await removeInvalidToken(client, delivery.installation_id)
            failed++
          } else {
            failed++
            if (result.retryable) retryableFailure = true
            else permanentFailure = true
          }
        } catch (error) {
          stopWorkers = true
          if (error instanceof Error && error.message === '42501') lostLease = true
          else fatalError = error
        }
      }
    }

    await Promise.all(
      Array.from(
        { length: Math.min(SEND_CONCURRENCY, recipients.length) },
        () => sendWorker(),
      ),
    )

    if (lostLease) return { sent, failed, lostLease: true }
    if (fatalError) throw fatalError
    if (deadlineReached) retryableFailure = true
    const success = !retryableFailure && !permanentFailure
    const finished = await finishEvent(
      client,
      event,
      success,
      success ? null : permanentFailure ? 'FCM_PERMANENT_ERROR' : 'FCM_RETRYABLE_ERROR',
      retryableFailure && !permanentFailure,
    )
    return { sent, failed, lostLease: !finished }
  } catch (error) {
    if (error instanceof Error && error.message === '42501') {
      return { sent, failed, lostLease: true }
    }
    const finished = await finishEvent(
      client,
      event,
      false,
      'DISPATCH_RETRYABLE_ERROR',
      true,
    )
    return { sent, failed: failed + 1, lostLease: !finished }
  }
}

Deno.serve(workerEndpoint(async () => {
  const projectId = requiredEnv('FCM_PROJECT_ID')
  const serviceRoleKey = requiredEnv('SUPABASE_SERVICE_ROLE_KEY')
  const supabaseUrl = requiredEnv('SUPABASE_URL')
  const account = parseServiceAccount()
  const client = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  })
  const { data: events, error } = await client.rpc('claim_notification_events', {
    p_limit: 1,
  })
  throwOnRpcError(error)

  const claimed = (events ?? []) as NotificationEvent[]
  const deadline = Date.now() + SOFT_DEADLINE_MS
  let processed = 0
  let sent = 0
  let failed = 0
  let leaseLost = 0

  for (const event of claimed) {
    if (Date.now() >= deadline) break
    const result = await dispatchEvent(client, account, event, deadline)
    processed++
    sent += result.sent
    failed += result.failed
    if (result.lostLease) leaseLost++
  }

  return { processed, sent, failed, lease_lost: leaseLost }
}))
