package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "games",
  indices = [Index(value = ["name"], unique = true)],
)
data class GameEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
)

@Entity(
  tableName = "players",
  indices = [Index(value = ["name"], unique = true)],
)
data class PlayerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val colorHex: String? = null,
)

@Entity(
  tableName = "matches",
  indices = [Index(value = ["matchCode"], unique = true), Index(value = ["gameId"])],
)
data class MatchEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
