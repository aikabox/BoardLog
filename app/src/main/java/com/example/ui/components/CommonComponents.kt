package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExcelHistoryState
import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.MatchDetail
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchCard(
  match: MatchDetail,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = if (highlighted) BorderStroke(1.5.dp, AmberGold) else BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("match_card_${match.matchCode}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = match.gameName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          CodeBadge(text = match.eveningCode)
          CodeBadge(text = match.matchCode, highlight = true)
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        match.participants.forEach { participant ->
          val bg =
            if (participant.won) AmberContainer else SlateSurfaceElevated
          val fg =
            if (participant.won) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
          val border =
            if (participant.won) AmberGold.copy(alpha = 0.5f) else OutlineSubtle

          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.clip(RoundedCornerShape(50))
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp),
          ) {
            if (participant.won) {
              Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Vincitore",
                tint = AmberGold,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
              text = participant.playerName,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (participant.won) FontWeight.Bold else FontWeight.Medium,
              color = fg,
            )
          }
        }
      }

      if (!match.notes.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(SlateSurfaceElevated)
              .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Notes,
            contentDescription = "Nota partita",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = match.notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun CodeBadge(text: String, highlight: Boolean = false) {
  val bg = if (highlight) AmberContainer else SlateSurfaceElevated
  val fg = if (highlight) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .background(bg)
        .padding(horizontal = 7.dp, vertical = 3.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
      color = fg,
    )
  }
}

