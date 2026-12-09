package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.domain.model.ParsedMatchGroup
import java.util.Locale
import kotlinx.coroutines.flow.Flow

@Dao
interface BoardLogDao {

  @Query("SELECT * FROM games ORDER BY name COLLATE NOCASE ASC")
  fun observeGames(): Flow<List<GameEntity>>

  @Query("SELECT * FROM players ORDER BY name COLLATE NOCASE ASC")
  fun observePlayers(): Flow<List<PlayerEntity>>

  @Query("SELECT * FROM matches ORDER BY numericOrder DESC, id DESC")
  fun observeMatches(): Flow<List<MatchEntity>>

  @Query("SELECT * FROM match_entries ORDER BY id ASC")
  fun observeMatchEntries(): Flow<List<MatchEntryEntity>>

  @Query("SELECT COUNT(*) FROM matches")
  fun observeMatchCount(): Flow<Int>

  @Query("SELECT * FROM games")
  suspend fun getAllGamesOnce(): List<GameEntity>

  @Query("SELECT * FROM players")
  suspend fun getAllPlayersOnce(): List<PlayerEntity>

  @Query("SELECT * FROM matches ORDER BY numericOrder ASC, id ASC")
  suspend fun getAllMatchesOrderedOnce(): List<MatchEntity>

