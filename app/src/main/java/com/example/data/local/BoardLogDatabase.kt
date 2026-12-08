package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [GameEntity::class, PlayerEntity::class, MatchEntity::class, MatchEntryEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class BoardLogDatabase : RoomDatabase() {
  abstract fun boardLogDao(): BoardLogDao

  companion object {
    @Volatile private var INSTANCE: BoardLogDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE players ADD COLUMN colorHex TEXT")
        }
      }

    fun getInstance(context: Context): BoardLogDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                BoardLogDatabase::class.java,
                "boardlog_db",
              )
              .addMigrations(MIGRATION_1_2)
              .build()
          INSTANCE = instance
          instance
        }
    }
  }
}
