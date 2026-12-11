package com.erns.alertauni.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import com.erns.alertauni.data.model.NotificacionEntity

@Database(
    entities = [
        NotificacionEntity::class,
        PostDraftEntity::class,
        PendingPostEntity::class
    ],
    version = 3
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notificacionDao(): NotificacionDao
    abstract fun postDraftDao(): PostDraftDao
    abstract fun pendingPostDao(): PendingPostDao
    companion object {
        val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""CREATE TABLE post_drafts (
                    ownerUserId TEXT NOT NULL PRIMARY KEY, courseCatalogId TEXT NOT NULL,
                    title TEXT NOT NULL, content TEXT NOT NULL, isPrivate INTEGER NOT NULL,
                    receiverPrivate TEXT, allowComments INTEGER NOT NULL, updatedAt INTEGER NOT NULL)""")
                db.execSQL("""CREATE TABLE pending_posts (
                    requestId TEXT NOT NULL PRIMARY KEY, ownerUserId TEXT NOT NULL,
                    courseCatalogId TEXT NOT NULL, title TEXT NOT NULL, content TEXT NOT NULL,
                    isPrivate INTEGER NOT NULL, receiverPrivate TEXT, allowComments INTEGER NOT NULL,
                    status TEXT NOT NULL, attempts INTEGER NOT NULL, lastError TEXT,
                    localCreatedAt INTEGER NOT NULL, postId INTEGER, serverCreatedAt TEXT)""")
                db.execSQL("CREATE INDEX index_pending_posts_ownerUserId ON pending_posts(ownerUserId)")
                db.execSQL("CREATE INDEX index_pending_posts_status ON pending_posts(status)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        @JvmStatic
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "notificaciones-db"
                ).addMigrations(migration2To3).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
