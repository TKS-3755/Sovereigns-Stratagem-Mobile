package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [MatchRecord::class, MctsNodeEntity::class], version = 2, exportSchema = false)
abstract class SovereignDatabase : RoomDatabase() {

    abstract fun matchDao(): MatchDao
    abstract fun mctsDao(): MctsDao

    companion object {
        @Volatile
        private var INSTANCE: SovereignDatabase? = null

        fun getInstance(context: Context): SovereignDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SovereignDatabase::class.java,
                    "sovereign_stratagem.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
