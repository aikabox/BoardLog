package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "ledgers",
  indices = [Index(value = ["name"], unique = true)],
)
data class LedgerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val linkedExcelUri: String? = null,
  val linkedExcelName: String? = null,
  val lastExportEpochMs: Long? = null,
  val lastSyncHash: String? = null,
  val lastSyncEpochMs: Long? = null,
  val currentContentHash: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "games",
  foreignKeys =
    [
      ForeignKey(
        entity = LedgerEntity::class,
        parentColumns = ["id"],
        childColumns = ["ledgerId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["ledgerId", "name"], unique = true), Index(value = ["ledgerId"])],
)
data class GameEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val ledgerId: Long = 1L,
  val name: String,
)

@Entity(
  tableName = "players",
  foreignKeys =
    [
      ForeignKey(
        entity = LedgerEntity::class,
        parentColumns = ["id"],
        childColumns = ["ledgerId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["ledgerId", "name"], unique = true), Index(value = ["ledgerId"])],
)
data class PlayerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val ledgerId: Long = 1L,
  val name: String,
  val colorHex: String? = null,
)

@Entity(
  tableName = "matches",
  foreignKeys =
    [
      ForeignKey(
        entity = LedgerEntity::class,
        parentColumns = ["id"],
        childColumns = ["ledgerId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices =
    [
      Index(value = ["ledgerId", "matchCode"], unique = true),
      Index(value = ["ledgerId"]),
      Index(value = ["gameId"]),
    ],
)
data class MatchEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val ledgerId: Long = 1L,
  val matchCode: String,
  val eveningCode: String,
  val eveningOrder: Int,
  val gameId: Long,
  val notes: String? = null,
  val numericOrder: Int,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "match_entries",
  foreignKeys =
    [
      ForeignKey(
        entity = MatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["matchId"],
        onDelete = ForeignKey.CASCADE,
      ),
      ForeignKey(
        entity = PlayerEntity::class,
        parentColumns = ["id"],
        childColumns = ["playerId"],
        onDelete = ForeignKey.CASCADE,
      ),
    ],
  indices = [Index(value = ["matchId"]), Index(value = ["playerId"])],
)
data class MatchEntryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val matchId: Long,
  val playerId: Long,
  val won: Boolean,
)
