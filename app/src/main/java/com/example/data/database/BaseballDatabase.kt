package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.BaseballDao
import com.example.data.model.Game
import com.example.data.model.PlayRecord

@Database(entities = [Game::class, PlayRecord::class], version = 2, exportSchema = false)
abstract class BaseballDatabase : RoomDatabase() {
    abstract fun baseballDao(): BaseballDao

    companion object {
        @Volatile
        private var INSTANCE: BaseballDatabase? = null

        fun getDatabase(context: Context): BaseballDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BaseballDatabase::class.java,
                    "baseball_tracker_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
