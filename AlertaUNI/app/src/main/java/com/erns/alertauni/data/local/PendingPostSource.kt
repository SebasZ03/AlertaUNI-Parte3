package com.erns.alertauni.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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

/** Implementación vacía hasta que el integrante 1 integre su almacenamiento Room. */
class NoPendingPostSource @Inject constructor() : PendingPostSource {
    override fun observePending(ownerId: String): Flow<List<LocalPendingPost>> = flowOf(emptyList())
}
