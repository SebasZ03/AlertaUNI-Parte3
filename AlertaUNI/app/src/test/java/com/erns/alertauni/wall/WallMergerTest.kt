package com.erns.alertauni.wall

import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.screen.wall.WallItem
import com.erns.alertauni.screen.wall.WallMerger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.Instant

class WallMergerTest {

    private fun pending(requestId: String, at: String = "2026-12-09T15:00:00Z") = LocalPendingPost(
        requestId = requestId, ownerId = PROFESSOR.id, courseCatalogId = "C1", courseCode = "IDNP",
        title = "Local", content = "Local", isPrivate = false, receiverPrivate = null,
        localCreatedAt = at, state = PendingState.WAITING_NETWORK
    )

    @Test
    fun `ordena por fecha remota descendente y desempata por id descendente`() {
        val items = WallMerger.buildItems(
            listOf(
                post(1, "2026-12-08T10:00:00.000000Z"),
                post(2, "2026-12-09T10:00:00.000000Z"),
                post(3, "2026-12-09T10:00:00.000000Z")
            ),
            emptyList()
        )
        assertEquals(listOf("post-3", "post-2", "post-1"), items.map { it.key })
    }

    @Test
    fun `upsert del mismo id no duplica`() {
        var map = WallMerger.snapshot(listOf(post(1), post(2)))
        map = WallMerger.upsert(map, post(2, count = 5))
        map = WallMerger.upsert(map, post(2, count = 5))
        assertEquals(2, map.size)
        assertEquals(5, map.getValue(2).countComments)
    }

    @Test
    fun `update cambia contador sin cambiar fecha ni posicion`() {
        val map = WallMerger.snapshot(listOf(post(1, "2026-12-08T10:00:00.000000Z"), post(2)))
        val updated = WallMerger.applyUpdate(map, record(1, createdAt = "2026-12-10 00:00:00+00", count = 4))
        assertEquals(4, updated.getValue(1).countComments)
        assertEquals("2026-12-08T10:00:00.000000Z", updated.getValue(1).date)
        assertEquals(listOf("post-2", "post-1"), WallMerger.buildItems(updated.values, emptyList()).map { it.key })
    }

    @Test
    fun `update de id desconocido no altera el muro`() {
        val map = WallMerger.snapshot(listOf(post(1)))
        assertSame(map, WallMerger.applyUpdate(map, record(99, count = 3)))
    }

    @Test
    fun `update en bufer no retrocede el contador del snapshot`() {
        val map = WallMerger.snapshot(listOf(post(1, count = 5)))
        assertEquals(5, WallMerger.applyUpdate(map, record(1, count = 3), buffered = true).getValue(1).countComments)
        assertEquals(3, WallMerger.applyUpdate(map, record(1, count = 3), buffered = false).getValue(1).countComments)
    }

    @Test
    fun `pendiente y su confirmacion son una sola publicacion`() {
        val confirmed = listOf(post(7, requestId = "ABC-123"))
        val items = WallMerger.buildItems(confirmed, listOf(pending("abc-123"), pending("otro")))
        assertEquals(listOf("pending-otro", "post-7"), items.map { it.key })
    }

    @Test
    fun `pendiente usa su fecha local solo como presentacion`() {
        val items = WallMerger.buildItems(listOf(post(1, "2026-12-09T10:00:00.000000Z")), listOf(pending("x", "2026-12-09T09:00:00Z")))
        val p = items.last() as WallItem.Pending
        assertEquals(Instant.parse("2026-12-09T09:00:00Z"), p.localCreatedAt)
    }

    @Test
    fun `interpreta formatos de fecha de la vista y de realtime`() {
        val expected = Instant.parse("2026-12-09T18:42:01.123456Z")
        assertEquals(expected, WallMerger.parseInstant("2026-12-09T18:42:01.123456Z"))
        assertEquals(expected, WallMerger.parseInstant("2026-12-09T18:42:01.123456+00:00"))
        assertEquals(expected, WallMerger.parseInstant("2026-12-09 18:42:01.123456+00"))
        assertNotNull(WallMerger.parseInstant("1765305721000"))
        assertEquals(null, WallMerger.parseInstant("no es fecha"))
    }

    @Test
    fun `registro crudo usa comment_count y created_at`() {
        val entity = WallMerger.fromRecord(record(5, count = 2))
        assertEquals(5L, entity.id)
        assertEquals(2, entity.countComments)
        assertEquals("req-5", entity.requestId)
    }
}
