package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [GameEntity::class, PlayerEntity::class, MatchEntity::class, MatchEntryEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class BoardLogDatabase : RoomDatabase() {
  abstract fun boardLogDao(): BoardLogDao

  companion object {
    @Volatile private var INSTANCE: BoardLogDatabase? = null

    fun getInstance(context: Context): BoardLogDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                BoardLogDatabase::class.java,
                "boardlog_db",
              )
              .build()
          INSTANCE = instance
          instance
        }
    }
  }
}
