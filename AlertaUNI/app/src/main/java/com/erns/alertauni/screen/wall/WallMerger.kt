package com.erns.alertauni.screen.wall

import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.data.model.PostChangeRecord
import com.erns.alertauni.data.model.PostEntity
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

/** Elemento visible del muro: anuncio confirmado por el servidor o pendiente local. */
sealed interface WallItem {
    val key: String
    val sortInstant: Instant

    data class Confirmed(val post: PostEntity, val publishedAt: Instant) : WallItem {
        override val key get() = "post-${post.id}"
        override val sortInstant get() = publishedAt
    }

    /** Pendiente del integrante 1: la fecha es local y provisional, no la de publicación. */
    data class Pending(val pending: LocalPendingPost, val localCreatedAt: Instant) : WallItem {
        override val key get() = "pending-${pending.requestId}"
        override val sortInstant get() = localCreatedAt
        val state: PendingState get() = pending.state
    }
}

/**
 * Reglas puras de fusión del muro. Sin Android ni corrutinas para probarlas en JVM.
 *
 * - La identidad remota es `post_id`: un anuncio aparece una sola vez.
 * - Orden: fecha de publicación remota descendente y, a igual fecha, `post_id` descendente.
 * - Un pendiente desaparece cuando existe un confirmado con su mismo `request_id`.
 */
object WallMerger {

    /** El snapshot es autoritativo: reemplaza el contenido confirmado previo. */
    fun snapshot(posts: List<PostEntity>): Map<Long, PostEntity> = posts.associateBy { it.id }

    /** Inserta o reemplaza por identidad; un evento repetido no duplica la tarjeta. */
    fun upsert(current: Map<Long, PostEntity>, post: PostEntity): Map<Long, PostEntity> =
        current + (post.id to post)

    /**
     * Aplica un UPDATE de Realtime sobre una tarjeta conocida, conservando la fecha de
     * publicación (el anuncio no sube por recibir comentarios). Si el evento llegó mientras
     * se descargaba el snapshot ([buffered]), no se permite que un contador más antiguo
     * reemplace al del snapshot. Devuelve `current` sin cambios si el ID es desconocido.
     */
    fun applyUpdate(
        current: Map<Long, PostEntity>,
        record: PostChangeRecord,
        buffered: Boolean = false
    ): Map<Long, PostEntity> {
        val existing = current[record.post_id] ?: return current
        val count = if (buffered) maxOf(existing.countComments, record.comment_count) else record.comment_count
        val updated = existing.copy(
            title = record.title,
            content = record.content,
            archived = record.archived,
            allowComments = record.allow_comments,
            countComments = count
        )
        return if (updated == existing) current else current + (record.post_id to updated)
    }

    /**
     * Tarjeta mínima a partir del registro crudo, solo si el detalle no pudo consultarse por
     * red. Usa los nombres crudos de `public.post` (`comment_count`, `created_at`).
     */
    fun fromRecord(record: PostChangeRecord): PostEntity = PostEntity(
        id = record.post_id,
        authorName = null,
        authorType = 1,
        courseCode = record.course_catalog_id,
        courseName = null,
        title = record.title,
        content = record.content,
        archived = record.archived,
        allowComments = record.allow_comments,
        countComments = record.comment_count,
        isPrivate = record.is_private,
        date = record.created_at,
        receiverPrivate = record.receiver_private,
        requestId = record.request_id,
        courseCatalogId = record.course_catalog_id,
        authorId = record.author_id,
        createdAt = record.created_at
    )

    /** Lista visible: confirmados + pendientes no reconciliados, en orden estable. */
    fun buildItems(
        confirmed: Collection<PostEntity>,
        pending: List<LocalPendingPost>
    ): List<WallItem> {
        val confirmedRequests = confirmed.mapNotNullTo(HashSet()) { it.requestId.normalizedRequestId() }
        val confirmedItems = confirmed.map { WallItem.Confirmed(it, publishedInstant(it)) }
        val pendingItems = pending
            .filter { it.requestId.normalizedRequestId() !in confirmedRequests }
            .distinctBy { it.requestId.normalizedRequestId() }
            .map { WallItem.Pending(it, parseInstant(it.localCreatedAt) ?: Instant.EPOCH) }
        return (confirmedItems + pendingItems).sortedWith(ORDER)
    }

    private val ORDER = Comparator<WallItem> { a, b ->
        val byDate = b.sortInstant.compareTo(a.sortInstant)
        if (byDate != 0) return@Comparator byDate
        when {
            a is WallItem.Confirmed && b is WallItem.Confirmed -> b.post.id.compareTo(a.post.id)
            // A igual fecha, el pendiente (aún sin ID remoto) va primero.
            a is WallItem.Pending && b is WallItem.Confirmed -> -1
            a is WallItem.Confirmed && b is WallItem.Pending -> 1
            else -> a.key.compareTo(b.key)
        }
    }

    fun publishedInstant(post: PostEntity): Instant =
        parseInstant(post.date) ?: parseInstant(post.createdAt) ?: Instant.EPOCH

    /**
     * Acepta `published` de la vista (`2026-12-09T18:42:01.123456Z`), `created_at` de
     * Realtime (`2026-12-09T18:42:01.123456+00:00` o con espacio y `+00`) y epoch en ms.
     */
    fun parseInstant(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        value.toLongOrNull()?.let { return Instant.ofEpochMilli(it) }
        var text = value.trim().replace(' ', 'T')
        if (Regex("[+-]\\d{2}$").containsMatchIn(text)) text += ":00"
        return runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text, DateTimeFormatter.ISO_OFFSET_DATE_TIME).toInstant() }.getOrNull()
    }

    private fun String.normalizedRequestId(): String? = trim().lowercase().takeIf { it.isNotEmpty() }
}
