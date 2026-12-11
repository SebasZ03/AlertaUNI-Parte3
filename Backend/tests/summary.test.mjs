import { test } from 'node:test'
import assert from 'node:assert/strict'
import { notificationSummary } from '../supabase/functions/_shared/summary.ts'

test('El aviso no reproduce íntegramente anuncios cortos', () => {
  for (const text of ['Hola', 'Examen mañana', 'Reunión el viernes a las 10']) {
    assert.ok(!notificationSummary(text).includes(text))
  }
})

test('El resumen respeta 160 caracteres y no corta pares sustitutos', () => {
  const summary = notificationSummary('📚'.repeat(400))
  assert.equal(summary, '📚'.repeat(159) + '…')
})
