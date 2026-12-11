package com.erns.alertauni.data.remote

import android.util.Log
import com.erns.alertauni.data.model.PostChangeRecord
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Eventos del canal Realtime de `public.post` ya decodificados. */
sealed interface PostRealtimeEvent {
    /** El canal quedó unido (también tras una reconexión): desde aquí no se pierden eventos. */
    data object Subscribed : PostRealtimeEvent
    /** El canal dejó de estar unido; los eventos de este intervalo podrían perderse. */
    data object Interrupted : PostRealtimeEvent
    data class Inserted(val record: PostChangeRecord) : PostRealtimeEvent
    data class Updated(val record: PostChangeRecord) : PostRealtimeEvent
}

interface PostRealtimeSource {
    /**
     * Flujo frío: al recolectarlo se crea y une un único canal para [userId]; al cancelarlo
     * se elimina. Una recolección = una suscripción, nunca se acumulan canales.
     */
    fun events(userId: String): Flow<PostRealtimeEvent>
}

/**
 * Un solo canal por usuario sobre `public.post`, sin filtro por curso: un usuario puede
 * tener varios cursos y la RLS de la tabla (`post_read`) ya limita qué filas recibe,
 * incluidos los privados. El filtro de canal solo reduciría tráfico, no autoriza.
 */
class SupabasePostRealtimeSource @Inject constructor(
    private val client: SupabaseClient
) : PostRealtimeSource {

    override fun events(userId: String): Flow<PostRealtimeEvent> = channelFlow {
        val channel = client.channel("wall-posts-$userId")
        // Registrar la configuración antes de subscribe() (lo exige el SDK).
        val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = "post" }

        // UNDISPATCHED: los recolectores quedan activos antes de unirse al canal.
        launch(start = CoroutineStart.UNDISPATCHED) {
            changes.collect { action ->
                val event = runCatching {
                    when (action) {
                        is PostgresAction.Insert -> PostRealtimeEvent.Inserted(action.decodeRecord<PostChangeRecord>())
                        is PostgresAction.Update -> PostRealtimeEvent.Updated(action.decodeRecord<PostChangeRecord>())
                        else -> null
                    }
                }.onFailure { Log.w(TAG, "Evento de post no decodificable", it) }.getOrNull()
                if (event != null) send(event)
            }
        }
        launch(start = CoroutineStart.UNDISPATCHED) {
            // Un socket conectado aún debe recibir la confirmación de ingreso al canal.
            client.realtime.status.collectLatest { socket ->
                if (socket != Realtime.Status.CONNECTED) {
                    send(PostRealtimeEvent.Interrupted)
                } else {
                    // Recuperar una unión que quedó a medias tras una conexión interrumpida.
                    delay(15_000)
                    check(channel.status.value == RealtimeChannel.Status.SUBSCRIBED) {
                        "No se confirmó el canal del muro"
                    }
                }
            }
        }
        launch(start = CoroutineStart.UNDISPATCHED) {
            var joined = false
            channel.status.collect { status ->
                if (status == RealtimeChannel.Status.SUBSCRIBED) {
                    joined = true
                    send(PostRealtimeEvent.Subscribed)
                } else if (joined) {
                    joined = false
                    send(PostRealtimeEvent.Interrupted)
                }
            }
        }
        try {
            channel.subscribe()
            awaitCancellation()
        } finally {
            withContext(NonCancellable) {
                runCatching { client.realtime.removeChannel(channel) }
                Log.d(TAG, "Canal del muro liberado para $userId")
            }
        }
    }

    private companion object {
        const val TAG = "PostRealtimeSource"
    }
}
