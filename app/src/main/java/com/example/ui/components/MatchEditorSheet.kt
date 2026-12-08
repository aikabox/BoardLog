package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CodeFormatter
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.GameSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerSummary
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MatchEditorSheet(
  editingMatch: MatchDetail?,
  existingMatches: List<MatchDetail>,
  games: List<GameSummary>,
  gameFrequency: List<GameFrequencyStats>,
  players: List<PlayerSummary>,
  nextMatchCode: String,
  onAddGame: (String, (GameSummary) -> Unit) -> Unit,
  onAddPlayer: (String, (PlayerSummary) -> Unit) -> Unit,
  onSave: (
    existingMatchId: Long?,
    eveningCode: String,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ) -> Unit,
  onDelete: (Long, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val existingEvenings =
    remember(existingMatches) {
      existingMatches
        .map { it.eveningCode }
        .distinct()
        .sortedByDescending { CodeFormatter.extractNumericOrder(it, 0) }
    }
  val suggestedNewEvening =
    remember(existingEvenings) {
      CodeFormatter.nextCode(existingEvenings, defaultPrefix = "S", defaultWidth = 3)
    }

  var selectedEvening by
    remember(editingMatch, existingEvenings) {
      mutableStateOf(
        editingMatch?.eveningCode ?: existingEvenings.firstOrNull() ?: suggestedNewEvening
      )
    }
  val eveningOptions =
    remember(existingEvenings, suggestedNewEvening, selectedEvening) {
      (listOf(suggestedNewEvening) + existingEvenings + listOf(selectedEvening)).distinct()
    }

  var selectedGameId by remember(editingMatch) { mutableStateOf(editingMatch?.gameId) }
  var gameSearch by remember { mutableStateOf("") }

  val orderedGames =
    remember(games, gameFrequency) {
      val freqMap = gameFrequency.associate { it.gameId to it.matchCount }
      games.sortedWith(
        compareByDescending<GameSummary> { freqMap[it.id] ?: 0 }
          .thenBy { it.name.lowercase() }
      )
    }
  val filteredGames =
    remember(orderedGames, gameSearch) {
      val q = gameSearch.trim().lowercase()
      if (q.isEmpty()) orderedGames else orderedGames.filter { it.name.lowercase().contains(q) }
    }

  val selectedPlayerIds =
    remember(editingMatch) {
      mutableStateListOf<Long>().apply {
        editingMatch?.participants?.forEach { add(it.playerId) }
      }
    }
  val winnerIds =
    remember(editingMatch) {
      mutableStateListOf<Long>().apply {
        editingMatch?.participants?.filter { it.won }?.forEach { add(it.playerId) }
      }
    }

  var notes by remember(editingMatch) { mutableStateOf(editingMatch?.notes.orEmpty()) }
  var showAddGameDialog by remember { mutableStateOf(false) }
  var showAddPlayerDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val lastMatch = existingMatches.firstOrNull()
  val canSave = selectedEvening.isNotBlank() && selectedGameId != null && selectedPlayerIds.isNotEmpty()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SlateSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .imePadding()
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Text(
            text = if (editingMatch == null) "Nuova Partita" else "Modifica Partita",
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "ID Partita: ${editingMatch?.matchCode ?: nextMatchCode}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            color = AmberGold,
          )
        }
        if (editingMatch != null) {
          TextButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.testTag("delete_match_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "Elimina partita",
              tint = CoralRivalry,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Elimina", color = CoralRivalry)
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Section 1: Serata
      Text(
        text = "Serata",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(8.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        eveningOptions.take(8).forEach { code ->
          val isNewSuggestion = code == suggestedNewEvening && !existingEvenings.contains(code)
          val selected = selectedEvening == code
          FilterChip(
            selected = selected,
            onClick = { selectedEvening = code },
            label = {
              Text(
                text = if (isNewSuggestion) "+ Nuova ($code)" else code,
                fontFamily = MonoFontFamily,
              )
            },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AmberContainer,
                selectedLabelColor = AmberGold,
              ),
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Section 2: Gioco
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Gioco",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
          onClick = { showAddGameDialog = true },
          modifier = Modifier.testTag("inline_add_game_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Nuovo gioco")
        }
      }

      if (games.size > 6) {
        OutlinedTextField(
          value = gameSearch,
          onValueChange = { gameSearch = it },
          placeholder = { Text("Cerca gioco...") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
      }

      if (filteredGames.isEmpty()) {
        Text(
          text = "Nessun gioco nel catalogo. Aggiungine uno con '+ Nuovo gioco'.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          filteredGames.forEach { game ->
            val selected = selectedGameId == game.id
            FilterChip(
              selected = selected,
              onClick = { selectedGameId = game.id },
              label = { Text(game.name) },
              leadingIcon =
                if (selected) {
                  { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = AmberContainer,
                  selectedLabelColor = AmberGold,
                  selectedLeadingIconColor = AmberGold,
                ),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Section 3: Giocatori (variabili per ogni partita nella serata)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Giocatori (${selectedPlayerIds.size})",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (lastMatch != null && editingMatch == null) {
            TextButton(
              onClick = {
                selectedPlayerIds.clear()
                winnerIds.clear()
                lastMatch.participants.forEach { selectedPlayerIds.add(it.playerId) }
              },
              modifier = Modifier.testTag("copy_last_players_button"),
            ) {
              Icon(
                Icons.Filled.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Ultima")
            }
          }
          TextButton(
            onClick = { showAddPlayerDialog = true },
            modifier = Modifier.testTag("inline_add_player_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Nuovo")
          }
        }
      }

      if (players.isEmpty()) {
        Text(
          text = "Nessun giocatore nel catalogo. Aggiungine uno con '+ Nuovo'.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          players.forEach { player ->
            val isSelected = selectedPlayerIds.contains(player.id)
            FilterChip(
              selected = isSelected,
              onClick = {
                if (isSelected) {
                  selectedPlayerIds.remove(player.id)
                  winnerIds.remove(player.id)
                } else {
                  selectedPlayerIds.add(player.id)
                }
              },
              label = { Text(player.name) },
              leadingIcon =
                if (isSelected) {
                  { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = SlateSurfaceElevated,
                  selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
          }
        }
      }

      // Section 4: Vincitori
      if (selectedPlayerIds.isNotEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        Text(
          text = "Chi ha vinto? (tocca per segnare 1 o pareggi)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          selectedPlayerIds.forEach { playerId ->
            val player = players.firstOrNull { it.id == playerId } ?: return@forEach
            val isWinner = winnerIds.contains(playerId)
            val bg = if (isWinner) AmberContainer else SlateSurfaceElevated
            val border = if (isWinner) AmberGold else OutlineSubtle

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(bg)
                  .border(1.dp, border, RoundedCornerShape(12.dp))
                  .clickable {
                    if (isWinner) winnerIds.remove(playerId) else winnerIds.add(playerId)
                  }
                  .padding(horizontal = 14.dp, vertical = 12.dp)
                  .testTag("toggle_winner_${player.name}"),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Filled.EmojiEvents,
                  contentDescription = if (isWinner) "Vincitore" else "Non vincitore",
                  tint = if (isWinner) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = player.name,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
                  color = if (isWinner) AmberGold else MaterialTheme.colorScheme.onSurface,
                )
              }
              Surface(
                color = if (isWinner) AmberGold else SlateSurface,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = if (isWinner) "Vittoria = 1" else "0",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                  color = if (isWinner) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Section 5: Note facoltative
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text("Note (facoltative)") },
        placeholder = { Text("Es. espansione, punteggio, prima partita...") },
        maxLines = 3,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("match_notes_input"),
      )

      Spacer(modifier = Modifier.height(20.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).height(50.dp),
        ) {
          Text("Annulla")
        }
        Button(
          onClick = {
            val gameId = selectedGameId ?: return@Button
            val participantPairs = selectedPlayerIds.map { id -> id to winnerIds.contains(id) }
            onSave(editingMatch?.id, selectedEvening, gameId, notes, participantPairs)
          },
          enabled = canSave,
          colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
          modifier = Modifier.weight(1.4f).height(50.dp).testTag("save_match_button"),
        ) {
          Text(if (editingMatch == null) "Salva Partita" else "Aggiorna")
        }
      }

      Spacer(modifier = Modifier.height(24.dp))
    }
  }

  if (showAddGameDialog) {
    NameInputDialog(
      title = "Nuovo Gioco",
      label = "Nome del gioco",
      confirmLabel = "Aggiungi",
      onConfirm = { name ->
        showAddGameDialog = false
        onAddGame(name) { created -> selectedGameId = created.id }
      },
      onDismiss = { showAddGameDialog = false },
    )
  }

  if (showAddPlayerDialog) {
    NameInputDialog(
      title = "Nuovo Giocatore",
      label = "Nome del giocatore",
      confirmLabel = "Aggiungi",
      onConfirm = { name ->
        showAddPlayerDialog = false
        onAddPlayer(name) { created ->
          if (!selectedPlayerIds.contains(created.id)) {
            selectedPlayerIds.add(created.id)
          }
        }
      },
      onDismiss = { showAddPlayerDialog = false },
    )
  }

  if (showDeleteConfirm && editingMatch != null) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = SlateSurface,
      title = { Text("Eliminare la partita ${editingMatch.matchCode}?") },
      text = {
        Text("La partita verrà rimossa dal registro locale dell'app.")
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDelete(editingMatch.id, editingMatch.matchCode)
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = CoralRivalry),
        ) {
          Text("Elimina")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text("Annulla") }
      },
    )
  }
}
