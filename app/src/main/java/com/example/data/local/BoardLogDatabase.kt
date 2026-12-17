package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      LedgerEntity::class,
      GameEntity::class,
      PlayerEntity::class,
      MatchEntity::class,
      MatchEntryEntity::class,
    ],
  version = 3,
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

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `ledgers` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `linkedExcelUri` TEXT,
              `linkedExcelName` TEXT,
              `lastExportEpochMs` INTEGER,
              `lastSyncHash` TEXT,
              `lastSyncEpochMs` INTEGER,
              `currentContentHash` TEXT,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ledgers_name` ON `ledgers` (`name`)")

          val hasExistingData =
            db.query(
              "SELECT (SELECT COUNT(*) FROM games) + (SELECT COUNT(*) FROM players) + (SELECT COUNT(*) FROM matches)"
            ).use { cursor ->
              cursor.moveToFirst() && cursor.getLong(0) > 0L
            }

          if (hasExistingData) {
            val now = System.currentTimeMillis()
            db.execSQL(
              "INSERT INTO `ledgers` (`id`, `name`, `createdAt`) VALUES (1, 'Registro principale', $now)"
            )
          }

          db.execSQL(
            """
            CREATE TABLE `_tmp_match_entries_backup` (
              `id` INTEGER NOT NULL,
              `matchId` INTEGER NOT NULL,
              `playerId` INTEGER NOT NULL,
              `won` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "INSERT INTO `_tmp_match_entries_backup` (`id`, `matchId`, `playerId`, `won`) SELECT `id`, `matchId`, `playerId`, `won` FROM `match_entries`"
          )
          db.execSQL("DROP TABLE `match_entries`")

          db.execSQL(
            """
            CREATE TABLE `games_new` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `ledgerId` INTEGER NOT NULL,
              `name` TEXT NOT NULL,
              FOREIGN KEY(`ledgerId`) REFERENCES `ledgers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          if (hasExistingData) {
            db.execSQL("INSERT INTO `games_new` (`id`, `ledgerId`, `name`) SELECT `id`, 1, `name` FROM `games`")
          }
          db.execSQL("DROP TABLE `games`")
          db.execSQL("ALTER TABLE `games_new` RENAME TO `games`")
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_games_ledgerId_name` ON `games` (`ledgerId`, `name`)"
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_games_ledgerId` ON `games` (`ledgerId`)")

          db.execSQL(
            """
            CREATE TABLE `players_new` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `ledgerId` INTEGER NOT NULL,
              `name` TEXT NOT NULL,
              `colorHex` TEXT,
              FOREIGN KEY(`ledgerId`) REFERENCES `ledgers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          if (hasExistingData) {
            db.execSQL(
              "INSERT INTO `players_new` (`id`, `ledgerId`, `name`, `colorHex`) SELECT `id`, 1, `name`, `colorHex` FROM `players`"
            )
          }
          db.execSQL("DROP TABLE `players`")
          db.execSQL("ALTER TABLE `players_new` RENAME TO `players`")
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_players_ledgerId_name` ON `players` (`ledgerId`, `name`)"
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_players_ledgerId` ON `players` (`ledgerId`)")

          db.execSQL(
            """
            CREATE TABLE `matches_new` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `ledgerId` INTEGER NOT NULL,
              `matchCode` TEXT NOT NULL,
              `eveningCode` TEXT NOT NULL,
              `eveningOrder` INTEGER NOT NULL,
              `gameId` INTEGER NOT NULL,
              `notes` TEXT,
              `numericOrder` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL,
              FOREIGN KEY(`ledgerId`) REFERENCES `ledgers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          if (hasExistingData) {
            db.execSQL(
              """
              INSERT INTO `matches_new` (`id`, `ledgerId`, `matchCode`, `eveningCode`, `eveningOrder`, `gameId`, `notes`, `numericOrder`, `createdAt`)
              SELECT `id`, 1, `matchCode`, `eveningCode`, `eveningOrder`, `gameId`, `notes`, `numericOrder`, `createdAt` FROM `matches`
              """.trimIndent()
            )
          }
          db.execSQL("DROP TABLE `matches`")
          db.execSQL("ALTER TABLE `matches_new` RENAME TO `matches`")
          db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_matches_ledgerId_matchCode` ON `matches` (`ledgerId`, `matchCode`)"
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_matches_ledgerId` ON `matches` (`ledgerId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_matches_gameId` ON `matches` (`gameId`)")

          db.execSQL(
            """
            CREATE TABLE `match_entries` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `matchId` INTEGER NOT NULL,
              `playerId` INTEGER NOT NULL,
              `won` INTEGER NOT NULL,
              FOREIGN KEY(`matchId`) REFERENCES `matches`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
              FOREIGN KEY(`playerId`) REFERENCES `players`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          if (hasExistingData) {
            db.execSQL(
              "INSERT INTO `match_entries` (`id`, `matchId`, `playerId`, `won`) SELECT `id`, `matchId`, `playerId`, `won` FROM `_tmp_match_entries_backup`"
            )
          }
          db.execSQL("DROP TABLE `_tmp_match_entries_backup`")
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_match_entries_matchId` ON `match_entries` (`matchId`)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_match_entries_playerId` ON `match_entries` (`playerId`)"
          )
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
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .build()
          INSTANCE = instance
          instance
        }
    }
  }
}
