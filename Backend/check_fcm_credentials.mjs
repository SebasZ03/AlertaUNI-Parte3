// Integrator-only validation. No tokens or key material are printed or persisted.
import { readFileSync } from 'node:fs'
import { createSign } from 'node:crypto'

try {
  const credentials = JSON.parse(readFileSync(process.argv[2], 'utf8'))
  if (credentials.type !== 'service_account' || credentials.project_id !== 'alertauni-p3') {
    throw new Error('Unexpected Firebase service account')
  }
  const now = Math.floor(Date.now() / 1000)
  const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url')
  const head = encode({ alg: 'RS256', typ: 'JWT', kid: credentials.private_key_id })
  const claims = encode({ iss: credentials.client_email,
    scope: 'https://www.googleapis.com/auth/firebase.messaging',
    aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600 })
  const input = head + '.' + claims
  const signature = createSign('RSA-SHA256').update(input).sign(credentials.private_key, 'base64url')
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST', body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: input + '.' + signature,
    }),
  })
  const access = await response.json()
  if (!response.ok || !access.access_token) throw new Error('Google OAuth rejected credentials')
  console.log('PASS: Google OAuth accepted the Firebase service account')
  const validation = await fetch(`https://fcm.googleapis.com/v1/projects/${credentials.project_id}/messages:send`, {
    method: 'POST', headers: { Authorization: 'Bearer ' + access.access_token, 'Content-Type': 'application/json' },
    body: JSON.stringify({ validate_only: true, message: {
      token: 'INVALID_TOKEN_FOR_CONFIGURATION_CHECK', data: { event_id: 'configuration-check' },
    } }),
  })
  const result = await validation.json()
  console.log('FCM validate_only status:', validation.status, result.error?.status ?? 'OK')
  if (validation.status !== 400 || result.error?.status !== 'INVALID_ARGUMENT') {
    throw new Error('FCM API requires configuration review')
  }
  console.log('PASS: FCM reached request validation; dummy device token was rejected')
  console.log('No message was delivered. Real device delivery is still untested.')
} catch {
  console.error('Firebase credential/API validation failed. No credential values were printed.')
  process.exitCode = 1
}
