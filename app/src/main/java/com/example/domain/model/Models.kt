package com.example.domain.model

data class ExcelRowRecord(
  val matchCode: String,
  val eveningCode: String,
  val gameName: String,
  val playerName: String,
  val won: Boolean,
  val note: String?,
)

data class ParsedMatchGroup(
  val matchCode: String,
  val eveningCode: String,
  val gameName: String,
  val note: String?,
  val entries: List<ParsedPlayerEntry>,
)

data class ParsedPlayerEntry(val playerName: String, val won: Boolean)

data class ExcelImportPreview(
  val fileName: String,
  val totalRows: Int,
  val skippedRows: Int,
  val matches: List<ParsedMatchGroup>,
  val uniqueEvenings: Int,
  val uniqueGames: Int,
  val uniquePlayers: Int,
  val notesCount: Int,
  val warnings: List<String>,
)

sealed interface ExcelParseResult {
  data class Success(val preview: ExcelImportPreview) : ExcelParseResult

  data class Error(val message: String) : ExcelParseResult
}

enum class ExcelSyncStatus {
  SYNCED,
  OUT_OF_SYNC,
  NO_FILE_LINKED,
}

data class ExcelHistoryState(
  val lastUriString: String? = null,
  val lastFileName: String? = null,
  val lastExportEpochMs: Long? = null,
  val lastSyncHash: String? = null,
  val lastSyncEpochMs: Long? = null,
)

data class LedgerSummary(
  val id: Long,
  val name: String,
  val excelHistory: ExcelHistoryState = ExcelHistoryState(),
  val matchCount: Int = 0,
  val eveningCount: Int = 0,
  val playerCount: Int = 0,
  val syncStatus: ExcelSyncStatus = ExcelSyncStatus.NO_FILE_LINKED,
  val createdAt: Long = 0L,
)

data class MatchParticipantDetail(val playerId: Long, val playerName: String, val won: Boolean)

data class MatchDetail(
  val id: Long,
  val matchCode: String,
  val eveningCode: String,
  val gameId: Long,
  val gameName: String,
  val notes: String?,
  val numericOrder: Int,
  val participants: List<MatchParticipantDetail>,
)

data class PlayerSummary(val id: Long, val name: String, val colorHex: String? = null)

data class GameSummary(val id: Long, val name: String)

data class EveningSummary(
  val code: String,
  val numericOrder: Int,
  val matches: List<MatchDetail>,
  val mvpName: String?,
  val mvpWins: Int,
  val uniqueGamesCount: Int,
  val uniquePlayersCount: Int,
)

data class PlayerGameBreakdown(
  val gameId: Long,
  val gameName: String,
  val matchesPlayed: Int,
  val wins: Int,
  val winRatePercent: Double,
)

data class PlayerStats(
  val playerId: Long,
  val playerName: String,
  val colorHex: String? = null,
  val matchesPlayed: Int,
  val wins: Int,
  val winRatePercent: Double,
  val weightedExpectedWins: Double,
  val weightedActualWins: Double,
  val weightedPerformanceIndex: Double,
  val favoriteGame: String?,
  val distinctGamesPlayed: Int,
  val eveningsPlayed: Int = 0,
  val mvpCount: Int = 0,
  val gameBreakdown: List<PlayerGameBreakdown> = emptyList(),
)

data class GameFrequencyStats(
  val gameId: Long,
  val gameName: String,
  val matchCount: Int,
  val sharePercent: Double,
  val avgPlayers: Double,
  val distinctPlayers: Int,
  val topWinnerName: String?,
  val topWinnerWins: Int,
  val lastPlayedEveningCode: String? = null,
  val lastPlayedEveningOrder: Int = -1,
  val lastPlayedMatchOrder: Int = -1,
)

data class GamePlayerStanding(
  val playerId: Long,
  val playerName: String,
  val colorHex: String? = null,
  val wins: Int,
  val matchesPlayed: Int,
  val winRatePercent: Double,
)

data class HeadToHeadStats(
  val playerA: PlayerSummary,
  val playerB: PlayerSummary,
  val sharedMatches: Int,
  val winsA: Int,
  val winsB: Int,
  val coWins: Int,
  val otherPlayerWins: Int,
  val commonGames: List<Pair<String, Int>>,
)

enum class TrophyType {
  CECCHINO,
  SFIGATO,
  MVP,
  GAME_GOAT,
  SEMPRE_AL_TAVOLO,
  SOPRA_LA_MEDIA,
}

data class TrophyAward(
  val type: TrophyType,
  val emoji: String,
  val title: String,
  val subtitle: String,
  val playerNames: List<String>,
  val metricText: String,
)
