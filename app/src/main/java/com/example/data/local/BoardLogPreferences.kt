package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ExcelHistoryState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "boardlog_prefs")

class BoardLogPreferences(private val context: Context) {

  private object Keys {
    val LAST_EXCEL_URI = stringPreferencesKey("linked_excel_uri")
    val LAST_EXCEL_NAME = stringPreferencesKey("linked_excel_name")
    val LAST_EXPORT_MS = longPreferencesKey("last_sync_ms")
    val MIN_MATCHES_TROPHIES = intPreferencesKey("min_matches_trophies")
  }

  val excelHistoryStateFlow: Flow<ExcelHistoryState> =
    context.dataStore.data.map { prefs ->
      ExcelHistoryState(
        lastUriString = prefs[Keys.LAST_EXCEL_URI],
        lastFileName = prefs[Keys.LAST_EXCEL_NAME],
        lastExportEpochMs = prefs[Keys.LAST_EXPORT_MS],
      )
    }

  val minMatchesForTrophiesFlow: Flow<Int> =
    context.dataStore.data.map { prefs -> (prefs[Keys.MIN_MATCHES_TROPHIES] ?: 3).coerceIn(1, 15) }

  suspend fun recordImportedFile(uri: String?, displayName: String) {
    context.dataStore.edit { prefs ->
      if (uri != null) {
        prefs[Keys.LAST_EXCEL_URI] = uri
      } else {
        prefs.remove(Keys.LAST_EXCEL_URI)
      }
      prefs[Keys.LAST_EXCEL_NAME] = displayName
    }
  }

  suspend fun recordExportedFile(uri: String, displayName: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.LAST_EXCEL_URI] = uri
      prefs[Keys.LAST_EXCEL_NAME] = displayName
      prefs[Keys.LAST_EXPORT_MS] = System.currentTimeMillis()
    }
  }

  suspend fun setMinMatchesForTrophies(minMatches: Int) {
    context.dataStore.edit { prefs -> prefs[Keys.MIN_MATCHES_TROPHIES] = minMatches.coerceIn(1, 15) }
  }
}
