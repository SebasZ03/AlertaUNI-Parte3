package com.erns.alertauni.screen.wall

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Presentación de fechas del muro: servidor en UTC, pantalla en la zona del dispositivo. */
object WallFormat {
    private val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale("es", "PE"))

    fun date(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        if (instant == Instant.EPOCH) "Fecha no disponible" else formatter.format(instant.atZone(zone))
}
