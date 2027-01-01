package com.novaai.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.novaai.database.dao.ConversationDao
import com.novaai.database.dao.MessageDao
import com.novaai.database.dao.ProviderDao
import com.novaai.database.entity.ConversationEntity
import com.novaai.database.entity.MessageEntity
import com.novaai.database.entity.ProviderEntity

@Database(
    entities = [ProviderEntity::class, ConversationEntity::class, MessageEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "novaai.db",
                ).fallbackToDestructiveMigration(false).build().also { instance = it }
            }
    }
}
