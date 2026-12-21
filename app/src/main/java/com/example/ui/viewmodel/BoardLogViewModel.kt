package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.BoardLogDatabase
import com.example.data.local.BoardLogPreferences
import com.example.data.local.MatchTargetEvening
import com.example.data.local.MoveEveningTarget
import com.example.data.local.SyncFingerprint
import com.example.data.repository.BoardLogRepository
import com.example.data.update.AppUpdateManager
import com.example.data.update.AppUpdateState
import com.example.data.update.GitHubReleaseInfo
import com.example.domain.model.EveningSummary
import com.example.domain.model.ExcelHistoryState
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelParseResult
import com.example.domain.model.ExcelSyncStatus
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.GameSummary
import com.example.domain.model.HeadToHeadStats
import com.example.domain.model.LedgerSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerStats
import com.example.domain.model.PlayerSummary
import com.example.domain.model.TrophyAward
import com.example.domain.stats.StatsEngine
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BoardLogUiState(
  val isLoadingInitial: Boolean = true,
  val ledgers: List<LedgerSummary> = emptyList(),
  val activeLedger: LedgerSummary? = null,
  val isLedgerHubOpen: Boolean = false,
  val hasData: Boolean = false,
  val matches: List<MatchDetail> = emptyList(),
  val games: List<GameSummary> = emptyList(),
  val players: List<PlayerSummary> = emptyList(),
  val playerStats: List<PlayerStats> = emptyList(),
  val gameStats: List<GameFrequencyStats> = emptyList(),
  val dustyShelfGames: List<GameFrequencyStats> = emptyList(),
  val evenings: List<EveningSummary> = emptyList(),
  val trophies: List<TrophyAward> = emptyList(),
  val headToHead: HeadToHeadStats? = null,
  val h2hPlayerAId: Long? = null,
  val h2hPlayerBId: Long? = null,
  val eveningFilterGameId: Long? = null,
  val eveningFilterPlayerIds: Set<Long> = emptySet(),
  val excelHistory: ExcelHistoryState = ExcelHistoryState(),
  val excelSyncStatus: ExcelSyncStatus = ExcelSyncStatus.NO_FILE_LINKED,
  val minMatchesForTrophies: Int = 3,
  val minMatchesForLeaderboard: Int = 3,
  val weightedSmoothingK: Int = 2,
  val pendingImportPreview: ExcelImportPreview? = null,
  val pendingImportUri: Uri? = null,
  val pendingImportCreatesNewLedger: Boolean = false,
  val showExportOptionsDialog: Boolean = false,
  val pendingImportAfterBackup: Boolean = false,
  val appUpdateState: AppUpdateState = AppUpdateState.Idle,
  val isBusy: Boolean = false,
  val errorMessage: String? = null,
  val snackbarMessage: String? = null,
)

private data class TransientState(
  val isInitialized: Boolean = false,
  val isLedgerHubOpen: Boolean = false,
  val h2hPlayerAId: Long? = null,
  val h2hPlayerBId: Long? = null,
  val eveningFilterGameId: Long? = null,
  val eveningFilterPlayerIds: Set<Long> = emptySet(),
  val pendingImportPreview: ExcelImportPreview? = null,
  val pendingImportUri: Uri? = null,
  val pendingImportCreatesNewLedger: Boolean = false,
  val showExportOptionsDialog: Boolean = false,
  val pendingImportAfterBackup: Boolean = false,
  val appUpdateState: AppUpdateState = AppUpdateState.Idle,
  val isBusy: Boolean = false,
  val errorMessage: String? = null,
  val snackbarMessage: String? = null,
)

private data class LedgerDataSnapshot(
  val ledgers: List<LedgerSummary>,
  val activeLedger: LedgerSummary?,
  val matches: List<MatchDetail>,
  val games: List<GameSummary>,
  val players: List<PlayerSummary>,
)

private data class StatsParameters(
  val minMatchesForTrophies: Int = 3,
  val minMatchesForLeaderboard: Int = 3,
  val weightedSmoothingK: Int = 2,
)

class BoardLogViewModel(application: Application) : AndroidViewModel(application) {

  private val preferences = BoardLogPreferences(application.applicationContext)

  private val repository: BoardLogRepository =
    BoardLogRepository(
      context = application.applicationContext,
      dao = BoardLogDatabase.getInstance(application.applicationContext).boardLogDao(),
      preferences = preferences,
    )

  private val updateManager = AppUpdateManager(application.applicationContext)
  private var updateDownloadJob: Job? = null