  @Query("SELECT * FROM match_entries ORDER BY id ASC")
  suspend fun getAllEntriesOnce(): List<MatchEntryEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertGame(game: GameEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertPlayer(player: PlayerEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMatch(match: MatchEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertEntries(entries: List<MatchEntryEntity>)

  @Query("DELETE FROM match_entries WHERE matchId = :matchId")
  suspend fun deleteEntriesForMatch(matchId: Long)

  @Query("DELETE FROM matches WHERE id = :matchId")
  suspend fun deleteMatchById(matchId: Long)

  @Query("UPDATE matches SET eveningCode = :eveningCode, eveningOrder = :eveningOrder, gameId = :gameId, notes = :notes WHERE id = :matchId")
  suspend fun updateMatchFields(
    matchId: Long,
    eveningCode: String,
    eveningOrder: Int,
    gameId: Long,
    notes: String?,
  )

  @Query("UPDATE matches SET matchCode = :matchCode, eveningCode = :eveningCode, eveningOrder = :eveningOrder, numericOrder = :numericOrder WHERE id = :matchId")
  suspend fun updateMatchOrdering(
    matchId: Long,
    matchCode: String,
    eveningCode: String,
    eveningOrder: Int,
    numericOrder: Int,
  )

  @Query("UPDATE matches SET matchCode = :tempCode WHERE id = :matchId")
  suspend fun updateTempMatchCode(matchId: Long, tempCode: String)

  @Query("UPDATE games SET name = :newName WHERE id = :gameId")
  suspend fun updateGameName(gameId: Long, newName: String)

  @Query("UPDATE players SET name = :newName WHERE id = :playerId")
  suspend fun updatePlayerName(playerId: Long, newName: String)

  @Query("UPDATE players SET colorHex = :colorHex WHERE id = :playerId")
  suspend fun updatePlayerColor(playerId: Long, colorHex: String?)

  @Query("DELETE FROM match_entries")
  suspend fun clearMatchEntries()

  @Query("DELETE FROM matches")
  suspend fun clearMatches()

  @Query("DELETE FROM games")
  suspend fun clearGames()

  @Query("DELETE FROM players")
  suspend fun clearPlayers()

  @Transaction
  suspend fun replaceAllFromImport(parsedMatches: List<ParsedMatchGroup>) {
    val existingColorsByName =
      getAllPlayersOnce().associate { it.name.trim().lowercase(Locale.ROOT) to it.colorHex }

    clearMatchEntries()
    clearMatches()
    clearGames()
    clearPlayers()

    val gameIdsByLower = HashMap<String, Long>()
    val playerIdsByLower = HashMap<String, Long>()

    parsedMatches.forEachIndexed { index, group ->
      val gameKey = group.gameName.trim().lowercase(Locale.ROOT)
      val gameId =
        gameIdsByLower.getOrPut(gameKey) {
          insertGame(GameEntity(name = group.gameName.trim()))
        }

      val matchOrder = CodeFormatter.extractNumericOrder(group.matchCode, fallback = index + 1)
      val eveningOrder = CodeFormatter.extractNumericOrder(group.eveningCode, fallback = index + 1)

      val matchId =
        insertMatch(
          MatchEntity(
            matchCode = group.matchCode.trim(),
            eveningCode = group.eveningCode.trim(),
            eveningOrder = eveningOrder,
            gameId = gameId,
            notes = group.note?.trim()?.takeIf { it.isNotEmpty() },
            numericOrder = matchOrder,
          )
        )

      val entries =
        group.entries.map { entry ->
          val playerKey = entry.playerName.trim().lowercase(Locale.ROOT)
          val playerId =
            playerIdsByLower.getOrPut(playerKey) {
              insertPlayer(
                PlayerEntity(
                  name = entry.playerName.trim(),
                  colorHex = existingColorsByName[playerKey],
                )
              )
            }
          MatchEntryEntity(matchId = matchId, playerId = playerId, won = entry.won)
        }
      insertEntries(entries)
    }
  }

  @Transaction
  suspend fun applyRenumberUpdates(updates: List<RenumberedMatchUpdate>) {
    if (updates.isEmpty()) return
    // Phase 1: assign collision-free temporary matchCodes so UNIQUE(matchCode) never fails
    updates.forEach { upd ->
      updateTempMatchCode(upd.id, "__TMP_REINDEX__${upd.id}")
    }
    // Phase 2: apply final sequential codes & orders
    updates.forEach { upd ->
      updateMatchOrdering(
        matchId = upd.id,
        matchCode = upd.matchCode,
        eveningCode = upd.eveningCode,
        eveningOrder = upd.eveningOrder,
        numericOrder = upd.numericOrder,
      )
    }
  }

  @Transaction
  suspend fun saveMatchWithTarget(
    existingMatchId: Long?,
    target: MatchTargetEvening,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ): String {
    val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
    val snapshots =
      getAllMatchesOrderedOnce().map {
        MatchOrderingSnapshot(
          id = it.id,
          matchCode = it.matchCode,
          eveningCode = it.eveningCode,
          eveningOrder = it.eveningOrder,
          numericOrder = it.numericOrder,
        )
      }

    if (existingMatchId == null) {
      val plan = CodeRenumberEngine.planInsertMatch(snapshots, target)
      applyRenumberUpdates(plan.updatesForExisting)
      val newMatchId =
        insertMatch(
          MatchEntity(
            matchCode = plan.newMatchCode,
            eveningCode = plan.newEveningCode,
            eveningOrder = plan.newEveningOrder,
            gameId = gameId,
            notes = cleanNotes,
            numericOrder = plan.newMatchOrder,
          )
        )
      insertEntries(
        participants.map { (playerId, won) ->
          MatchEntryEntity(matchId = newMatchId, playerId = playerId, won = won)
        }
      )
      return plan.newMatchCode
    } else {
      val current = snapshots.firstOrNull { it.id == existingMatchId }
        ?: throw IllegalStateException("Partita non trovata")

      val targetCode =
        when (target) {
          is MatchTargetEvening.ExistingOrEnd -> target.eveningCode.trim()
          is MatchTargetEvening.InsertBefore,
          is MatchTargetEvening.InsertAfter -> current.eveningCode
        }

      updateMatchFields(
        matchId = existingMatchId,
        eveningCode = current.eveningCode,
        eveningOrder = current.eveningOrder,
        gameId = gameId,
        notes = cleanNotes,
      )
      deleteEntriesForMatch(existingMatchId)
      insertEntries(
        participants.map { (playerId, won) ->
          MatchEntryEntity(matchId = existingMatchId, playerId = playerId, won = won)
        }
      )

      val updates = CodeRenumberEngine.planMoveExistingMatch(snapshots, existingMatchId, targetCode)
      applyRenumberUpdates(updates)
      return updates.firstOrNull { it.id == existingMatchId }?.matchCode ?: current.matchCode
    }
  }

  @Transaction
  suspend fun deleteMatchAndRenumber(matchId: Long) {
    val snapshots =
      getAllMatchesOrderedOnce().map {
        MatchOrderingSnapshot(
          id = it.id,
          matchCode = it.matchCode,
          eveningCode = it.eveningCode,
          eveningOrder = it.eveningOrder,
          numericOrder = it.numericOrder,
        )
      }
    deleteMatchById(matchId)
    val updates = CodeRenumberEngine.planDeleteMatch(snapshots, matchId)
    applyRenumberUpdates(updates)
  }
}
