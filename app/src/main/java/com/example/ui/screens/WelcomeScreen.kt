package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PublishedWithChanges
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ExcelSyncStatus
import com.example.domain.model.LedgerSummary
import com.example.ui.components.NameInputDialog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeScreen(
  ledgers: List<LedgerSummary>,
  activeLedgerId: Long?,
  canNavigateBack: Boolean,
  onBack: () -> Unit,
  onSelectLedger: (Long) -> Unit,
  onCreateEmptyLedger: (String) -> Unit,
  onImportExcelAsNewLedger: () -> Unit,
  onRenameLedger: (Long, String) -> Unit,
  onDeleteLedger: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showCreateDialog by remember { mutableStateOf(false) }
  var renamingLedger by remember { mutableStateOf<LedgerSummary?>(null) }
  var deletingLedger by remember { mutableStateOf<LedgerSummary?>(null) }

  if (canNavigateBack) {
    BackHandler(onBack = onBack)
  }

  if (ledgers.isEmpty()) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        modifier
          .fillMaxSize()
          .background(ObsidianBg)
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 560.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(210.dp)
              .clip(RoundedCornerShape(24.dp))
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_welcome_tabletop),
            contentDescription = "Illustrazione serata giochi da tavolo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.85f))
                  )
                )
          )
          Text(
            text = stringResource(id = R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = AmberGold,
            modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
          text = stringResource(id = R.string.welcome_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = stringResource(id = R.string.welcome_subtitle),
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Colonne supportate nel file .xlsx",
              style = MaterialTheme.typography.labelLarge,
              color = AmberGold,
            )
            Text(
              text = "ID Partita  •  ID Serata  •  Gioco  •  Giocatore  •  Vittoria  •  Note",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = onImportExcelAsNewLedger,
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
          contentPadding = PaddingValues(vertical = 16.dp),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("welcome_import_button"),
        ) {
          Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = stringResource(id = R.string.welcome_import_cta),
            style = MaterialTheme.typography.labelLarge,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
          onClick = { showCreateDialog = true },
          contentPadding = PaddingValues(vertical = 16.dp),
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, OutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("welcome_new_button"),
        ) {
          Icon(
            Icons.Filled.AddCircleOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Crea nuovo registro",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  } else {
    Scaffold(
      containerColor = ObsidianBg,
      topBar = {
        TopAppBar(
          title = { Text("I tuoi registri") },
          navigationIcon =
            if (canNavigateBack) {
              {
                IconButton(
                  onClick = onBack,
                  modifier = Modifier.testTag("ledger_hub_back_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Torna al registro",
                  )
                }
              }
            } else {
              {}
            },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = ObsidianBg,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
      },
      modifier = modifier,
    ) { innerPadding ->
      Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        LazyColumn(
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("ledger_hub_list"),
        ) {
          item {
            Text(
              text = "Seleziona un registro per aprirlo oppure creane uno nuovo.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          items(ledgers, key = { it.id }) { ledger ->
            val isActive = ledger.id == activeLedgerId
            LedgerCard(
              ledger = ledger,
              isActive = isActive,
              onSelect = { onSelectLedger(ledger.id) },
              onRename = { renamingLedger = ledger },
              onDelete = { deletingLedger = ledger },
            )
          }

          item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
              onClick = { showCreateDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
              contentPadding = PaddingValues(vertical = 15.dp),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("ledger_hub_create_button"),
            ) {
              Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Crea nuovo registro vuoto", style = MaterialTheme.typography.labelLarge)
            }
          }

          item {
            OutlinedButton(
              onClick = onImportExcelAsNewLedger,
              contentPadding = PaddingValues(vertical = 15.dp),
              shape = MaterialTheme.shapes.medium,
              border = BorderStroke(1.dp, OutlineSubtle),
              modifier = Modifier.fillMaxWidth().testTag("ledger_hub_import_button"),
            ) {
              Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text("Importa nuovo registro da .xlsx", style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    NameInputDialog(
      title = "Nuovo Registro",
      label = "Nome del registro",
      confirmLabel = "Crea",
      onConfirm = { name ->
        showCreateDialog = false
        onCreateEmptyLedger(name)
      },
      onDismiss = { showCreateDialog = false },
    )
  }

  renamingLedger?.let { target ->
    NameInputDialog(
      title = "Rinomina Registro",
      label = "Nome del registro",
      initialValue = target.name,
      confirmLabel = "Salva",
      onConfirm = { newName ->
        renamingLedger = null
        onRenameLedger(target.id, newName)
      },
      onDismiss = { renamingLedger = null },
    )
  }

  deletingLedger?.let { target ->
    AlertDialog(
      onDismissRequest = { deletingLedger = null },
      containerColor = SlateSurface,
      title = { Text("Eliminare '${target.name}'?") },
      text = {
        Text(
          "Verranno rimosse tutte le partite (${target.matchCount}), i giochi e i giocatori salvati in questo registro. Eventuali file .xlsx esterni non saranno toccati."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val id = target.id
            deletingLedger = null
            onDeleteLedger(id)
          },
          colors = ButtonDefaults.buttonColors(containerColor = CoralRivalry),
        ) {
          Text("Elimina")
        }
      },
      dismissButton = {
        TextButton(onClick = { deletingLedger = null }) { Text("Annulla") }
      },
    )
  }
}

@Composable
private fun LedgerCard(
  ledger: LedgerSummary,
  isActive: Boolean,
  onSelect: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  val borderColor = if (isActive) AmberGold else OutlineSubtle
  val syncBadgeColor =
    when (ledger.syncStatus) {
      ExcelSyncStatus.SYNCED -> EmeraldSync
      ExcelSyncStatus.OUT_OF_SYNC -> AmberGold
      ExcelSyncStatus.NO_FILE_LINKED ->
        if (ledger.matchCount > 0) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
    }
  val syncBadgeContainer =
    when (ledger.syncStatus) {
      ExcelSyncStatus.SYNCED -> EmeraldContainer
      ExcelSyncStatus.OUT_OF_SYNC -> AmberContainer
      ExcelSyncStatus.NO_FILE_LINKED ->
        if (ledger.matchCount > 0) AmberContainer else SlateSurfaceElevated
    }
  val syncBadgeIcon =
    when (ledger.syncStatus) {
      ExcelSyncStatus.SYNCED -> Icons.Filled.PublishedWithChanges
      ExcelSyncStatus.OUT_OF_SYNC,
      ExcelSyncStatus.NO_FILE_LINKED -> Icons.Filled.SyncProblem
    }
  val syncBadgeText =
    when (ledger.syncStatus) {
      ExcelSyncStatus.SYNCED -> "Allineato"
      ExcelSyncStatus.OUT_OF_SYNC -> "Da esportare"
      ExcelSyncStatus.NO_FILE_LINKED ->
        if (ledger.matchCount > 0) "Nessun .xlsx" else "Vuoto"
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
    shape = MaterialTheme.shapes.medium,
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onSelect)
        .testTag("ledger_card_${ledger.id}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = ledger.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isActive) AmberGold else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isActive) {
            Surface(
              color = AmberContainer,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = "Attivo",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = AmberGold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }

        Text(
          text =
            "${ledger.matchCount} partite • ${ledger.eveningCount} serate • ${ledger.playerCount} giocatori",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = syncBadgeContainer,
            shape = RoundedCornerShape(6.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            ) {
              Icon(
                imageVector = syncBadgeIcon,
                contentDescription = null,
                tint = syncBadgeColor,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = syncBadgeText,
                style = MaterialTheme.typography.labelSmall,
                color = syncBadgeColor,
              )
            }
          }
          if (!ledger.excelHistory.lastFileName.isNullOrBlank()) {
            Text(
              text = ledger.excelHistory.lastFileName,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
          }
        }
      }

      IconButton(
        onClick = onRename,
        modifier = Modifier.testTag("rename_ledger_${ledger.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = "Rinomina registro",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_ledger_${ledger.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = "Elimina registro",
          tint = CoralRivalry,
        )
      }
    }
  }
}
