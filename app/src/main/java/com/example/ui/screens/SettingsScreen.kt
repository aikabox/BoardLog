package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.viewmodel.BoardLogUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: BoardLogUiState,
  onBack: () -> Unit,
  onExportExcel: () -> Unit,
  onImportExcel: () -> Unit,
  onChangeMinMatches: (Int) -> Unit,
) {
  BackHandler(onBack = onBack)

  val history = uiState.excelHistory
  val exportDateStr =
    history.lastExportEpochMs?.let { ts ->
      SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ITALIAN).format(Date(ts))
    }

  Scaffold(
    containerColor = ObsidianBg,
    topBar = {
      TopAppBar(
        title = { Text("Impostazioni e File Excel") },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = ObsidianBg,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("settings_screen"),
    ) {
      // Info card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Archiviazione locale", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "L'app salva e aggiorna le partite nel database interno del dispositivo.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!history.lastFileName.isNullOrBlank()) {
              Text(
                text = "Ultimo file usato: ${history.lastFileName}",
                style = MaterialTheme.typography.bodyMedium,
                color = AmberGold,
              )
            }
            if (exportDateStr != null) {
              Text(
                text = "Ultima esportazione: $exportDateStr",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldSync,
              )
            } else {
              Text(
                text = "Nessuna esportazione manuale effettuata finora.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Only the 2 manual Excel actions: A) Esporta verso .xlsx, B) Importa da .xlsx
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Gestione file .xlsx", style = MaterialTheme.typography.titleMedium)

            Button(
              onClick = onExportExcel,
              colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
              modifier = Modifier.fillMaxWidth().testTag("settings_export_button"),
            ) {
              Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Esporta verso .xlsx")
            }

            OutlinedButton(
              onClick = onImportExcel,
              border = BorderStroke(1.dp, OutlineSubtle),
              modifier = Modifier.fillMaxWidth().testTag("settings_import_button"),
            ) {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Importa da .xlsx")
            }
          }
        }
      }

      // Trophy settings
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Soglia minima trofei", style = MaterialTheme.typography.titleMedium)
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "Partite minime per assegnare Cecchino, Sfigato e Sopra la Media",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { onChangeMinMatches((uiState.minMatchesForTrophies - 1).coerceAtLeast(1)) },
                enabled = uiState.minMatchesForTrophies > 1,
              ) {
                Icon(Icons.Filled.Remove, contentDescription = "Diminuisci")
              }
              Text(
                text = uiState.minMatchesForTrophies.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = AmberGold,
                modifier = Modifier.padding(horizontal = 6.dp),
              )
              IconButton(
                onClick = { onChangeMinMatches((uiState.minMatchesForTrophies + 1).coerceAtMost(15)) },
                enabled = uiState.minMatchesForTrophies < 15,
              ) {
                Icon(Icons.Filled.Add, contentDescription = "Aumenta")
              }
            }
          }
        }
      }

      item {
        Text(
          text = "BoardLog v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
    }
  }
}
