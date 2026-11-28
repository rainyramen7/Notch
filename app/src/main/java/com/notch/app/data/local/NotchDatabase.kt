package com.notch.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.notch.app.data.model.ChildEntity
import com.notch.app.data.model.EntryEntity

@Database(
    entities = [ChildEntity::class, EntryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NotchDatabase : RoomDatabase() {
    abstract fun notchDao(): NotchDao

    companion object {
        @Volatile
        private var INSTANCE: NotchDatabase? = null

        fun getInstance(context: Context): NotchDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotchDatabase::class.java,
                    "notch.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