@Composable
fun StatMiniCard(
  label: String,
  value: String,
  accent: androidx.compose.ui.graphics.Color = AmberGold,
  modifier: Modifier = Modifier,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
        color = accent,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun ExcelImportPreviewDialog(
  preview: ExcelImportPreview,
  createsNewLedger: Boolean,
  hasExistingData: Boolean,
  existingMatchesCount: Int,
  onBackupFirst: () -> Unit,
  onConfirmOverwrite: (newLedgerName: String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val suggestedName =
    remember(preview.fileName) {
      preview.fileName.substringBeforeLast('.', preview.fileName).trim().ifEmpty { "Nuovo registro" }
    }
  var newLedgerName by remember(preview.fileName, createsNewLedger) { mutableStateOf(suggestedName) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = {
      Text(
        text = if (createsNewLedger) "Nuovo registro da .xlsx" else "Anteprima importazione",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = preview.fileName,
          style = MaterialTheme.typography.labelLarge,
          color = AmberGold,
        )
        if (createsNewLedger) {
          OutlinedTextField(
            value = newLedgerName,
            onValueChange = { newLedgerName = it },
            label = { Text("Nome del registro") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("import_ledger_name_input"),
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          PreviewMetricPill("Partite", preview.matches.size.toString(), Modifier.weight(1f))
          PreviewMetricPill("Serate", preview.uniqueEvenings.toString(), Modifier.weight(1f))
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          PreviewMetricPill("Giochi", preview.uniqueGames.toString(), Modifier.weight(1f))
          PreviewMetricPill("Giocatori", preview.uniquePlayers.toString(), Modifier.weight(1f))
        }
        Text(
          text = "Note trovate: ${preview.notesCount} • Righe lette: ${preview.totalRows}" +
            if (preview.skippedRows > 0) " (${preview.skippedRows} ignorate)" else "",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (preview.warnings.isNotEmpty()) {
          Surface(
            color = CoralContainer,
            shape = RoundedCornerShape(10.dp),
          ) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text(
                text = "Avvisi (${preview.warnings.size}):",
                style = MaterialTheme.typography.labelMedium,
                color = CoralRivalry,
              )
              preview.warnings.take(3).forEach { w ->
                Text(
                  text = "• $w",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
        }
        if (!createsNewLedger && hasExistingData) {
          Surface(
            color = AmberContainer,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
          ) {
            Row(
              verticalAlignment = Alignment.Top,
              modifier = Modifier.padding(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = "Attenzione",
                tint = AmberGold,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  "Tutti i dati di questo registro ($existingMatchesCount partite) verranno sovrascritti. Vuoi effettuare prima un backup?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      if (!createsNewLedger && hasExistingData) {
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Button(
            onClick = onBackupFirst,
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
            modifier = Modifier.fillMaxWidth().testTag("backup_before_import_button"),
          ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Fai prima un backup (.xlsx)")
          }
          OutlinedButton(
            onClick = { onConfirmOverwrite(null) },
            border = BorderStroke(1.dp, CoralRivalry.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().testTag("confirm_import_button"),
          ) {
            Text("Sovrascrivi senza backup", color = CoralRivalry)
          }
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.End),
          ) {
            Text("Annulla")
          }
        }
      } else {
        Button(
          onClick = { onConfirmOverwrite(if (createsNewLedger) newLedgerName.trim() else null) },
          enabled = !createsNewLedger || newLedgerName.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
          modifier = Modifier.testTag("confirm_import_button"),
        ) {
          Text(if (createsNewLedger) "Crea e importa" else "Importa registro")
        }
      }
    },
    dismissButton =
      if (createsNewLedger || !hasExistingData) {
        {
          TextButton(onClick = onDismiss) {
            Text("Annulla")
          }
        }
      } else null,
  )
}

@Composable
fun ExportOptionsDialog(
  excelHistory: ExcelHistoryState,
  isBackupForImport: Boolean,
  onOverwriteLastFile: () -> Unit,
  onPickExistingFileToOverwrite: () -> Unit,
  onCreateNewFile: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = {
      Text(
        text = if (isBackupForImport) "Backup prima dell'import" else "Esporta verso .xlsx",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (isBackupForImport)
              "Scegli dove salvare il backup dei dati attuali. Completato il backup, l'importazione proseguirà automaticamente."
            else "Vuoi sovrascrivere un file .xlsx esistente o crearne uno nuovo?",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!excelHistory.lastUriString.isNullOrBlank() && !excelHistory.lastFileName.isNullOrBlank()) {
          Button(
            onClick = onOverwriteLastFile,
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
            modifier = Modifier.fillMaxWidth().testTag("export_overwrite_last_button"),
          ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Sovrascrivi '${excelHistory.lastFileName}'",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        OutlinedButton(
          onClick = onPickExistingFileToOverwrite,
          border = BorderStroke(1.dp, OutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("export_pick_overwrite_button"),
        ) {
          Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Scegli file esistente da sovrascrivere")
        }

        OutlinedButton(
          onClick = onCreateNewFile,
          border = BorderStroke(1.dp, OutlineSubtle),
          modifier = Modifier.fillMaxWidth().testTag("export_create_new_button"),
        ) {
          Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Crea nuovo file .xlsx")
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Annulla")
      }
    },
  )
}

@Composable
private fun PreviewMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    color = SlateSurfaceElevated,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun NameInputDialog(
  title: String,
  label: String,
  initialValue: String = "",
  confirmLabel: String = "Salva",
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var text by remember(initialValue) { mutableStateOf(initialValue) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("name_input_field"),
      )
    },
    confirmButton = {
      Button(
        onClick = { if (text.trim().isNotEmpty()) onConfirm(text.trim()) },
        enabled = text.trim().isNotEmpty(),
        modifier = Modifier.testTag("confirm_name_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) {
        Text("Annulla")
      }
    },
  )
}

@Composable
fun InitialDot(name: String, color: androidx.compose.ui.graphics.Color = AmberGold) {
  val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(36.dp)
        .clip(CircleShape)
        .background(color.copy(alpha = 0.16f))
        .border(1.dp, color.copy(alpha = 0.45f), CircleShape),
  ) {
    Text(
      text = initial,
      style = MaterialTheme.typography.titleSmall,
      color = color,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
fun LedgerSubtitleBar(
  ledgerName: String,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 4.dp)
        .testTag("ledger_subtitle_bar"),
  ) {
    Icon(
      imageVector = Icons.Filled.MenuBook,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(14.dp),
    )
    Spacer(modifier = Modifier.width(6.dp))
    Text(
      text = "Registro:",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = ledgerName,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
