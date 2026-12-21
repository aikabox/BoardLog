package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.excel.XlsxEngine
import com.example.data.local.BoardLogDao
import com.example.data.local.BoardLogPreferences
import com.example.data.local.GameEntity
import com.example.data.local.LedgerEntity
import com.example.data.local.MatchTargetEvening
import com.example.data.local.MoveEveningTarget
import com.example.data.local.PlayerEntity
import com.example.data.local.SyncFingerprint
import com.example.domain.model.ExcelHistoryState
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelParseResult
import com.example.domain.model.ExcelRowRecord
import com.example.domain.model.ExcelSyncStatus
import com.example.domain.model.GameSummary
import com.example.domain.model.LedgerSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.MatchParticipantDetail
import com.example.domain.model.PlayerSummary
import com.example.domain.stats.StatsEngine
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class BoardLogRepository(
  private val context: Context,
  private val dao: BoardLogDao,
  private val preferences: BoardLogPreferences,
) {
  val activeLedgerIdFlow: Flow<Long?> = preferences.activeLedgerIdFlow
  val minMatchesForTrophiesFlow: Flow<Int> = preferences.minMatchesForTrophiesFlow
  val minMatchesForLeaderboardFlow: Flow<Int> = preferences.minMatchesForLeaderboardFlow
  val weightedSmoothingKFlow: Flow<Int> = preferences.weightedSmoothingKFlow

  val ledgersFlow: Flow<List<LedgerSummary>> =
    dao.observeLedgersWithStats().map { rows ->
      rows.map { row ->
        val history =
          ExcelHistoryState(
            lastUriString = row.linkedExcelUri,
            lastFileName = row.linkedExcelName,
            lastExportEpochMs = row.lastExportEpochMs,
            lastSyncHash = row.lastSyncHash,
            lastSyncEpochMs = row.lastSyncEpochMs ?: row.lastExportEpochMs,
          )
        val hasLinkedFile =
          !history.lastFileName.isNullOrBlank() || !history.lastUriString.isNullOrBlank()
        val syncStatus =
          when {
            !hasLinkedFile -> ExcelSyncStatus.NO_FILE_LINKED
            history.lastSyncHash != null &&
              row.currentContentHash != null &&
              history.lastSyncHash == row.currentContentHash -> ExcelSyncStatus.SYNCED
            else -> ExcelSyncStatus.OUT_OF_SYNC
          }
        LedgerSummary(
          id = row.id,
          name = row.name,
          excelHistory = history,
          matchCount = row.matchCount,
          eveningCount = row.eveningCount,
          playerCount = row.playerCount,
          syncStatus = syncStatus,
          createdAt = row.createdAt,
        )
      }
    }

  fun gamesFlow(ledgerId: Long): Flow<List<GameSummary>> =
    dao.observeGames(ledgerId).map { list -> list.map { GameSummary(it.id, it.name) } }

  fun playersFlow(ledgerId: Long): Flow<List<PlayerSummary>> =
    dao.observePlayers(ledgerId).map { list ->
      list.map { PlayerSummary(it.id, it.name, it.colorHex) }
    }

  fun matchesFlow(ledgerId: Long): Flow<List<MatchDetail>> =
    combine(
      dao.observeMatches(ledgerId),
      dao.observeMatchEntries(ledgerId),
      dao.observeGames(ledgerId),
      dao.observePlayers(ledgerId),
    ) { matches, entries, games, players ->
      val gamesMap = games.associateBy { it.id }
      val playersMap = players.associateBy { it.id }
      val entriesByMatch = entries.groupBy { it.matchId }

      matches.map { match ->
        val gameName = gamesMap[match.gameId]?.name ?: "Gioco sconosciuto"
        val participants =
          entriesByMatch[match.id].orEmpty().mapNotNull { entry ->
            val player = playersMap[entry.playerId] ?: return@mapNotNull null
            MatchParticipantDetail(
              playerId = player.id,
              playerName = player.name,
              won = entry.won,
            )
          }
        MatchDetail(
          id = match.id,
          matchCode = match.matchCode,
          eveningCode = match.eveningCode,
          gameId = match.gameId,
          gameName = gameName,
          notes = match.notes,
          numericOrder = match.numericOrder,
          participants = participants,
        )
      }
    }

  suspend fun initializeLedgersIfNeeded() =
    withContext(Dispatchers.IO) {
      val ledgers = dao.getAllLedgersOnce()
      val legacyExcel = preferences.consumeLegacyExcelHistoryOnce()
      if (ledgers.isNotEmpty()) {
        val firstLedger = ledgers.first()
        if (
          legacyExcel != null &&
            firstLedger.linkedExcelName == null &&
            firstLedger.linkedExcelUri == null &&
            firstLedger.lastSyncHash == null
        ) {
          dao.restoreLegacyExcelMetadata(
            ledgerId = firstLedger.id,
            uri = legacyExcel.lastUriString,
            name = legacyExcel.lastFileName,
            exportMs = legacyExcel.lastExportEpochMs,
            syncHash = legacyExcel.lastSyncHash,
            syncMs = legacyExcel.lastSyncEpochMs,
          )
        }
        ledgers.forEach { ledger ->
          if (ledger.currentContentHash == null) {
            refreshLedgerContentHash(ledger.id)
          }
        }
        val storedActive = preferences.getActiveLedgerIdOnce()
        if (storedActive == null || ledgers.none { it.id == storedActive }) {
          preferences.setActiveLedgerId(firstLedger.id)
        }
      } else {
        if (preferences.getActiveLedgerIdOnce() != null) {
          preferences.setActiveLedgerId(null)
        }
      }
    }

  suspend fun selectActiveLedger(ledgerId: Long) =
    withContext(Dispatchers.IO) {
      preferences.setActiveLedgerId(ledgerId)
    }

  suspend fun createLedger(rawName: String): Result<LedgerSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Nome registro vuoto"))
      }
      val existing =
        dao.getAllLedgersOnce().firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.failure(
          IllegalStateException("Esiste già un registro chiamato '$name'")
        )
      }
      return@withContext try {
        val emptyHash = SyncFingerprint.compute(emptyList(), emptyList())
        val now = System.currentTimeMillis()
        val id =
          dao.insertLedger(
            LedgerEntity(
              name = name,
              currentContentHash = emptyHash,
              createdAt = now,
            )
          )
        preferences.setActiveLedgerId(id)
        Result.success(LedgerSummary(id = id, name = name, createdAt = now))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun createLedgerFromImport(
    rawName: String,
    preview: ExcelImportPreview,
    sourceUri: Uri?,
  ): Result<LedgerSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Nome registro vuoto"))
      }
      val existing =
        dao.getAllLedgersOnce().firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.failure(
          IllegalStateException("Esiste già un registro chiamato '$name'")
        )
      }
      return@withContext try {
        val now = System.currentTimeMillis()
        val id = dao.insertLedger(LedgerEntity(name = name, createdAt = now))
        dao.replaceAllFromImport(id, preview.matches)
        if (sourceUri != null) {
          takePersistablePermission(sourceUri)
        }
        val fileName = sourceUri?.let { queryDisplayName(it) } ?: preview.fileName
        val snapshot = loadSnapshotForExcelAndSync(id)
        val syncHash = SyncFingerprint.compute(snapshot.matchDetails, snapshot.playerSummaries)
        dao.updateLedgerImportedExcel(
          ledgerId = id,
          uri = sourceUri?.toString(),
          name = fileName,
          syncHash = syncHash,
          syncMs = System.currentTimeMillis(),
          contentHash = syncHash,
        )
        preferences.setActiveLedgerId(id)
        Result.success(LedgerSummary(id = id, name = name, createdAt = now))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renameLedger(ledgerId: Long, rawNewName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val newName = rawNewName.trim()
      if (newName.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Il nome non può essere vuoto"))
      }
      val conflict =
        dao.getAllLedgersOnce().firstOrNull {
          it.id != ledgerId && it.name.equals(newName, ignoreCase = true)
        }
      if (conflict != null) {
        return@withContext Result.failure(
          IllegalStateException("Esiste già un registro chiamato '$newName'")
        )
      }
      return@withContext try {
        dao.updateLedgerName(ledgerId, newName)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deleteLedger(ledgerId: Long): Result<Long?> =
    withContext(Dispatchers.IO) {
      return@withContext try {
        val currentActive = preferences.getActiveLedgerIdOnce()
        dao.deleteLedgerById(ledgerId)
        val remaining = dao.getAllLedgersOnce()
        val nextActive =
          when {
            remaining.isEmpty() -> null
            currentActive == ledgerId -> remaining.first().id
            else -> currentActive
          }
        preferences.setActiveLedgerId(nextActive)
        Result.success(nextActive)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun parseExcelFromUri(uri: Uri): ExcelParseResult =
    withContext(Dispatchers.IO) {
      try {
        val fileName = queryDisplayName(uri) ?: "registro.xlsx"
        val stream =
          context.contentResolver.openInputStream(uri)
            ?: return@withContext ExcelParseResult.Error("Impossibile aprire il file selezionato.")
        stream.use { XlsxEngine.parse(it, fileName) }
      } catch (e: Exception) {
        ExcelParseResult.Error("Accesso al file negato: ${e.localizedMessage ?: "errore I/O"}")
      }
    }

  suspend fun confirmImportIntoLedger(
    ledgerId: Long,
    preview: ExcelImportPreview,
    sourceUri: Uri?,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        dao.replaceAllFromImport(ledgerId, preview.matches)
        if (sourceUri != null) {
          takePersistablePermission(sourceUri)
        }
        val name = sourceUri?.let { queryDisplayName(it) } ?: preview.fileName
        val snapshot = loadSnapshotForExcelAndSync(ledgerId)
        val syncHash = SyncFingerprint.compute(snapshot.matchDetails, snapshot.playerSummaries)
        dao.updateLedgerImportedExcel(
          ledgerId = ledgerId,
          uri = sourceUri?.toString(),
          name = name,
          syncHash = syncHash,
          syncMs = System.currentTimeMillis(),
          contentHash = syncHash,
        )
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun exportLedgerToUri(ledgerId: Long, uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        takePersistablePermission(uri)
        val name = queryDisplayName(uri) ?: "BoardLog.xlsx"
        val syncHash = writeDatabaseToUri(ledgerId, uri)
        val now = System.currentTimeMillis()
        dao.updateLedgerExportedExcel(
          ledgerId = ledgerId,
          uri = uri.toString(),
          name = name,
          exportMs = now,
          syncHash = syncHash,
          contentHash = syncHash,
        )
        Result.success(name)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun setMinMatchesForTrophies(value: Int) {
    preferences.setMinMatchesForTrophies(value)
  }

  suspend fun setMinMatchesForLeaderboard(value: Int) {
    preferences.setMinMatchesForLeaderboard(value)
  }

  suspend fun setWeightedSmoothingK(value: Int) {
    preferences.setWeightedSmoothingK(value)
  }

  suspend fun saveMatch(
    ledgerId: Long,
    existingMatchId: Long?,
    target: MatchTargetEvening,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val matchCode =
          dao.saveMatchWithTarget(
            ledgerId = ledgerId,
            existingMatchId = existingMatchId,
            target = target,
            gameId = gameId,
            notes = notes,
            participants = participants,
          )
        refreshLedgerContentHash(ledgerId)
        Result.success(matchCode)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deleteMatch(ledgerId: Long, matchId: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        dao.deleteMatchAndRenumber(ledgerId, matchId)
        refreshLedgerContentHash(ledgerId)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun moveEvening(
    ledgerId: Long,
    sourceEveningCode: String,
    target: MoveEveningTarget,
  ): Result<String?> =
    withContext(Dispatchers.IO) {
      try {
        val newCode = dao.moveEveningAndRenumber(ledgerId, sourceEveningCode, target)
        if (newCode != null) {
          refreshLedgerContentHash(ledgerId)
        }
        Result.success(newCode)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addGame(ledgerId: Long, rawName: String): Result<GameSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Nome gioco vuoto"))
      val existing =
        dao.getAllGamesOnce(ledgerId).firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.success(GameSummary(existing.id, existing.name))
      }
      return@withContext try {
        val id = dao.insertGame(GameEntity(ledgerId = ledgerId, name = name))
        Result.success(GameSummary(id, name))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renameGame(ledgerId: Long, gameId: Long, rawNewName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val newName = rawNewName.trim()
      if (newName.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Il nome non può essere vuoto"))
      }
      val conflict =
        dao.getAllGamesOnce(ledgerId).firstOrNull {
          it.id != gameId && it.name.equals(newName, ignoreCase = true)
        }
      if (conflict != null) {
        return@withContext Result.failure(IllegalStateException("Esiste già un gioco chiamato '$newName'"))
      }
      return@withContext try {
        dao.updateGameName(gameId, newName)
        refreshLedgerContentHash(ledgerId)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addPlayer(ledgerId: Long, rawName: String): Result<PlayerSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Nome giocatore vuoto"))
      val existing =
        dao.getAllPlayersOnce(ledgerId).firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.success(PlayerSummary(existing.id, existing.name, existing.colorHex))
      }
      return@withContext try {
        val id = dao.insertPlayer(PlayerEntity(ledgerId = ledgerId, name = name))
        refreshLedgerContentHash(ledgerId)
        Result.success(PlayerSummary(id, name, null))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renamePlayer(ledgerId: Long, playerId: Long, rawNewName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val newName = rawNewName.trim()
      if (newName.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Il nome non può essere vuoto"))
      }
      val conflict =
        dao.getAllPlayersOnce(ledgerId).firstOrNull {
          it.id != playerId && it.name.equals(newName, ignoreCase = true)
        }
      if (conflict != null) {
        return@withContext Result.failure(
          IllegalStateException("Esiste già un giocatore chiamato '$newName'")
        )
      }
      return@withContext try {
        dao.updatePlayerName(playerId, newName)
        refreshLedgerContentHash(ledgerId)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun updatePlayerColor(playerId: Long, colorHex: String?): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        dao.updatePlayerColor(playerId, colorHex)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private suspend fun refreshLedgerContentHash(ledgerId: Long) {
    val snapshot = loadSnapshotForExcelAndSync(ledgerId)
    val contentHash = SyncFingerprint.compute(snapshot.matchDetails, snapshot.playerSummaries)
    dao.updateLedgerContentHash(ledgerId, contentHash)
  }

  private data class ExportSnapshot(
    val excelRows: List<ExcelRowRecord>,
    val matchDetails: List<MatchDetail>,
    val playerSummaries: List<PlayerSummary>,
  )

  private suspend fun loadSnapshotForExcelAndSync(ledgerId: Long): ExportSnapshot {
    val gamesMap = dao.getAllGamesOnce(ledgerId).associateBy { it.id }
    val playersMap = dao.getAllPlayersOnce(ledgerId).associateBy { it.id }
    val matches = dao.getAllMatchesOrderedOnce(ledgerId)
    val entriesByMatch = dao.getAllEntriesOnce(ledgerId).groupBy { it.matchId }

    val excelRows = mutableListOf<ExcelRowRecord>()
    val matchDetails = mutableListOf<MatchDetail>()

    for (match in matches) {
      val gameName = gamesMap[match.gameId]?.name ?: "Gioco"
      val participants =
        entriesByMatch[match.id].orEmpty().mapNotNull { entry ->
          val player = playersMap[entry.playerId] ?: return@mapNotNull null
          excelRows.add(
            ExcelRowRecord(
              matchCode = match.matchCode,
              eveningCode = match.eveningCode,
              gameName = gameName,
              playerName = player.name,
              won = entry.won,
              note = match.notes,
            )
          )
          MatchParticipantDetail(player.id, player.name, entry.won)
        }
      matchDetails.add(
        MatchDetail(
          id = match.id,
          matchCode = match.matchCode,
          eveningCode = match.eveningCode,
          gameId = match.gameId,
          gameName = gameName,
          notes = match.notes,
          numericOrder = match.numericOrder,
          participants = participants,
        )
      )
    }

    val playerSummaries = playersMap.values.map { PlayerSummary(it.id, it.name, it.colorHex) }
    return ExportSnapshot(excelRows, matchDetails, playerSummaries)
  }

  private suspend fun writeDatabaseToUri(ledgerId: Long, uri: Uri): String {
    val snapshot = loadSnapshotForExcelAndSync(ledgerId)
    val smoothingK = preferences.getWeightedSmoothingKOnce()
    val stats =
      StatsEngine.computePlayerStats(
        snapshot.playerSummaries,
        snapshot.matchDetails,
        weightedSmoothingK = smoothingK,
      )

    val buffer = ByteArrayOutputStream()
    XlsxEngine.write(buffer, snapshot.excelRows, stats)
    val bytes = buffer.toByteArray()

    val resolver: ContentResolver = context.contentResolver
    val stream =
      try {
        resolver.openOutputStream(uri, "wt")
      } catch (_: Exception) {
        resolver.openOutputStream(uri, "w")
      } ?: throw IllegalStateException("Stream di scrittura non disponibile per il file selezionato")

    stream.use { out ->
      out.write(bytes)
      out.flush()
    }
    return SyncFingerprint.compute(snapshot.matchDetails, snapshot.playerSummaries)
  }

  private fun takePersistablePermission(uri: Uri) {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    try {
      context.contentResolver.takePersistableUriPermission(uri, flags)
    } catch (_: SecurityException) {
      try {
        context.contentResolver.takePersistableUriPermission(
          uri,
          Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      } catch (_: SecurityException) {
        // Provider might grant temporary URI permission only
      }
    }
  }

  private fun queryDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
          } else null
        }
    } catch (_: Exception) {
      null
    }
  }
}
