package com.erns.alertauni.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingPostDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPending(post: PendingPostEntity)

    @Query("""
        SELECT * FROM pending_posts
        WHERE requestId = :requestId
        LIMIT 1
    """)
    suspend fun getByRequestId(
        requestId: String
    ): PendingPostEntity?

    @Query("""
        SELECT * FROM pending_posts
        WHERE ownerUserId = :ownerUserId
        ORDER BY localCreatedAt ASC
    """)
    fun observePendingByOwner(
        ownerUserId: String
    ): Flow<List<PendingPostEntity>>

    @Query("""
        SELECT * FROM pending_posts
        WHERE status IN ('PENDING', 'RETRY', 'PROCESSING')
        ORDER BY localCreatedAt ASC
    """)
    suspend fun getPendingToProcess(): List<PendingPostEntity>

    @Query("""
        UPDATE pending_posts
        SET status = :status,
            attempts = :attempts,
            lastError = :lastError
        WHERE requestId = :requestId
    """)
    suspend fun updateStatus(
        requestId: String,
        status: String,
        attempts: Int,
        lastError: String?
    )

    @Query("""
        UPDATE pending_posts
        SET status = 'SENT',
            postId = :postId,
            serverCreatedAt = :serverCreatedAt,
            lastError = NULL
        WHERE requestId = :requestId
    """)
    suspend fun markAsSent(
        requestId: String,
        postId: Long,
        serverCreatedAt: String
    )

    @Query("""
        SELECT * FROM pending_posts
        WHERE status = 'SENT'
        ORDER BY localCreatedAt DESC
    """)
    fun observeSentPosts(): Flow<List<PendingPostEntity>>

    @Query("""
    UPDATE pending_posts
    SET status = 'PROCESSING',
        attempts = attempts + 1,
        lastError = NULL
    WHERE requestId = :requestId
      AND status IN ('PENDING', 'RETRY', 'PROCESSING')
""")
    suspend fun claimPending(requestId: String): Int
}