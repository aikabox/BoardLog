package com.example.data.repository

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.excel.XlsxEngine
import com.example.data.local.BoardLogDao
import com.example.data.local.BoardLogPreferences
import com.example.data.local.CodeFormatter
import com.example.data.local.GameEntity
import com.example.data.local.PlayerEntity
import com.example.domain.model.ExcelHistoryState
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelParseResult
import com.example.domain.model.ExcelRowRecord
import com.example.domain.model.GameSummary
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
  val excelHistoryFlow: Flow<ExcelHistoryState> = preferences.excelHistoryStateFlow
  val minMatchesForTrophiesFlow: Flow<Int> = preferences.minMatchesForTrophiesFlow

  val gamesFlow: Flow<List<GameSummary>> =
    dao.observeGames().map { list -> list.map { GameSummary(it.id, it.name) } }

  val playersFlow: Flow<List<PlayerSummary>> =
    dao.observePlayers().map { list -> list.map { PlayerSummary(it.id, it.name, it.colorHex) } }

  val matchesFlow: Flow<List<MatchDetail>> =
    combine(
      dao.observeMatches(),
      dao.observeMatchEntries(),
      dao.observeGames(),
      dao.observePlayers(),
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

  suspend fun confirmImport(preview: ExcelImportPreview, sourceUri: Uri?): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        dao.replaceAllFromImport(preview.matches)
        if (sourceUri != null) {
          takePersistablePermission(sourceUri)
        }
        val name = sourceUri?.let { queryDisplayName(it) } ?: preview.fileName
        preferences.recordImportedFile(sourceUri?.toString(), name)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun exportToUri(uri: Uri): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        takePersistablePermission(uri)
        val name = queryDisplayName(uri) ?: "BoardLog.xlsx"
        writeDatabaseToUri(uri)
        preferences.recordExportedFile(uri.toString(), name)
        Result.success(name)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun setMinMatchesForTrophies(value: Int) {
    preferences.setMinMatchesForTrophies(value)
  }

  suspend fun saveMatch(
    existingMatchId: Long?,
    eveningCode: String,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val existingMatches = dao.getAllMatchesOrderedOnce()
        val matchCode =
          if (existingMatchId != null) {
            existingMatches.firstOrNull { it.id == existingMatchId }?.matchCode
              ?: CodeFormatter.nextCode(existingMatches.map { it.matchCode }, "P", 4)
          } else {
            CodeFormatter.nextCode(existingMatches.map { it.matchCode }, "P", 4)
          }

        dao.upsertMatch(
          existingMatchId = existingMatchId,
          matchCode = matchCode,
          eveningCode = eveningCode.trim(),
          gameId = gameId,
          notes = notes,
          participants = participants,
        )
        Result.success(matchCode)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deleteMatch(matchId: Long): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        dao.deleteMatchById(matchId)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addGame(rawName: String): Result<GameSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Nome gioco vuoto"))
      val existing =
        dao.getAllGamesOnce().firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.success(GameSummary(existing.id, existing.name))
      }
      return@withContext try {
        val id = dao.insertGame(GameEntity(name = name))
        Result.success(GameSummary(id, name))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renameGame(gameId: Long, rawNewName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val newName = rawNewName.trim()
      if (newName.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Il nome non può essere vuoto"))
      }
      val conflict =
        dao.getAllGamesOnce().firstOrNull { it.id != gameId && it.name.equals(newName, ignoreCase = true) }
      if (conflict != null) {
        return@withContext Result.failure(IllegalStateException("Esiste già un gioco chiamato '$newName'"))
      }
      return@withContext try {
        dao.updateGameName(gameId, newName)
        Result.success(Unit)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addPlayer(rawName: String): Result<PlayerSummary> =
    withContext(Dispatchers.IO) {
      val name = rawName.trim()
      if (name.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Nome giocatore vuoto"))
      val existing =
        dao.getAllPlayersOnce().firstOrNull { it.name.equals(name, ignoreCase = true) }
      if (existing != null) {
        return@withContext Result.success(PlayerSummary(existing.id, existing.name, existing.colorHex))
      }
      return@withContext try {
        val id = dao.insertPlayer(PlayerEntity(name = name))
        Result.success(PlayerSummary(id, name, null))
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renamePlayer(playerId: Long, rawNewName: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      val newName = rawNewName.trim()
      if (newName.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Il nome non può essere vuoto"))
      }
      val conflict =
        dao.getAllPlayersOnce().firstOrNull {
          it.id != playerId && it.name.equals(newName, ignoreCase = true)
        }
      if (conflict != null) {
        return@withContext Result.failure(
          IllegalStateException("Esiste già un giocatore chiamato '$newName'")
        )
      }
      return@withContext try {
        dao.updatePlayerName(playerId, newName)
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

  private suspend fun writeDatabaseToUri(uri: Uri) {
    val gamesMap = dao.getAllGamesOnce().associateBy { it.id }
    val playersMap = dao.getAllPlayersOnce().associateBy { it.id }
    val matches = dao.getAllMatchesOrderedOnce()
    val entriesByMatch = dao.getAllEntriesOnce().groupBy { it.matchId }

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
    val stats = StatsEngine.computePlayerStats(playerSummaries, matchDetails)

    val buffer = ByteArrayOutputStream()
    XlsxEngine.write(buffer, excelRows, stats)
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
