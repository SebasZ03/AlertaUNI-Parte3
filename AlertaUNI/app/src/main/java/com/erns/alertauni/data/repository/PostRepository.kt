package com.erns.alertauni.data.repository

import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostRequest

interface PostRepository {
    suspend fun managePost(id: Long, action: String)
    suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse>
    /** Snapshot autorizado del muro. Una lista vacía es un resultado válido, no un error. */
    suspend fun getPosts(): Result<List<PostEntity>>
    /** Un anuncio por ID; falla con PostNotAvailableException si no existe o no es visible. */
    suspend fun getPostDetail(postId: Long): Result<PostEntity>
    suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>>
}