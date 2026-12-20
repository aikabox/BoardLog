package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.domain.model.ParsedMatchGroup
import java.util.Locale
import kotlinx.coroutines.flow.Flow

data class LedgerWithStatsRow(
  val id: Long,
  val name: String,
  val linkedExcelUri: String?,
  val linkedExcelName: String?,
  val lastExportEpochMs: Long?,
  val lastSyncHash: String?,
  val lastSyncEpochMs: Long?,
  val currentContentHash: String?,
  val createdAt: Long,
  val matchCount: Int,
  val eveningCount: Int,
  val playerCount: Int,
)

@Dao
interface BoardLogDao {

  @Query(
    """
    SELECT l.id, l.name, l.linkedExcelUri, l.linkedExcelName, l.lastExportEpochMs,
      l.lastSyncHash, l.lastSyncEpochMs, l.currentContentHash, l.createdAt,
      (SELECT COUNT(*) FROM matches m WHERE m.ledgerId = l.id) AS matchCount,
      (SELECT COUNT(DISTINCT m.eveningCode) FROM matches m WHERE m.ledgerId = l.id) AS eveningCount,
      (SELECT COUNT(*) FROM players p WHERE p.ledgerId = l.id) AS playerCount
    FROM ledgers l
    ORDER BY l.createdAt ASC, l.id ASC
    """
  )
  fun observeLedgersWithStats(): Flow<List<LedgerWithStatsRow>>

  @Query("SELECT * FROM ledgers ORDER BY createdAt ASC, id ASC")
  suspend fun getAllLedgersOnce(): List<LedgerEntity>

  @Query("SELECT * FROM ledgers WHERE id = :ledgerId")
  suspend fun getLedgerByIdOnce(ledgerId: Long): LedgerEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertLedger(ledger: LedgerEntity): Long

  @Query("UPDATE ledgers SET name = :newName WHERE id = :ledgerId")
  suspend fun updateLedgerName(ledgerId: Long, newName: String)

  @Query(
    """
    UPDATE ledgers
    SET linkedExcelUri = :uri,
        linkedExcelName = :name,
        lastSyncHash = :syncHash,
        lastSyncEpochMs = :syncMs,
        currentContentHash = :contentHash
    WHERE id = :ledgerId
    """
  )
  suspend fun updateLedgerImportedExcel(
    ledgerId: Long,
    uri: String?,
    name: String,
    syncHash: String,
    syncMs: Long,
    contentHash: String,
  )

  @Query(
    """
    UPDATE ledgers
    SET linkedExcelUri = :uri,
        linkedExcelName = :name,
        lastExportEpochMs = :exportMs,
        lastSyncHash = :syncHash,
        lastSyncEpochMs = :exportMs,
        currentContentHash = :contentHash
    WHERE id = :ledgerId
    """
  )
  suspend fun updateLedgerExportedExcel(
    ledgerId: Long,
    uri: String,
    name: String,
    exportMs: Long,
    syncHash: String,
    contentHash: String,
  )

  @Query(
    """
    UPDATE ledgers
    SET linkedExcelUri = :uri,
        linkedExcelName = :name,
        lastExportEpochMs = :exportMs,
        lastSyncHash = :syncHash,
        lastSyncEpochMs = :syncMs
    WHERE id = :ledgerId
    """
  )
  suspend fun restoreLegacyExcelMetadata(
    ledgerId: Long,
    uri: String?,
    name: String?,
    exportMs: Long?,
    syncHash: String?,
    syncMs: Long?,
  )

  @Query("UPDATE ledgers SET currentContentHash = :contentHash WHERE id = :ledgerId")
  suspend fun updateLedgerContentHash(ledgerId: Long, contentHash: String)

  @Query("DELETE FROM ledgers WHERE id = :ledgerId")
  suspend fun deleteLedgerById(ledgerId: Long)

  @Query("SELECT * FROM games WHERE ledgerId = :ledgerId ORDER BY name COLLATE NOCASE ASC")
  fun observeGames(ledgerId: Long): Flow<List<GameEntity>>

  @Query("SELECT * FROM players WHERE ledgerId = :ledgerId ORDER BY name COLLATE NOCASE ASC")
  fun observePlayers(ledgerId: Long): Flow<List<PlayerEntity>>

  @Query("SELECT * FROM matches WHERE ledgerId = :ledgerId ORDER BY numericOrder DESC, id DESC")
  fun observeMatches(ledgerId: Long): Flow<List<MatchEntity>>