  private val transient = MutableStateFlow(TransientState())

  init {
    viewModelScope.launch {
      repository.initializeLedgersIfNeeded()
      transient.update { it.copy(isInitialized = true) }
    }
    viewModelScope.launch {
      val lastCheckMs = preferences.getLastUpdateCheckMsOnce()
      val oneDayMs = 24L * 60L * 60L * 1000L
      if (System.currentTimeMillis() - lastCheckMs >= oneDayMs) {
        checkForUpdates(silent = true)
      }
    }
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private val activeLedgerDataFlow =
    combine(repository.ledgersFlow, repository.activeLedgerIdFlow) { ledgers, activeId ->
        val active = ledgers.firstOrNull { it.id == activeId } ?: ledgers.firstOrNull()
        ledgers to active
      }
      .flatMapLatest { (ledgers, active) ->
        if (active == null) {
          flowOf(LedgerDataSnapshot(ledgers, null, emptyList(), emptyList(), emptyList()))
        } else {
          combine(
            repository.matchesFlow(active.id),
            repository.gamesFlow(active.id),
            repository.playersFlow(active.id),
          ) { matches, games, players ->
            LedgerDataSnapshot(ledgers, active, matches, games, players)
          }
        }
      }

  private val statsParametersFlow =
    combine(
      repository.minMatchesForTrophiesFlow,
      repository.minMatchesForLeaderboardFlow,
      repository.weightedSmoothingKFlow,
    ) { minTrophies, minLeaderboard, smoothingK ->
      StatsParameters(
        minMatchesForTrophies = minTrophies,
        minMatchesForLeaderboard = minLeaderboard,
        weightedSmoothingK = smoothingK,
      )
    }

  val uiState: StateFlow<BoardLogUiState> =
    combine(activeLedgerDataFlow, statsParametersFlow, transient) {
        core,
        statsParams,
        ui ->
        val playerStats =
          StatsEngine.computePlayerStats(
            core.players,
            core.matches,
            weightedSmoothingK = statsParams.weightedSmoothingK,
          )
        val gameStats = StatsEngine.computeGameFrequency(core.games, core.matches)
        val dustyShelf = StatsEngine.computeDustyShelfGames(gameStats, limit = 5)
        val evenings = StatsEngine.computeEvenings(core.matches)
        val trophies =
          StatsEngine.computeTrophies(playerStats, core.matches, statsParams.minMatchesForTrophies)

        val resolvedAId =
          ui.h2hPlayerAId?.takeIf { id -> core.players.any { it.id == id } }
            ?: core.players.getOrNull(0)?.id
        val resolvedBId =
          ui.h2hPlayerBId?.takeIf { id -> core.players.any { it.id == id } && id != resolvedAId }
            ?: core.players.firstOrNull { it.id != resolvedAId }?.id

        val h2h =
          if (resolvedAId != null && resolvedBId != null) {
            val pA = core.players.first { it.id == resolvedAId }
            val pB = core.players.first { it.id == resolvedBId }
            StatsEngine.computeHeadToHead(pA, pB, core.matches)
          } else {
            null
          }

        val hasData =
          core.matches.isNotEmpty() || core.games.isNotEmpty() || core.players.isNotEmpty()

        val activeExcel = core.activeLedger?.excelHistory ?: ExcelHistoryState()
        val currentSyncHash = SyncFingerprint.compute(core.matches, core.players)
        val hasLinkedFile =
          !activeExcel.lastFileName.isNullOrBlank() || !activeExcel.lastUriString.isNullOrBlank()
        val excelSyncStatus =
          when {
            !hasLinkedFile -> ExcelSyncStatus.NO_FILE_LINKED
            activeExcel.lastSyncHash != null && activeExcel.lastSyncHash == currentSyncHash ->
              ExcelSyncStatus.SYNCED
            else -> ExcelSyncStatus.OUT_OF_SYNC
          }

        BoardLogUiState(
          isLoadingInitial = !ui.isInitialized,
          ledgers = core.ledgers,
          activeLedger = core.activeLedger,
          isLedgerHubOpen = ui.isLedgerHubOpen || (ui.isInitialized && core.activeLedger == null),
          hasData = hasData,
          matches = core.matches,
          games = core.games,
          players = core.players,
          playerStats = playerStats,
          gameStats = gameStats,
          dustyShelfGames = dustyShelf,
          evenings = evenings,
          trophies = trophies,
          headToHead = h2h,
          h2hPlayerAId = resolvedAId,
          h2hPlayerBId = resolvedBId,
          eveningFilterGameId =
            ui.eveningFilterGameId?.takeIf { id -> core.games.any { it.id == id } },
          eveningFilterPlayerIds =
            ui.eveningFilterPlayerIds.filterTo(HashSet()) { id -> core.players.any { it.id == id } },
          excelHistory = activeExcel,
          excelSyncStatus = excelSyncStatus,
          minMatchesForTrophies = statsParams.minMatchesForTrophies,
          minMatchesForLeaderboard = statsParams.minMatchesForLeaderboard,
          weightedSmoothingK = statsParams.weightedSmoothingK,
          pendingImportPreview = ui.pendingImportPreview,
          pendingImportUri = ui.pendingImportUri,
          pendingImportCreatesNewLedger = ui.pendingImportCreatesNewLedger,
          showExportOptionsDialog = ui.showExportOptionsDialog,
          pendingImportAfterBackup = ui.pendingImportAfterBackup,
          appUpdateState = ui.appUpdateState,
          isBusy = ui.isBusy,
          errorMessage = ui.errorMessage,
          snackbarMessage = ui.snackbarMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BoardLogUiState(isLoadingInitial = true),
      )

  fun openLedgerHub() {
    transient.update { it.copy(isLedgerHubOpen = true) }
  }

  fun closeLedgerHub() {
    if (uiState.value.activeLedger == null) return
    transient.update { it.copy(isLedgerHubOpen = false) }
  }

  fun selectLedger(ledgerId: Long) {
    viewModelScope.launch {
      repository.selectActiveLedger(ledgerId)
      transient.update {
        it.copy(
          isLedgerHubOpen = false,
          h2hPlayerAId = null,
          h2hPlayerBId = null,
          eveningFilterGameId = null,
          eveningFilterPlayerIds = emptySet(),
        )
      }
    }
  }

  fun createEmptyLedger(name: String) {
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      repository
        .createLedger(name)
        .onSuccess { ledger ->
          transient.update {
            it.copy(
              isBusy = false,
              isLedgerHubOpen = false,
              h2hPlayerAId = null,
              h2hPlayerBId = null,
              eveningFilterGameId = null,
              eveningFilterPlayerIds = emptySet(),
              snackbarMessage = "Registro '${ledger.name}' creato",
            )
          }
        }
        .onFailure { err ->
          transient.update {
            it.copy(
              isBusy = false,
              errorMessage = err.localizedMessage ?: "Errore nella creazione del registro",
            )
          }
        }
    }
  }

  fun renameLedger(ledgerId: Long, newName: String) {
    viewModelScope.launch {
      repository
        .renameLedger(ledgerId, newName)
        .onSuccess {
          transient.update { it.copy(snackbarMessage = "Registro rinominato") }
        }
        .onFailure { err ->
          transient.update {
            it.copy(errorMessage = err.localizedMessage ?: "Errore nella rinomina del registro")
          }
        }
    }
  }

  fun deleteLedger(ledgerId: Long) {
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      repository
        .deleteLedger(ledgerId)
        .onSuccess {
          transient.update {
            it.copy(
              isBusy = false,
              h2hPlayerAId = null,
              h2hPlayerBId = null,
              eveningFilterGameId = null,
              eveningFilterPlayerIds = emptySet(),
              snackbarMessage = "Registro eliminato",
            )
          }
        }
        .onFailure { err ->
          transient.update {
            it.copy(
              isBusy = false,
              errorMessage = err.localizedMessage ?: "Errore nell'eliminazione del registro",
            )
          }
        }
    }
  }

