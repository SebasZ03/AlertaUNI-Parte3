package com.erns.alertauni.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PostDraftDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDraft(draft: PostDraftEntity)

    @Query("""
        SELECT * FROM post_drafts
        WHERE ownerUserId = :ownerUserId
        LIMIT 1
    """)
    suspend fun getDraft(ownerUserId: String): PostDraftEntity?

    @Query("""
        DELETE FROM post_drafts
        WHERE ownerUserId = :ownerUserId
    """)
    suspend fun deleteDraft(ownerUserId: String)
}