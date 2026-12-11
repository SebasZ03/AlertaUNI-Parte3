// El aviso nunca debe transportar el cuerpo íntegro, incluso si es corto.
export function notificationSummary(content: string): string {
  const chars = Array.from(content.replace(/\s+/g, ' ').trim())
  if (chars.length < 8) return 'Abre el anuncio para leer el mensaje.'
  const limit = Math.min(159, Math.ceil(chars.length * 0.6))
  return chars.slice(0, limit).join('').trimEnd() + '…'
}
