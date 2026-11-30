package `in`.alzuhraacademy.portal.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import `in`.alzuhraacademy.portal.data.local.dao.CircleDao
import `in`.alzuhraacademy.portal.data.local.dao.DraftDao
import `in`.alzuhraacademy.portal.data.local.dao.MediaCacheDao
import `in`.alzuhraacademy.portal.data.local.dao.MessageDao
import `in`.alzuhraacademy.portal.data.local.dao.PendingMessageDao
import `in`.alzuhraacademy.portal.data.local.entity.AttachmentEntity
import `in`.alzuhraacademy.portal.data.local.entity.CircleEntity
import `in`.alzuhraacademy.portal.data.local.entity.DraftEntity
import `in`.alzuhraacademy.portal.data.local.entity.MediaCacheIndexEntity
import `in`.alzuhraacademy.portal.data.local.entity.MessageEntity
import `in`.alzuhraacademy.portal.data.local.entity.PendingMessageEntity

@Database(
    entities = [
        CircleEntity::class,
        MessageEntity::class,
        AttachmentEntity::class,
        PendingMessageEntity::class,
        DraftEntity::class,
        MediaCacheIndexEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AlZuhraDatabase : RoomDatabase() {
    abstract fun circleDao(): CircleDao
    abstract fun messageDao(): MessageDao
    abstract fun pendingMessageDao(): PendingMessageDao
    abstract fun draftDao(): DraftDao
    abstract fun mediaCacheDao(): MediaCacheDao

    companion object {
        const val DB_NAME = "alzuhra_portal_room.db"

        fun create(context: Context): AlZuhraDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AlZuhraDatabase::class.java,
                DB_NAME
            ).fallbackToDestructiveMigration(true)
                .build()
        }
    }
}
