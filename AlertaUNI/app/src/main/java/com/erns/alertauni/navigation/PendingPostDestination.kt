package com.erns.alertauni.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Destino "abrir anuncio por ID" pendiente de navegar (contrato con el integrante 4).
 *
 * Quien recibe la notificación llama a [offer] con el `post_id`. Si aún no hay sesión, el
 * destino se conserva y el menú principal lo consume al autenticarse; el acceso real lo
 * decide `service-post-detail` (privado ajeno → "no disponible").
 */
object PendingPostDestination {
    private val _postId = MutableStateFlow<Long?>(null)
    val postId: StateFlow<Long?> = _postId.asStateFlow()

    fun offer(postId: Long?) {
        if (postId != null && postId > 0) _postId.value = postId
    }

    /** Acepta el extra como Long o texto decimal, según lo envíe FCM. */
    fun offerRaw(value: Any?) = offer(
        when (value) {
            is Long -> value
            is Int -> value.toLong()
            is String -> value.trim().toLongOrNull()
            else -> null
        }
    )

    fun consume(postId: Long) {
        _postId.compareAndSet(postId, null)
    }
}