  @Query(
    """
    SELECT me.* FROM match_entries me
    INNER JOIN matches m ON me.matchId = m.id
    WHERE m.ledgerId = :ledgerId
    ORDER BY me.id ASC
    """
  )
  fun observeMatchEntries(ledgerId: Long): Flow<List<MatchEntryEntity>>

  @Query("SELECT * FROM games WHERE ledgerId = :ledgerId")
  suspend fun getAllGamesOnce(ledgerId: Long): List<GameEntity>

  @Query("SELECT * FROM players WHERE ledgerId = :ledgerId")
  suspend fun getAllPlayersOnce(ledgerId: Long): List<PlayerEntity>

  @Query("SELECT * FROM matches WHERE ledgerId = :ledgerId ORDER BY numericOrder ASC, id ASC")
  suspend fun getAllMatchesOrderedOnce(ledgerId: Long): List<MatchEntity>

  @Query(
    """
    SELECT me.* FROM match_entries me
    INNER JOIN matches m ON me.matchId = m.id
    WHERE m.ledgerId = :ledgerId
    ORDER BY me.id ASC
    """
  )
  suspend fun getAllEntriesOnce(ledgerId: Long): List<MatchEntryEntity>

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

  @Query("DELETE FROM match_entries WHERE matchId IN (SELECT id FROM matches WHERE ledgerId = :ledgerId)")
  suspend fun clearMatchEntriesForLedger(ledgerId: Long)

  @Query("DELETE FROM matches WHERE ledgerId = :ledgerId")
  suspend fun clearMatchesForLedger(ledgerId: Long)

  @Query("DELETE FROM games WHERE ledgerId = :ledgerId")
  suspend fun clearGamesForLedger(ledgerId: Long)

  @Query("DELETE FROM players WHERE ledgerId = :ledgerId")
  suspend fun clearPlayersForLedger(ledgerId: Long)

  @Transaction
  suspend fun replaceAllFromImport(ledgerId: Long, parsedMatches: List<ParsedMatchGroup>) {
    val existingColorsByName =
      getAllPlayersOnce(ledgerId).associate { it.name.trim().lowercase(Locale.ROOT) to it.colorHex }

    clearMatchEntriesForLedger(ledgerId)
    clearMatchesForLedger(ledgerId)
    clearGamesForLedger(ledgerId)
    clearPlayersForLedger(ledgerId)

    val gameIdsByLower = HashMap<String, Long>()
    val playerIdsByLower = HashMap<String, Long>()

    parsedMatches.forEachIndexed { index, group ->
      val gameKey = group.gameName.trim().lowercase(Locale.ROOT)
      val gameId =
        gameIdsByLower.getOrPut(gameKey) {
          insertGame(GameEntity(ledgerId = ledgerId, name = group.gameName.trim()))
        }

      val matchOrder = CodeFormatter.extractNumericOrder(group.matchCode, fallback = index + 1)
      val eveningOrder = CodeFormatter.extractNumericOrder(group.eveningCode, fallback = index + 1)

      val matchId =
        insertMatch(
          MatchEntity(
            ledgerId = ledgerId,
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
                  ledgerId = ledgerId,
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
    updates.forEach { upd ->
      updateTempMatchCode(upd.id, "__TMP_REINDEX__${upd.id}")
    }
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
    ledgerId: Long,
    existingMatchId: Long?,
    target: MatchTargetEvening,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ): String {
    val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
    val snapshots =
      getAllMatchesOrderedOnce(ledgerId).map {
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
            ledgerId = ledgerId,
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
  suspend fun deleteMatchAndRenumber(ledgerId: Long, matchId: Long) {
    val snapshots =
      getAllMatchesOrderedOnce(ledgerId).map {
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

  @Transaction
  suspend fun moveEveningAndRenumber(
    ledgerId: Long,
    sourceEveningCode: String,
    target: MoveEveningTarget,
  ): String? {
    val snapshots =
      getAllMatchesOrderedOnce(ledgerId).map {
        MatchOrderingSnapshot(
          id = it.id,
          matchCode = it.matchCode,
          eveningCode = it.eveningCode,
          eveningOrder = it.eveningOrder,
          numericOrder = it.numericOrder,
        )
      }
    val updates = CodeRenumberEngine.planMoveEvening(snapshots, sourceEveningCode, target)
    if (updates.isEmpty()) return null
    applyRenumberUpdates(updates)
    val sourceMatchId = snapshots.firstOrNull { it.eveningCode == sourceEveningCode }?.id
    return if (sourceMatchId != null) {
      updates.firstOrNull { it.id == sourceMatchId }?.eveningCode ?: sourceEveningCode
    } else {
      sourceEveningCode
    }
  }
}
