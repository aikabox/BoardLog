package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.update.AppUpdateState
import com.example.data.update.GitHubReleaseInfo
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.viewmodel.BoardLogUiState
import java.io.File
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
  onCheckForUpdates: () -> Unit,
  onDownloadUpdate: (GitHubReleaseInfo, onReadyToInstall: (File) -> Unit) -> Unit,
  onCancelUpdateDownload: (GitHubReleaseInfo) -> Unit,
  onCanInstallUpdates: () -> Boolean,
  onBuildUnknownSourcesIntent: () -> Intent,
  onBuildInstallApkIntent: (File) -> Intent,
  onShowError: (String) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var pendingInstallFile by remember { mutableStateOf<File?>(null) }
  var showInstallPermissionDialog by remember { mutableStateOf(false) }

  fun launchApkInstaller(apkFile: File) {
    runCatching {
      context.startActivity(onBuildInstallApkIntent(apkFile))
    }.onFailure { err ->
      onShowError(
        "Impossibile avviare il programma di installazione: ${err.localizedMessage ?: "errore sconosciuto"}"
      )
    }
  }

  val unknownSourcesLauncher =
    rememberLauncherForActivityResult(StartActivityForResult()) {
      val fileToInstall = pendingInstallFile
      if (fileToInstall != null && onCanInstallUpdates()) {
        pendingInstallFile = null
        launchApkInstaller(fileToInstall)
      }
    }

  fun requestInstall(apkFile: File) {
    if (onCanInstallUpdates()) {
      launchApkInstaller(apkFile)
    } else {
      pendingInstallFile = apkFile
      showInstallPermissionDialog = true
    }
  }

  val history = uiState.excelHistory
  val exportDateStr =
    history.lastExportEpochMs?.let { ts ->
      SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ITALIAN).format(Date(ts))
    }

  Scaffold(
    containerColor = ObsidianBg,
    topBar = {
      TopAppBar(
        title = { Text("Impostazioni") },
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
            uiState.activeLedger?.let { ledger ->
              Text(
                text = "Registro attivo: ${ledger.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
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

      // Manual Excel actions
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
              colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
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

      // App Updates section (GitHub Releases: aikabox/BoardLog)
      item {
        AppUpdateCard(
          updateState = uiState.appUpdateState,
          onCheckForUpdates = onCheckForUpdates,
          onDownloadAndInstall = { release ->
            onDownloadUpdate(release) { downloadedFile ->
              requestInstall(downloadedFile)
            }
          },
          onCancelDownload = onCancelUpdateDownload,
          onInstallReadyApk = { file -> requestInstall(file) },
        )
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

  if (showInstallPermissionDialog) {
    AlertDialog(
      onDismissRequest = { showInstallPermissionDialog = false },
      containerColor = SlateSurface,
      title = { Text("Consenti installazione app") },
      text = {
        Text(
          "Per installare l'aggiornamento scaricato, attiva \"Consenti da questa origine\" per BoardLog nelle impostazioni di Android."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showInstallPermissionDialog = false
            unknownSourcesLauncher.launch(onBuildUnknownSourcesIntent())
          },
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
        ) {
          Text("Apri impostazioni")
        }
      },
      dismissButton = {
        TextButton(onClick = { showInstallPermissionDialog = false }) {
          Text("Annulla")
        }
      },
    )
  }
}

@Composable
private fun AppUpdateCard(
  updateState: AppUpdateState,
  onCheckForUpdates: () -> Unit,
  onDownloadAndInstall: (GitHubReleaseInfo) -> Unit,
  onCancelDownload: (GitHubReleaseInfo) -> Unit,
  onInstallReadyApk: (File) -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth().testTag("settings_updates_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Aggiornamenti app", style = MaterialTheme.typography.titleMedium)
          Text(
            text = "Versione installata: v${BuildConfig.VERSION_NAME} · GitHub aikabox/BoardLog",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = Icons.Filled.SystemUpdate,
          contentDescription = null,
          tint = AmberGold,
        )
      }

      when (updateState) {
        AppUpdateState.Idle -> {
          OutlinedButton(
            onClick = onCheckForUpdates,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("settings_check_updates_button"),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Cerca aggiornamenti")
          }
        }

        AppUpdateState.Checking -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 4.dp),
          ) {
            CircularProgressIndicator(
              color = AmberGold,
              strokeWidth = 2.5.dp,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Verifica aggiornamenti su GitHub...",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        is AppUpdateState.UpToDate -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = EmeraldSync,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "BoardLog è già aggiornato (v${updateState.currentVersion}).",
              style = MaterialTheme.typography.bodyMedium,
              color = EmeraldSync,
            )
          }
          OutlinedButton(
            onClick = onCheckForUpdates,
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("settings_check_updates_button"),
          ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Ricontrolla")
          }
        }

        is AppUpdateState.Available -> {
          val rel = updateState.release
          Text(
            text = "Nuova versione disponibile: v${rel.versionName} (${formatBytes(rel.sizeBytes)})",
            style = MaterialTheme.typography.bodyMedium,
            color = AmberGold,
          )
          if (!rel.notes.isNullOrBlank()) {
            Text(
              text = rel.notes,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 4,
            )
          }
          Button(
            onClick = { onDownloadAndInstall(rel) },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
            modifier = Modifier.fillMaxWidth().testTag("settings_download_update_button"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Scarica e installa")
          }
        }

        is AppUpdateState.Downloading -> {
          val pctText = updateState.progress?.let { "${(it * 100).toInt()}%" } ?: "..."
          val sizeProgress =
            if (updateState.totalBytes > 0L) {
              "${formatBytes(updateState.downloadedBytes)} / ${formatBytes(updateState.totalBytes)}"
            } else {
              formatBytes(updateState.downloadedBytes)
            }
          Text(
            text = "Download v${updateState.release.versionName}: $pctText ($sizeProgress)",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            color = AmberGold,
          )
          if (updateState.progress != null) {
            LinearProgressIndicator(
              progress = { updateState.progress },
              color = AmberGold,
              trackColor = ObsidianBg,
              modifier = Modifier.fillMaxWidth(),
            )
          } else {
            LinearProgressIndicator(
              color = AmberGold,
              trackColor = ObsidianBg,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          OutlinedButton(
            onClick = { onCancelDownload(updateState.release) },
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("settings_cancel_download_button"),
          ) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Annulla download")
          }
        }

        is AppUpdateState.ReadyToInstall -> {
          Text(
            text = "Download completato: ${updateState.release.apkName}",
            style = MaterialTheme.typography.bodyMedium,
            color = EmeraldSync,
          )
          Button(
            onClick = { onInstallReadyApk(updateState.apkFile) },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSync, contentColor = ObsidianBg),
            modifier = Modifier.fillMaxWidth().testTag("settings_install_update_button"),
          ) {
            Icon(Icons.Filled.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Installa aggiornamento")
          }
        }

        is AppUpdateState.Error -> {
          Text(
            text = updateState.message,
            style = MaterialTheme.typography.bodySmall,
            color = CoralRivalry,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            OutlinedButton(
              onClick = onCheckForUpdates,
              border = BorderStroke(1.dp, OutlineSubtle),
              modifier = Modifier.weight(1f).testTag("settings_check_updates_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Riprova")
            }
            if (updateState.previousRelease != null) {
              Button(
                onClick = { onDownloadAndInstall(updateState.previousRelease) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
                modifier = Modifier.weight(1f).testTag("settings_download_update_button"),
              ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Riscarica")
              }
            }
          }
        }
      }
    }
  }
}

private fun formatBytes(bytes: Long): String {
  if (bytes <= 0L) return "0 MB"
  val mb = bytes.toDouble() / (1024.0 * 1024.0)
  return String.format(Locale.ITALIAN, "%.1f MB", mb)
}
