package com.erns.alertauni.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.erns.alertauni.common.AppEvent
import com.erns.alertauni.common.AppEventManager
import com.erns.alertauni.data.model.BackendError
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.remote.PostDataSource
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import javax.inject.Inject
import kotlin.collections.isNotEmpty

class PostRepositoryImpl @Inject constructor(
    private val client: SupabaseClient,
    private val postDataSource: PostDataSource
) : PostRepository {
    override suspend fun managePost(id: Long, action: String) {
        client.postgrest.rpc("manage_announcement", buildJsonObject {
            put("p_id", id)
            put("p_action", action)
        })
    }

    override suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse> {
        return try {
            val success = postDataSource.callInsertEndpoint(postRequest)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    override suspend fun getPosts(): Result<List<PostEntity>> {
        return try {
            // Muro vacío = éxito con lista vacía; la UI lo distingue de un error de red.
            Result.success(postDataSource.callPostsEndpoint().data)
        } catch (e: BackendException) {
            if (e.errorData.code == "PROFILE_NOT_FOUND") {
                // Disparamos el evento global de navegación asíncronamente
                AppEventManager.emit(AppEvent.NavigateToCompleteProfile)
            }
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }


    override suspend fun getPostDetail(postId: Long): Result<PostEntity> {
        return try {
            Result.success(postDataSource.callPostDetailEndpoint(postId))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>> {
        return try {
            val success = postDataSource.callCourseCatalogEndpoint()
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}