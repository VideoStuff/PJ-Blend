package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomProjectorEntity::class,
        CustomScreenEntity::class,
        SavedProjectEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ThrowMapDatabase : RoomDatabase() {
    abstract fun throwMapDao(): ThrowMapDao

    companion object {
        @Volatile
        private var instance: ThrowMapDatabase? = null

        fun getInstance(context: Context): ThrowMapDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ThrowMapDatabase::class.java,
                    "throwmap_presets.db",
                ).build().also { instance = it }
            }
        }
    }
}
