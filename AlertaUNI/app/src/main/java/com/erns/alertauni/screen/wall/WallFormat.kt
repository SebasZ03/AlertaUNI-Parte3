package com.erns.alertauni.screen.wall

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Presentación de fechas del muro: servidor en UTC, pantalla en la zona del dispositivo. */
object WallFormat {
    private val locale = Locale("es", "PE")
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val sameYear = DateTimeFormatter.ofPattern("d MMM, HH:mm", locale)
    private val otherYear = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    private val full = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", locale)

    /** Fecha corta y relativa para tarjetas: «Hoy, 14:05», «Ayer, 09:10», «3 dic, 18:00». */
    fun date(instant: Instant, zone: ZoneId = ZoneId.systemDefault(), now: Instant = Instant.now()): String {
        if (instant == Instant.EPOCH) return "Fecha no disponible"
        val value = instant.atZone(zone)
        val today = now.atZone(zone).toLocalDate()
        return when (value.toLocalDate()) {
            today -> "Hoy, ${time.format(value)}"
            today.minusDays(1) -> "Ayer, ${time.format(value)}"
            else -> if (value.year == today.year) sameYear.format(value) else otherYear.format(value)
        }
    }

    /** Fecha completa para el detalle: «miércoles 9 de diciembre de 2026, 14:05». */
    fun fullDate(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        if (instant == Instant.EPOCH) "Fecha no disponible" else full.format(instant.atZone(zone))
}
