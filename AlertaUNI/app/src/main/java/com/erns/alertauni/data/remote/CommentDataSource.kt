package com.erns.alertauni.data.remote

import com.erns.alertauni.data.model.CommentChangeRecord
import com.erns.alertauni.data.model.CommentDetailDto
import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentReceipt
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.model.CommentResponse
import com.erns.alertauni.data.model.SupabaseListResponse
import com.erns.alertauni.data.model.SupabaseSimpleResponse
import com.erns.alertauni.data.remote.api.ApiConstants
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import android.util.Log
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.ktor.client.call.body
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** Live INSERT stream of public.comment for one post. Call [close] to release the channel. */
class CommentRealtimeHandle(
    val events: Flow<CommentChangeRecord>,
    val rejoined: Flow<Unit>,
    val close: () -> Unit
)

class CommentDataSource@Inject constructor(
    private val supabaseClient: SupabaseClient
)
{
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun callInsertEndpoint(commentRequest: CommentRequest): CommentReceipt {
        val response = supabaseClient.functions.invoke(ApiConstants.ADD_COMMENT, commentRequest)
        if (response.status.value in 200..299) {
            return response.body<SupabaseSimpleResponse<CommentReceipt>>().data
        } else {
            throw Exception("Failed to add comment: ${response.status}")
        }
    }

    suspend fun callCommentsEndpoint(commentDto: CommentDto): SupabaseListResponse<CommentResponse> {
        val response = supabaseClient.functions.invoke(ApiConstants.GET_COMMENTS,commentDto)
        if (response.status.value in 200..299) {
            return response.body<SupabaseListResponse<CommentResponse>>()
        } else {
            throw Exception("Failed to fetch: ${response.status}")
        }
    }

    suspend fun callCommentDetailEndpoint(commentId: Long): CommentResponse {
        val response = supabaseClient.functions.invoke(
            ApiConstants.GET_COMMENT_DETAIL, CommentDetailDto(commentId.toString())
        )
        if (response.status.value in 200..299) {
            return response.body<SupabaseSimpleResponse<CommentResponse>>().data
        } else {
            throw Exception("Failed to fetch comment detail: ${response.status}")
        }
    }

    suspend fun callAddPrivateCommentEndpoint(commentRequest: CommentRequest): Boolean {
        val response = supabaseClient.functions.invoke(ApiConstants.ADD_COMMENT_PRIVATE, commentRequest)
        return response.status.value in 200..299
    }

    /** Subscribes (blocking until joined) to INSERTs of public.comment filtered by post_id. */
    suspend fun openCommentChannel(postId: Long): CommentRealtimeHandle {
        val channel: RealtimeChannel =
            supabaseClient.realtime.channel("comments-$postId-${UUID.randomUUID()}")
        val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "comment"
            filter("post_id", FilterOperator.EQ, postId)
        }
        try {
            withTimeoutOrNull(12_000L) {
                channel.subscribe(blockUntilSubscribed = true)
                true
            } ?: error("El canal de comentarios no respondió")
        } catch (e: Exception) {
            release(channel)
            throw e
        }
        return CommentRealtimeHandle(
            events = inserts.map { it.decodeRecord<CommentChangeRecord>() },
            rejoined = channel.status.drop(1)
                .filter { it == RealtimeChannel.Status.SUBSCRIBED }.map { Unit },
            close = { release(channel) }
        )
    }

    private fun release(channel: RealtimeChannel) {
        cleanupScope.launch(NonCancellable) {
            Log.d("CommentsRealtime", "release ejecutado, unsubscribe y removeChannel")
            Log.d("CommentRealtime", "Releasing channel ${channel.topic}")
            runCatching { channel.unsubscribe() }
            runCatching { supabaseClient.realtime.removeChannel(channel) }
            // Safety net: the shared websocket (and its heartbeat) must not outlive the last channel.
            val rt = supabaseClient.realtime
            if (rt.subscriptions.isEmpty() && rt.status.value != Realtime.Status.DISCONNECTED) {
                runCatching { rt.disconnect() }
            }
            Log.d("CommentRealtime", "Released ${channel.topic}; open=${rt.subscriptions.size}, ws=${rt.status.value}")
        }
    }
}
