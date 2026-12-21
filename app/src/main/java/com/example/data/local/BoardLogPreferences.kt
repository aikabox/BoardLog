package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ExcelHistoryState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "boardlog_prefs")

class BoardLogPreferences(private val context: Context) {

  private object Keys {
    val ACTIVE_LEDGER_ID = longPreferencesKey("active_ledger_id")
    val LEGACY_EXCEL_MIGRATED = booleanPreferencesKey("legacy_excel_migrated")
    val LAST_EXCEL_URI = stringPreferencesKey("linked_excel_uri")
    val LAST_EXCEL_NAME = stringPreferencesKey("linked_excel_name")
    val LAST_EXPORT_MS = longPreferencesKey("last_sync_ms")
    val LAST_SYNC_HASH = stringPreferencesKey("last_sync_content_hash")
    val LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
    val MIN_MATCHES_TROPHIES = intPreferencesKey("min_matches_trophies")
    val MIN_MATCHES_LEADERBOARD = intPreferencesKey("min_matches_leaderboard")
    val WEIGHTED_SMOOTHING_K = intPreferencesKey("weighted_smoothing_k")
    val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
  }

  val activeLedgerIdFlow: Flow<Long?> =
    context.dataStore.data.map { prefs -> prefs[Keys.ACTIVE_LEDGER_ID] }

  val minMatchesForTrophiesFlow: Flow<Int> =
    context.dataStore.data.map { prefs -> (prefs[Keys.MIN_MATCHES_TROPHIES] ?: 3).coerceIn(1, 15) }

  val minMatchesForLeaderboardFlow: Flow<Int> =
    context.dataStore.data.map { prefs -> (prefs[Keys.MIN_MATCHES_LEADERBOARD] ?: 3).coerceIn(1, 15) }

  val weightedSmoothingKFlow: Flow<Int> =
    context.dataStore.data.map { prefs -> (prefs[Keys.WEIGHTED_SMOOTHING_K] ?: 2).coerceIn(0, 10) }

  suspend fun getActiveLedgerIdOnce(): Long? = activeLedgerIdFlow.first()

  suspend fun getWeightedSmoothingKOnce(): Int = weightedSmoothingKFlow.first()

  suspend fun setActiveLedgerId(ledgerId: Long?) {
    context.dataStore.edit { prefs ->
      if (ledgerId != null) {
        prefs[Keys.ACTIVE_LEDGER_ID] = ledgerId
      } else {
        prefs.remove(Keys.ACTIVE_LEDGER_ID)
      }
    }
  }

  suspend fun consumeLegacyExcelHistoryOnce(): ExcelHistoryState? {
    val prefs = context.dataStore.data.first()
    if (prefs[Keys.LEGACY_EXCEL_MIGRATED] == true) return null
    val legacy =
      ExcelHistoryState(
        lastUriString = prefs[Keys.LAST_EXCEL_URI],
        lastFileName = prefs[Keys.LAST_EXCEL_NAME],
        lastExportEpochMs = prefs[Keys.LAST_EXPORT_MS],
        lastSyncHash = prefs[Keys.LAST_SYNC_HASH],
        lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: prefs[Keys.LAST_EXPORT_MS],
      )
    context.dataStore.edit { editable ->
      editable[Keys.LEGACY_EXCEL_MIGRATED] = true
    }
    return if (
      legacy.lastUriString != null ||
        legacy.lastFileName != null ||
        legacy.lastExportEpochMs != null ||
        legacy.lastSyncHash != null
    ) {
      legacy
    } else {
      null
    }
  }

  suspend fun setMinMatchesForTrophies(minMatches: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.MIN_MATCHES_TROPHIES] = minMatches.coerceIn(1, 15) }
  }

  suspend fun setMinMatchesForLeaderboard(minMatches: Int) {
    context.dataStore.edit { prefs ->
      prefs[Keys.MIN_MATCHES_LEADERBOARD] = minMatches.coerceIn(1, 15)
    }
  }

  suspend fun setWeightedSmoothingK(k: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.WEIGHTED_SMOOTHING_K] = k.coerceIn(0, 10) }
  }

  suspend fun getLastUpdateCheckMsOnce(): Long =
    context.dataStore.data.map { prefs -> prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L }.first()

  suspend fun setLastUpdateCheckMs(epochMs: Long) {
    context.dataStore.edit { prefs -> prefs[Keys.LAST_UPDATE_CHECK_MS] = epochMs }
  }
}
