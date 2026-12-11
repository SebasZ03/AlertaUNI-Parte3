package com.erns.alertauni.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Anuncio creado localmente que el servidor aún no confirmó (integrante 1).
 *
 * [localCreatedAt] es la fecha local de creación (ISO-8601 o epoch en ms como texto) y
 * solo sirve de presentación provisional: nunca se confunde con la fecha remota confirmada.
 */
data class LocalPendingPost(
    val requestId: String,
    val ownerId: String,
    val courseCatalogId: String,
    val courseCode: String,
    val title: String,
    val content: String,
    val isPrivate: Boolean,
    val receiverPrivate: String?,
    val localCreatedAt: String,
    val state: PendingState
)

enum class PendingState { DRAFT_SENDING, WAITING_NETWORK, FAILED }

/**
 * Contrato con el integrante 1: pendientes locales del dueño indicado, separados por cuenta.
 * El muro los reconcilia con los anuncios confirmados por `requestId`.
 */
interface PendingPostSource {
    fun observePending(ownerId: String): Flow<List<LocalPendingPost>>
}

class RoomPendingPostSource @Inject constructor(private val dao: PendingPostDao) : PendingPostSource {
    override fun observePending(ownerId: String) = dao.observePendingByOwner(ownerId).map { rows ->
        rows.filter { it.status != "SENT" }.map {
            LocalPendingPost(
                it.requestId, it.ownerUserId, it.courseCatalogId, it.courseCatalogId,
                it.title, it.content, it.isPrivate, it.receiverPrivate, it.localCreatedAt.toString(),
                when (it.status) {
                    "FAILED" -> PendingState.FAILED
                    "PROCESSING" -> PendingState.DRAFT_SENDING
                    else -> PendingState.WAITING_NETWORK
                }
            )
        }
    }
}
