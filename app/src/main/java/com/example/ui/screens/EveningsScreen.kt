package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MoveEveningTarget
import com.example.domain.model.EveningSummary
import com.example.domain.model.GameSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerSummary
import com.example.domain.stats.StatsEngine
import com.example.ui.components.CodeBadge
import com.example.ui.components.InitialDot
import com.example.ui.components.LedgerSubtitleBar
import com.example.ui.components.MatchCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.OnAmber
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PlayerColorPalette
import com.example.ui.theme.SlateSurface

@Composable
fun EveningsScreen(
  activeLedgerName: String?,
  evenings: List<EveningSummary>,
  games: List<GameSummary>,
  players: List<PlayerSummary>,
  selectedGameId: Long?,
  selectedPlayerIds: Set<Long>,
  onSelectGame: (Long?) -> Unit,
  onSetPlayers: (Set<Long>) -> Unit,
  onClearFilters: () -> Unit,
  onEditMatch: (MatchDetail) -> Unit,
  onAddMatchToEvening: (String) -> Unit,
  onInsertEveningBefore: (String) -> Unit,
  onInsertEveningAfter: (String) -> Unit,
  onMoveEvening: (String, MoveEveningTarget) -> Unit,
  modifier: Modifier = Modifier,
) {
  val expandedState = remember { mutableStateMapOf<String, Boolean>() }
  var showGamePicker by remember { mutableStateOf(false) }
  var showPlayersPicker by remember { mutableStateOf(false) }
  var actionTargetEvening by remember { mutableStateOf<String?>(null) }
  var movingEveningCode by remember { mutableStateOf<String?>(null) }

  val hasActiveFilters = selectedGameId != null || selectedPlayerIds.isNotEmpty()
  val filteredEvenings =
    remember(evenings, selectedGameId, selectedPlayerIds) {
      StatsEngine.filterEvenings(evenings, selectedGameId, selectedPlayerIds)
    }

  LaunchedEffect(selectedGameId, selectedPlayerIds) {
    expandedState.clear()
  }

  val selectedGame = remember(games, selectedGameId) { games.firstOrNull { it.id == selectedGameId } }
  val selectedPlayers =
    remember(players, selectedPlayerIds) { players.filter { it.id in selectedPlayerIds } }

  val playersChipLabel =
    when (selectedPlayers.size) {
      0 -> "Giocatori"
      1 -> selectedPlayers.first().name
      else -> "${selectedPlayers.size} giocatori"
    }

  Column(modifier = modifier.fillMaxSize().testTag("evenings_screen")) {
    if (!activeLedgerName.isNullOrBlank()) {
      LedgerSubtitleBar(
        ledgerName = activeLedgerName,
        modifier = Modifier.padding(top = 6.dp),
      )
    }
    // Compact filter bar
    if (evenings.isNotEmpty()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        FilterChip(
          selected = selectedGame != null,
          onClick = { showGamePicker = true },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Casino,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          trailingIcon =
            if (selectedGame != null) {
              {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Rimuovi filtro gioco",
                  modifier =
                    Modifier.size(16.dp).clickable { onSelectGame(null) },
                )
              }
            } else null,
          label = {
            Text(
              text = selectedGame?.name ?: "Gioco",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = AmberContainer,
              selectedLabelColor = AmberGold,
              selectedLeadingIconColor = AmberGold,
              selectedTrailingIconColor = AmberGold,
            ),
          modifier = Modifier.weight(1f, fill = false).testTag("evenings_filter_game_chip"),
        )

        FilterChip(
          selected = selectedPlayers.isNotEmpty(),
          onClick = { showPlayersPicker = true },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Group,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          trailingIcon =
            if (selectedPlayers.isNotEmpty()) {
              {
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Rimuovi filtro giocatori",
                  modifier =
                    Modifier.size(16.dp).clickable { onSetPlayers(emptySet()) },
                )
              }
            } else null,
          label = {
            Text(
              text = playersChipLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = EmeraldContainer,
              selectedLabelColor = EmeraldSync,
              selectedLeadingIconColor = EmeraldSync,
              selectedTrailingIconColor = EmeraldSync,
            ),
          modifier = Modifier.weight(1f, fill = false).testTag("evenings_filter_players_chip"),
        )

        if (hasActiveFilters) {
          Spacer(modifier = Modifier.weight(1f))
          TextButton(
            onClick = onClearFilters,
            modifier = Modifier.testTag("evenings_clear_filters_button"),
          ) {
            Text("Azzera")
          }
        }
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (evenings.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "Nessuna serata registrata. Aggiungi una partita per creare la prima serata!",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      } else if (filteredEvenings.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(20.dp),
            ) {
              Text(
                text = "Nessuna serata trovata con i filtri selezionati.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(onClick = onClearFilters) {
                Text("Mostra tutte le serate")
              }
            }
          }
        }
      } else {
        if (hasActiveFilters) {
          item {
            Text(
              text = "${filteredEvenings.size} serate trovate su ${evenings.size}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        items(filteredEvenings, key = { it.code }) { evening ->
          val defaultExpanded =
            if (hasActiveFilters) true else (filteredEvenings.firstOrNull()?.code == evening.code)
          val isExpanded = expandedState[evening.code] ?: defaultExpanded

          Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { expandedState[evening.code] = !isExpanded }
                    .padding(16.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    CodeBadge(text = evening.code, highlight = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                      text = "${evening.matches.size} partite • ${evening.uniqueGamesCount} giochi",
                      style = MaterialTheme.typography.titleMedium,
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = "${evening.uniquePlayersCount} giocatori",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (evening.mvpName != null) {
                      Text(
                        text = " • ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "MVP",
                        tint = EmeraldSync,
                        modifier = Modifier.size(14.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = "MVP: ${evening.mvpName} (${evening.mvpWins}V)",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSync,
                      )
                    }
                  }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                  if (isExpanded) {
                    IconButton(
                      onClick = { actionTargetEvening = evening.code },
                      modifier = Modifier.testTag("evening_edit_button_${evening.code}"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Modifica serata ${evening.code}",
                        tint = AmberGold,
                      )
                    }
                  }
                  Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Comprimi" else "Espandi",
                    tint = AmberGold,
                  )
                }
              }

              AnimatedVisibility(visible = isExpanded) {
                Column(
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                  evening.matches.forEach { match ->
                    val matchesFilter =
                      hasActiveFilters &&
                        StatsEngine.matchMatchesFilter(match, selectedGameId, selectedPlayerIds)
                    MatchCard(
                      match = match,
                      highlighted = matchesFilter,
                      onClick = { onEditMatch(match) },
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showGamePicker) {
    GameFilterDialog(
      games = games,
      selectedGameId = selectedGameId,
      onSelect = { gameId ->
        showGamePicker = false
        onSelectGame(gameId)
      },
      onDismiss = { showGamePicker = false },
    )
  }

  if (showPlayersPicker) {
    PlayersFilterDialog(
      players = players,
      initialSelectedIds = selectedPlayerIds,
      onApply = { ids ->
        showPlayersPicker = false
        onSetPlayers(ids)
      },
      onDismiss = { showPlayersPicker = false },
    )
  }

  actionTargetEvening?.let { eveningCode ->
    AlertDialog(
      onDismissRequest = { actionTargetEvening = null },
      containerColor = SlateSurface,
      title = { Text("Modifica $eveningCode") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = "Scegli l'operazione. Gli ID Partita e Serata verranno riordinati automaticamente.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = {
              actionTargetEvening = null
              onAddMatchToEvening(eveningCode)
            },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
            modifier = Modifier.fillMaxWidth().testTag("evening_action_add_match"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aggiungi partita in $eveningCode")
          }
          OutlinedButton(
            onClick = {
              actionTargetEvening = null
              onInsertEveningBefore(eveningCode)
            },
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("evening_action_insert_before"),
          ) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Nuova serata prima di $eveningCode")
          }
          OutlinedButton(
            onClick = {
              actionTargetEvening = null
              onInsertEveningAfter(eveningCode)
            },
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth().testTag("evening_action_insert_after"),
          ) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Nuova serata dopo $eveningCode")
          }
          if (evenings.size > 1) {
            OutlinedButton(
              onClick = {
                actionTargetEvening = null
                movingEveningCode = eveningCode
              },
              border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth().testTag("evening_action_move"),
            ) {
              Icon(
                Icons.Filled.SwapVert,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Sposta serata $eveningCode", color = AmberGold)
            }
          }
        }
      },
      confirmButton = {},
      dismissButton = {
        TextButton(onClick = { actionTargetEvening = null }) { Text("Annulla") }
      },
    )
  }

  movingEveningCode?.let { sourceCode ->
    val sourceEvening = evenings.firstOrNull { it.code == sourceCode }
    val otherEvenings = evenings.filter { it.code != sourceCode }
    if (sourceEvening != null && otherEvenings.isNotEmpty()) {
      MoveEveningDialog(
        sourceEvening = sourceEvening,
        otherEvenings = otherEvenings,
        onConfirm = { target ->
          movingEveningCode = null
          onMoveEvening(sourceCode, target)
        },
        onDismiss = { movingEveningCode = null },
      )
    } else {
      movingEveningCode = null
    }
  }
}

@Composable
private fun MoveEveningDialog(
  sourceEvening: EveningSummary,
  otherEvenings: List<EveningSummary>,
  onConfirm: (MoveEveningTarget) -> Unit,
  onDismiss: () -> Unit,
) {
  var insertBefore by remember { mutableStateOf(true) }
  var selectedRefCode by remember(otherEvenings) {
    mutableStateOf(otherEvenings.firstOrNull()?.code)
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = { Text("Sposta ${sourceEvening.code}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (sourceEvening.matches.size == 1) {
              "La partita di ${sourceEvening.code} verrà spostata e gli ID verranno riordinati automaticamente."
            } else {
              "Tutte le ${sourceEvening.matches.size} partite di ${sourceEvening.code} manterranno il loro ordine interno e gli ID verranno riordinati automaticamente."
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          FilterChip(
            selected = insertBefore,
            onClick = { insertBefore = true },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("Prima di") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AmberContainer,
                selectedLabelColor = AmberGold,
                selectedLeadingIconColor = AmberGold,
              ),
            modifier = Modifier.weight(1f).testTag("move_evening_before_chip"),
          )
          FilterChip(
            selected = !insertBefore,
            onClick = { insertBefore = false },
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("Dopo") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AmberContainer,
                selectedLabelColor = AmberGold,
                selectedLeadingIconColor = AmberGold,
              ),
            modifier = Modifier.weight(1f).testTag("move_evening_after_chip"),
          )
        }

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 260.dp)
              .verticalScroll(rememberScrollState()),
        ) {
          otherEvenings.forEach { ev ->
            val selected = selectedRefCode == ev.code
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { selectedRefCode = ev.code }
                  .padding(vertical = 4.dp),
            ) {
              RadioButton(
                selected = selected,
                onClick = { selectedRefCode = ev.code },
                colors = RadioButtonDefaults.colors(selectedColor = AmberGold),
              )
              Spacer(modifier = Modifier.width(6.dp))
              CodeBadge(text = ev.code, highlight = selected)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (ev.matches.size == 1) "1 partita" else "${ev.matches.size} partite",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        selectedRefCode?.let { refCode ->
          Text(
            text =
              if (insertBefore) "${sourceEvening.code} verrà spostata prima di $refCode"
              else "${sourceEvening.code} verrà spostata dopo $refCode",
            style = MaterialTheme.typography.labelMedium,
            color = AmberGold,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val ref = selectedRefCode ?: return@Button
          val target =
            if (insertBefore) MoveEveningTarget.Before(ref)
            else MoveEveningTarget.After(ref)
          onConfirm(target)
        },
        enabled = selectedRefCode != null,
        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
        modifier = Modifier.testTag("move_evening_confirm_button"),
      ) {
        Text("Sposta")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Annulla") }
    },
  )
}

@Composable
private fun GameFilterDialog(
  games: List<GameSummary>,
  selectedGameId: Long?,
  onSelect: (Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filteredGames =
    remember(games, searchQuery) {
      val q = searchQuery.trim()
      if (q.isEmpty()) games else games.filter { it.name.contains(q, ignoreCase = true) }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = { Text("Filtra per gioco") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (games.size > 6) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cerca gioco...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .heightIn(max = 320.dp)
              .verticalScroll(rememberScrollState()),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable { onSelect(null) }
                .padding(vertical = 6.dp),
          ) {
            RadioButton(
              selected = selectedGameId == null,
              onClick = { onSelect(null) },
              colors = RadioButtonDefaults.colors(selectedColor = AmberGold),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tutti i giochi", style = MaterialTheme.typography.bodyMedium)
          }
          filteredGames.forEach { game ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onSelect(game.id) }
                  .padding(vertical = 6.dp),
            ) {
              RadioButton(
                selected = selectedGameId == game.id,
                onClick = { onSelect(game.id) },
                colors = RadioButtonDefaults.colors(selectedColor = AmberGold),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = game.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Chiudi") }
    },
  )
}

@Composable
private fun PlayersFilterDialog(
  players: List<PlayerSummary>,
  initialSelectedIds: Set<Long>,
  onApply: (Set<Long>) -> Unit,
  onDismiss: () -> Unit,
) {
  var currentSelection by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = { Text("Filtra per giocatori (tutti presenti)") },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 340.dp)
            .verticalScroll(rememberScrollState()),
      ) {
        players.forEach { player ->
          val checked = player.id in currentSelection
          val playerColor = PlayerColorPalette.resolvePlayerColor(player.id, player.colorHex)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  currentSelection =
                    if (checked) currentSelection - player.id else currentSelection + player.id
                }
                .padding(vertical = 5.dp),
          ) {
            Checkbox(
              checked = checked,
              onCheckedChange = { isChecked ->
                currentSelection =
                  if (isChecked) currentSelection + player.id else currentSelection - player.id
              },
              colors =
                CheckboxDefaults.colors(
                  checkedColor = EmeraldSync,
                  checkmarkColor = SlateSurface,
                ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            InitialDot(name = player.name, color = playerColor)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = player.name,
              style = MaterialTheme.typography.bodyMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onApply(currentSelection) },
        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = OnAmber),
      ) {
        Text("Applica")
      }
    },
    dismissButton = {
      Row {
        if (currentSelection.isNotEmpty()) {
          TextButton(onClick = { currentSelection = emptySet() }) {
            Text("Nessuno")
          }
        }
        TextButton(onClick = onDismiss) { Text("Annulla") }
      }
    },
  )
}