  fun onExcelFilePickedForImport(uri: Uri, createNewLedger: Boolean) {
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true, errorMessage = null) }
      when (val result = repository.parseExcelFromUri(uri)) {
        is ExcelParseResult.Success -> {
          transient.update {
            it.copy(
              isBusy = false,
              pendingImportPreview = result.preview,
              pendingImportUri = uri,
              pendingImportCreatesNewLedger = createNewLedger,
            )
          }
        }
        is ExcelParseResult.Error -> {
          transient.update { it.copy(isBusy = false, errorMessage = result.message) }
        }
      }
    }
  }

  fun confirmImportNow(newLedgerName: String? = null) {
    val preview = transient.value.pendingImportPreview ?: return
    val uri = transient.value.pendingImportUri
    val createsNewLedger = transient.value.pendingImportCreatesNewLedger
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      if (createsNewLedger) {
        val desiredName =
          newLedgerName?.trim()?.takeIf { it.isNotEmpty() }
            ?: preview.fileName.substringBeforeLast('.', preview.fileName)
        repository
          .createLedgerFromImport(desiredName, preview, uri)
          .onSuccess { ledger ->
            transient.update {
              it.copy(
                isBusy = false,
                isLedgerHubOpen = false,
                pendingImportPreview = null,
                pendingImportUri = null,
                pendingImportCreatesNewLedger = false,
                pendingImportAfterBackup = false,
                h2hPlayerAId = null,
                h2hPlayerBId = null,
                eveningFilterGameId = null,
                eveningFilterPlayerIds = emptySet(),
                snackbarMessage =
                  "Creato '${ledger.name}' con ${preview.matches.size} partite",
              )
            }
          }
          .onFailure { err ->
            transient.update {
              it.copy(
                isBusy = false,
                errorMessage = err.localizedMessage ?: "Errore durante l'importazione",
              )
            }
          }
      } else {
        val ledgerId = uiState.value.activeLedger?.id
        if (ledgerId == null) {
          transient.update { it.copy(isBusy = false) }
          return@launch
        }
        repository
          .confirmImportIntoLedger(ledgerId, preview, uri)
          .onSuccess {
            transient.update {
              it.copy(
                isBusy = false,
                pendingImportPreview = null,
                pendingImportUri = null,
                pendingImportCreatesNewLedger = false,
                pendingImportAfterBackup = false,
                h2hPlayerAId = null,
                h2hPlayerBId = null,
                eveningFilterGameId = null,
                eveningFilterPlayerIds = emptySet(),
                snackbarMessage = "Importate ${preview.matches.size} partite con successo",
              )
            }
          }
          .onFailure { err ->
            transient.update {
              it.copy(
                isBusy = false,
                errorMessage = err.localizedMessage ?: "Errore durante l'importazione",
              )
            }
          }
      }
    }
  }

  fun dismissImportPreview() {
    transient.update {
      it.copy(
        pendingImportPreview = null,
        pendingImportUri = null,
        pendingImportCreatesNewLedger = false,
        pendingImportAfterBackup = false,
      )
    }
  }

  fun openExportOptions(forBackupBeforeImport: Boolean = false) {
    transient.update {
      it.copy(
        showExportOptionsDialog = true,
        pendingImportAfterBackup = forBackupBeforeImport,
      )
    }
  }

  fun dismissExportOptions() {
    transient.update {
      it.copy(
        showExportOptionsDialog = false,
        pendingImportAfterBackup = false,
      )
    }
  }

  fun overwriteLastKnownFile() {
    val uriStr = uiState.value.excelHistory.lastUriString
    if (uriStr.isNullOrBlank()) {
      transient.update {
        it.copy(errorMessage = "Nessun file precedente disponibile. Scegli un file o creane uno nuovo.")
      }
      return
    }
    exportToUri(Uri.parse(uriStr))
  }

  fun exportToUri(uri: Uri) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      repository
        .exportLedgerToUri(ledgerId, uri)
        .onSuccess { fileName ->
          val shouldContinueImport = transient.value.pendingImportAfterBackup
          val pendingPreview = transient.value.pendingImportPreview
          val pendingUri = transient.value.pendingImportUri

          if (shouldContinueImport && pendingPreview != null) {
            repository
              .confirmImportIntoLedger(ledgerId, pendingPreview, pendingUri)
              .onSuccess {
                transient.update {
                  it.copy(
                    isBusy = false,
                    showExportOptionsDialog = false,
                    pendingImportAfterBackup = false,
                    pendingImportPreview = null,
                    pendingImportUri = null,
                    pendingImportCreatesNewLedger = false,
                    h2hPlayerAId = null,
                    h2hPlayerBId = null,
                    eveningFilterGameId = null,
                    eveningFilterPlayerIds = emptySet(),
                    snackbarMessage =
                      "Backup salvato ($fileName) e importate ${pendingPreview.matches.size} partite",
                  )
                }
              }
              .onFailure { err ->
                transient.update {
                  it.copy(
                    isBusy = false,
                    showExportOptionsDialog = false,
                    pendingImportAfterBackup = false,
                    errorMessage =
                      "Backup salvato, ma errore nell'importazione: ${err.localizedMessage ?: "errore"}",
                  )
                }
              }
          } else {
            transient.update {
              it.copy(
                isBusy = false,
                showExportOptionsDialog = false,
                pendingImportAfterBackup = false,
                snackbarMessage = "Esportazione completata: $fileName",
              )
            }
          }
        }
        .onFailure { err ->
          transient.update {
            it.copy(
              isBusy = false,
              showExportOptionsDialog = false,
              errorMessage =
                "Impossibile scrivere sul file selezionato (${err.localizedMessage ?: "permesso non disponibile"}). Prova a sceglierlo manualmente o a crearne uno nuovo.",
            )
          }
        }
    }
  }

  fun setMinMatchesForTrophies(value: Int) {
    viewModelScope.launch { repository.setMinMatchesForTrophies(value) }
  }

  fun setMinMatchesForLeaderboard(value: Int) {
    viewModelScope.launch { repository.setMinMatchesForLeaderboard(value) }
  }

  fun setWeightedSmoothingK(value: Int) {
    viewModelScope.launch { repository.setWeightedSmoothingK(value) }
  }

  fun selectHeadToHeadPlayers(playerAId: Long, playerBId: Long) {
    transient.update { it.copy(h2hPlayerAId = playerAId, h2hPlayerBId = playerBId) }
  }

  fun setEveningGameFilter(gameId: Long?) {
    transient.update { it.copy(eveningFilterGameId = gameId) }
  }

  fun setEveningPlayerFilters(playerIds: Set<Long>) {
    transient.update { it.copy(eveningFilterPlayerIds = playerIds) }
  }

  fun openEveningsWithFilter(playerId: Long, gameId: Long) {
    transient.update {
      it.copy(
        eveningFilterGameId = gameId,
        eveningFilterPlayerIds = setOf(playerId),
      )
    }
  }

  fun clearEveningFilters() {
    transient.update { state ->
      if (state.eveningFilterGameId == null && state.eveningFilterPlayerIds.isEmpty()) state
      else state.copy(eveningFilterGameId = null, eveningFilterPlayerIds = emptySet())
    }
  }

  fun saveMatch(
    existingMatchId: Long?,
    target: MatchTargetEvening,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
    onSaved: () -> Unit = {},
  ) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      repository
        .saveMatch(ledgerId, existingMatchId, target, gameId, notes, participants)
        .onSuccess { code ->
          transient.update {
            it.copy(
              isBusy = false,
              snackbarMessage =
                if (existingMatchId == null) "Partita $code registrata"
                else "Partita $code aggiornata",
            )
          }
          onSaved()
        }
        .onFailure { err ->
          transient.update {
            it.copy(
              isBusy = false,
              errorMessage = err.localizedMessage ?: "Errore nel salvataggio partita",
            )
          }
        }
    }
  }

  fun deleteMatch(matchId: Long, matchCode: String) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      repository
        .deleteMatch(ledgerId, matchId)
        .onSuccess {
          transient.update { it.copy(snackbarMessage = "Partita $matchCode eliminata") }
        }
        .onFailure { err ->
          transient.update {
            it.copy(errorMessage = err.localizedMessage ?: "Errore nell'eliminazione")
          }
        }
    }
  }

  fun moveEvening(sourceEveningCode: String, target: MoveEveningTarget) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      transient.update { it.copy(isBusy = true) }
      repository
        .moveEvening(ledgerId, sourceEveningCode, target)
        .onSuccess { newCode ->
          transient.update {
            it.copy(
              isBusy = false,
              snackbarMessage =
                if (newCode == null) "La serata $sourceEveningCode è già in quella posizione"
                else "Serata $sourceEveningCode spostata in $newCode",
            )
          }
        }
        .onFailure { err ->
          transient.update {
            it.copy(
              isBusy = false,
              errorMessage = err.localizedMessage ?: "Errore nello spostamento della serata",
            )
          }
        }
    }
  }

  fun addGame(name: String, onCreated: (GameSummary) -> Unit = {}) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      repository
        .addGame(ledgerId, name)
        .onSuccess { game ->
          transient.update { it.copy(snackbarMessage = "Gioco '${game.name}' aggiunto") }
          onCreated(game)
        }
        .onFailure { err ->
          transient.update { it.copy(errorMessage = err.localizedMessage ?: "Errore gioco") }
        }
    }
  }

  fun renameGame(gameId: Long, newName: String) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      repository
        .renameGame(ledgerId, gameId, newName)
        .onSuccess {
          transient.update { it.copy(snackbarMessage = "Gioco rinominato") }
        }
        .onFailure { err ->
          transient.update { it.copy(errorMessage = err.localizedMessage ?: "Errore rinomina") }
        }
    }
  }

  fun addPlayer(name: String, onCreated: (PlayerSummary) -> Unit = {}) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      repository
        .addPlayer(ledgerId, name)
        .onSuccess { player ->
          transient.update { it.copy(snackbarMessage = "Giocatore '${player.name}' aggiunto") }
          onCreated(player)
        }
        .onFailure { err ->
          transient.update { it.copy(errorMessage = err.localizedMessage ?: "Errore giocatore") }
        }
    }
  }

  fun renamePlayer(playerId: Long, newName: String) {
    val ledgerId = uiState.value.activeLedger?.id ?: return
    viewModelScope.launch {
      repository
        .renamePlayer(ledgerId, playerId, newName)
        .onSuccess {
          transient.update { it.copy(snackbarMessage = "Giocatore rinominato") }
        }
        .onFailure { err ->
          transient.update { it.copy(errorMessage = err.localizedMessage ?: "Errore rinomina") }
        }
    }
  }

  fun updatePlayerColor(playerId: Long, colorHex: String?) {
    viewModelScope.launch {
      repository
        .updatePlayerColor(playerId, colorHex)
        .onSuccess {
          transient.update { it.copy(snackbarMessage = "Colore giocatore aggiornato") }
        }
        .onFailure { err ->
          transient.update { it.copy(errorMessage = err.localizedMessage ?: "Errore colore") }
        }
    }
  }

  fun checkForUpdates(silent: Boolean = false) {
    val current = transient.value.appUpdateState
    if (
      current is AppUpdateState.Checking ||
        current is AppUpdateState.Downloading ||
        current is AppUpdateState.ReadyToInstall
    ) {
      return
    }
    viewModelScope.launch {
      if (!silent) {
        transient.update { it.copy(appUpdateState = AppUpdateState.Checking) }
      }
      updateManager
        .checkForUpdate()
        .onSuccess { release ->
          preferences.setLastUpdateCheckMs(System.currentTimeMillis())
          transient.update {
            it.copy(
              appUpdateState =
                if (release == null) AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                else AppUpdateState.Available(release)
            )
          }
        }
        .onFailure { err ->
          if (!silent) {
            transient.update {
              it.copy(
                appUpdateState =
                  AppUpdateState.Error(
                    message = err.localizedMessage ?: "Impossibile verificare gli aggiornamenti."
                  )
              )
            }
          }
        }
    }
  }

  fun downloadUpdate(
    release: GitHubReleaseInfo,
    onReadyToInstall: (File) -> Unit = {},
  ) {
    updateDownloadJob?.cancel()
    updateDownloadJob =
      viewModelScope.launch {
        transient.update {
          it.copy(
            appUpdateState =
              AppUpdateState.Downloading(
                release = release,
                progress = null,
                downloadedBytes = 0L,
                totalBytes = release.sizeBytes,
              )
          )
        }
        try {
          updateManager
            .downloadApk(release) { progress, downloaded, total ->
              transient.update {
                it.copy(
                  appUpdateState =
                    AppUpdateState.Downloading(
                      release = release,
                      progress = progress,
                      downloadedBytes = downloaded,
                      totalBytes = total,
                    )
                )
              }
            }
            .onSuccess { file ->
              transient.update {
                it.copy(appUpdateState = AppUpdateState.ReadyToInstall(release, file))
              }
              onReadyToInstall(file)
            }
            .onFailure { err ->
              transient.update {
                it.copy(
                  appUpdateState =
                    AppUpdateState.Error(
                      message = err.localizedMessage ?: "Errore durante il download dell'APK.",
                      previousRelease = release,
                    )
                )
              }
            }
        } catch (_: CancellationException) {
          transient.update { it.copy(appUpdateState = AppUpdateState.Available(release)) }
        }
      }
  }

  fun cancelUpdateDownload(release: GitHubReleaseInfo) {
    updateDownloadJob?.cancel()
    updateDownloadJob = null
    transient.update { it.copy(appUpdateState = AppUpdateState.Available(release)) }
  }

  fun canInstallUpdates(): Boolean = updateManager.canRequestPackageInstalls()

  fun buildUnknownSourcesSettingsIntent(): Intent = updateManager.buildUnknownSourcesSettingsIntent()

  fun buildInstallApkIntent(apkFile: File): Intent = updateManager.buildInstallApkIntent(apkFile)

  fun showErrorMessage(message: String) {
    transient.update { it.copy(errorMessage = message) }
  }

  fun clearSnackbar() {
    transient.update { it.copy(snackbarMessage = null) }
  }

  fun clearError() {
    transient.update { it.copy(errorMessage = null) }
  }
}
