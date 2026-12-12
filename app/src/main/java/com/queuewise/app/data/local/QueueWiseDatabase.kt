package com.queuewise.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Local SQLite database managed by Room for persisting QueueWise tokens and sessions.
 */
@Database(
    entities = [
        ServiceEntity::class,
        QueueSessionEntity::class,
        QueueTokenEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class QueueWiseDatabase : RoomDatabase() {

    abstract fun queueDao(): QueueDao

    companion object {
        private const val DATABASE_NAME = "queuewise.db"

        @Volatile
        private var instance: QueueWiseDatabase? = null

        fun getInstance(context: Context): QueueWiseDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QueueWiseDatabase::class.java,
                    DATABASE_NAME
                ).build().also { db ->
                    instance = db
                }
            }
        }
    }
}
