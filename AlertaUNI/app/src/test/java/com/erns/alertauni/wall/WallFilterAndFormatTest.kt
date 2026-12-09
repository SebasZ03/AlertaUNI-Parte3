package com.erns.alertauni.wall

import com.erns.alertauni.screen.wall.VisibilityFilter
import com.erns.alertauni.screen.wall.WallFilter
import com.erns.alertauni.screen.wall.WallFilters
import com.erns.alertauni.screen.wall.WallFormat
import com.erns.alertauni.screen.wall.WallMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class WallFilterAndFormatTest {
    private val items = WallMerger.buildItems(
        listOf(
            post(1, course = "C1").copy(title = "Examen de Matemática", content = "Aula 101"),
            post(2, course = "C2", isPrivate = true, receiver = OTHER_STUDENT).copy(title = "Nota personal"),
            post(3, course = "C2").copy(title = "Laboratorio", content = "Traer laptop")
        ),
        emptyList()
    )

    private fun keys(filters: WallFilters, names: Map<String, String> = emptyMap()) =
        WallFilter.apply(items, filters, names).map { it.key }

    @Test
    fun `sin filtros devuelve la misma lista`() {
        assertSame(items, WallFilter.apply(items, WallFilters()))
    }

    @Test
    fun `busqueda ignora mayusculas y tildes y combina palabras`() {
        assertEquals(listOf("post-1"), keys(WallFilters(query = "MATEMATICA aula")))
        assertEquals(listOf("post-3"), keys(WallFilters(query = "laptop")))
        assertEquals(emptyList<String>(), keys(WallFilters(query = "matematica laptop")))
    }

    @Test
    fun `busqueda encuentra al destinatario de un privado`() {
        assertEquals(listOf("post-2"), keys(WallFilters(query = "ana"), mapOf(OTHER_STUDENT to "Ana Pérez")))
    }

    @Test
    fun `filtra por tipo y por curso`() {
        assertEquals(listOf("post-2"), keys(WallFilters(visibility = VisibilityFilter.PRIVATE)))
        assertEquals(listOf("post-3", "post-1"), keys(WallFilters(visibility = VisibilityFilter.PUBLIC)))
        assertEquals(listOf("post-3", "post-2"), keys(WallFilters(courseCatalogId = "C2")))
    }

    @Test
    fun `fechas relativas en la zona del dispositivo`() {
        val zone = ZoneId.of("America/Lima")
        val now = Instant.parse("2026-12-09T20:00:00Z") // 15:00 en Lima
        assertEquals("Hoy, 09:30", WallFormat.date(Instant.parse("2026-12-09T14:30:00Z"), zone, now))
        assertEquals("Ayer, 22:00", WallFormat.date(Instant.parse("2026-12-09T03:00:00Z"), zone, now))
        assertEquals("Fecha no disponible", WallFormat.date(Instant.EPOCH, zone, now))
    }
}
