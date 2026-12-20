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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.CodeFormatter
import com.example.data.local.CodeRenumberEngine
import com.example.data.local.MatchOrderingSnapshot
import com.example.data.local.MatchTargetEvening
import com.example.domain.model.GameSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerSummary
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MatchEditorSheet(
  editingMatch: MatchDetail?,
  initialEveningTarget: MatchTargetEvening? = null,
  existingMatches: List<MatchDetail>,
  games: List<GameSummary>,
  players: List<PlayerSummary>,
  onAddGame: (String, (GameSummary) -> Unit) -> Unit,
  onAddPlayer: (String, (PlayerSummary) -> Unit) -> Unit,
  onSave: (
    existingMatchId: Long?,
    target: MatchTargetEvening,
    gameId: Long,
    notes: String?,
    participants: List<Pair<Long, Boolean>>,
  ) -> Unit,
  onDelete: (Long, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val coroutineScope = rememberCoroutineScope()

  val existingSnapshots =
    remember(existingMatches) {
      existingMatches.map { m ->
        MatchOrderingSnapshot(
          id = m.id,
          matchCode = m.matchCode,
          eveningCode = m.eveningCode,
          eveningOrder = CodeFormatter.extractNumericOrder(m.eveningCode, m.numericOrder),
          numericOrder = m.numericOrder,
        )
      }
    }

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

  var createdEveningTarget by
    remember(editingMatch?.id, initialEveningTarget, suggestedNewEvening) {
      mutableStateOf<MatchTargetEvening?>(
        when {
          editingMatch != null -> null
          initialEveningTarget is MatchTargetEvening.InsertBefore ||
            initialEveningTarget is MatchTargetEvening.InsertAfter -> initialEveningTarget
          existingEvenings.isEmpty() -> MatchTargetEvening.ExistingOrEnd(suggestedNewEvening)
          else -> null
        }
      )
    }

  var selectedTarget by
    remember(editingMatch?.id, initialEveningTarget, suggestedNewEvening) {
      mutableStateOf(
        when {
          editingMatch != null -> MatchTargetEvening.ExistingOrEnd(editingMatch.eveningCode)
          initialEveningTarget != null -> initialEveningTarget
          existingEvenings.isNotEmpty() -> MatchTargetEvening.ExistingOrEnd(existingEvenings.first())
          else -> MatchTargetEvening.ExistingOrEnd(suggestedNewEvening)
        }
      )
    }

  val createdEveningPlan =
    remember(createdEveningTarget, existingSnapshots) {
      createdEveningTarget?.let { target ->
        CodeRenumberEngine.planInsertMatch(existingSnapshots, target)
      }
    }

  val previewPlan =
    remember(editingMatch, existingSnapshots, selectedTarget) {
      if (editingMatch == null) {
        CodeRenumberEngine.planInsertMatch(existingSnapshots, selectedTarget)
      } else null
    }

  val isNewChipSelected = createdEveningTarget != null && selectedTarget == createdEveningTarget

  val eveningScrollState = rememberScrollState()
  val eveningOffsets = remember { mutableStateMapOf<String, Int>() }
  var pendingEveningAutoScroll by
    remember(editingMatch?.id, initialEveningTarget) { mutableStateOf(true) }

  val initialEveningCodeForScroll =
    (selectedTarget as? MatchTargetEvening.ExistingOrEnd)?.eveningCode

  LaunchedEffect(
    pendingEveningAutoScroll,
    editingMatch?.id,
    initialEveningTarget,
    initialEveningCodeForScroll?.let { eveningOffsets[it] },
  ) {
    if (!pendingEveningAutoScroll) return@LaunchedEffect
    if (isNewChipSelected) {
      eveningScrollState.scrollTo(0)
      pendingEveningAutoScroll = false
    } else {
      val offset = initialEveningCodeForScroll?.let { eveningOffsets[it] }
      if (offset != null) {
        eveningScrollState.scrollTo(offset)
        pendingEveningAutoScroll = false
      }
    }
  }

  val lastMatch = existingMatches.firstOrNull()
  val initialGameId =
    editingMatch?.gameId ?: lastMatch?.gameId?.takeIf { id -> games.any { it.id == id } }
  var selectedGameId by remember(editingMatch?.id) { mutableStateOf(initialGameId) }
  var gameSearch by remember { mutableStateOf("") }

  // Games sorted strictly alphabetically
  val orderedGames =
    remember(games) {
      games.sortedBy { it.name.lowercase() }
    }
  val filteredGames =
    remember(orderedGames, gameSearch) {
      val q = gameSearch.trim().lowercase()
      if (q.isEmpty()) orderedGames else orderedGames.filter { it.name.lowercase().contains(q) }
    }

  val gameScrollState = rememberScrollState()
  val gameOffsets = remember { mutableStateMapOf<Long, Int>() }
  var autoScrollTargetGameId by remember(editingMatch?.id) { mutableStateOf(initialGameId) }

  LaunchedEffect(autoScrollTargetGameId, gameOffsets[autoScrollTargetGameId ?: -1L]) {
    val targetId = autoScrollTargetGameId ?: return@LaunchedEffect
    val offset = gameOffsets[targetId] ?: return@LaunchedEffect
    gameScrollState.animateScrollTo(offset)
    autoScrollTargetGameId = null
  }
  val orderedPlayers =
    remember(players, existingMatches) {
      val eveningsByPlayer = HashMap<Long, HashSet<String>>()
      val matchesByPlayer = HashMap<Long, Int>()
      for (match in existingMatches) {
        for (part in match.participants) {
          eveningsByPlayer.getOrPut(part.playerId) { HashSet() }.add(match.eveningCode)
          matchesByPlayer[part.playerId] = (matchesByPlayer[part.playerId] ?: 0) + 1
        }
      }
      players.sortedWith(
        compareByDescending<PlayerSummary> { eveningsByPlayer[it.id]?.size ?: 0 }
          .thenByDescending { matchesByPlayer[it.id] ?: 0 }
          .thenBy { it.name.lowercase() }
      )
    }

  val playerScrollState = rememberScrollState()
  val playerOffsets = remember { mutableStateMapOf<Long, Int>() }
  var autoScrollTargetPlayerId by remember(editingMatch?.id) { mutableStateOf<Long?>(null) }

  LaunchedEffect(autoScrollTargetPlayerId, playerOffsets[autoScrollTargetPlayerId ?: -1L]) {
    val targetId = autoScrollTargetPlayerId ?: return@LaunchedEffect
    val offset = playerOffsets[targetId] ?: return@LaunchedEffect
    playerScrollState.animateScrollTo(offset)
    autoScrollTargetPlayerId = null
  }

  val selectedPlayerIds =
    remember(editingMatch?.id) {
      mutableStateListOf<Long>().apply {
        if (editingMatch != null) {
          editingMatch.participants.forEach { add(it.playerId) }
        } else {
          lastMatch?.participants?.forEach { add(it.playerId) }
        }
      }
    }
  val winnerIds =
    remember(editingMatch?.id) {
      mutableStateListOf<Long>().apply {
        editingMatch?.participants?.filter { it.won }?.forEach { add(it.playerId) }
      }
    }

  var notes by remember(editingMatch?.id) { mutableStateOf(editingMatch?.notes.orEmpty()) }
  var showAddGameDialog by remember { mutableStateOf(false) }
  var showAddPlayerDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val canSave = selectedGameId != null && selectedPlayerIds.isNotEmpty()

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
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (editingMatch == null) "Nuova Partita" else "Modifica Partita",
            style = MaterialTheme.typography.headlineSmall,
          )
          val idSummary =
            if (editingMatch != null) {
              val targetEveningText =
                (selectedTarget as? MatchTargetEvening.ExistingOrEnd)?.eveningCode
                  ?: editingMatch.eveningCode
              "ID Partita: ${editingMatch.matchCode} • Serata $targetEveningText"
            } else {
              val pCode = previewPlan?.newMatchCode ?: "P0001"
              val sCode = previewPlan?.newEveningCode ?: suggestedNewEvening
              val shiftNotice =
                if ((previewPlan?.updatesForExisting?.size ?: 0) > 0) " • riordina ID successivi" else ""
              "ID Partita: $pCode • Serata $sCode$shiftNotice"
            }
          Text(
            text = idSummary,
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

      Spacer(modifier = Modifier.height(14.dp))

      // Section 1: Serata (bold title + yellow '+' icon on right, max 2 visible rows vertical scroll)
      EditorSectionHeader(
        title = "Serata",
        addContentDescription = "Nuova serata",
        addTestTag = "inline_add_evening_button",
        onAddClick = {
          val targetToCreate =
            createdEveningTarget ?: MatchTargetEvening.ExistingOrEnd(suggestedNewEvening)
          createdEveningTarget = targetToCreate
          selectedTarget = targetToCreate
          coroutineScope.launch { eveningScrollState.animateScrollTo(0) }
        },
      )

      // 2 chip rows = 2 * 48.dp + 8.dp vertical padding = 104.dp
      ScrollableChipBox(
        maxHeight = 104.dp,
        scrollState = eveningScrollState,
        testTag = "editor_evenings_box",
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(0.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          createdEveningTarget?.let { createdTarget ->
            val createdCode = createdEveningPlan?.newEveningCode ?: suggestedNewEvening
            val chipLabel =
              when (createdTarget) {
                is MatchTargetEvening.InsertBefore ->
                  "$createdCode • prima di ${createdTarget.referenceEveningCode}"
                is MatchTargetEvening.InsertAfter ->
                  "$createdCode • dopo ${createdTarget.referenceEveningCode}"
                is MatchTargetEvening.ExistingOrEnd -> "$createdCode • nuova"
              }
            FilterChip(
              selected = isNewChipSelected,
              onClick = { selectedTarget = createdTarget },
              label = {
                Text(
                  text = chipLabel,
                  fontFamily = MonoFontFamily,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              leadingIcon =
                if (isNewChipSelected) {
                  {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                } else null,
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = AmberContainer,
                  selectedLabelColor = AmberGold,
                  selectedLeadingIconColor = AmberGold,
                ),
              modifier = Modifier.testTag("editor_new_evening_chip"),
            )
          }

          existingEvenings.forEach { code ->
            val selected =
              !isNewChipSelected &&
                (selectedTarget as? MatchTargetEvening.ExistingOrEnd)?.eveningCode == code
            FilterChip(
              selected = selected,
              onClick = { selectedTarget = MatchTargetEvening.ExistingOrEnd(code) },
              label = {
                Text(
                  text = code,
                  fontFamily = MonoFontFamily,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              leadingIcon =
                if (selected) {
                  {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                } else null,
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = AmberContainer,
                  selectedLabelColor = AmberGold,
                  selectedLeadingIconColor = AmberGold,
                ),
              modifier =
                Modifier.onGloballyPositioned { coords ->
                  eveningOffsets[code] = coords.positionInParent().y.roundToInt()
                },
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Section 2: Gioco (bold title + yellow '+' icon on right, full-width search bar, 4 visible rows vertical scroll alphabetical)
      EditorSectionHeader(
        title = "Gioco",
        addContentDescription = "Nuovo gioco",
        addTestTag = "inline_add_game_button",
        onAddClick = { showAddGameDialog = true },
      )

      OutlinedTextField(
        value = gameSearch,
        onValueChange = { gameSearch = it },
        placeholder = { Text("Cerca gioco...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Cerca gioco") },
        trailingIcon =
          if (gameSearch.isNotEmpty()) {
            {
              IconButton(onClick = { gameSearch = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Svuota ricerca")
              }
            }
          } else null,
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("game_search_input"),
      )

      if (games.isEmpty()) {
        Text(
          text = "Nessun gioco nel catalogo. Tocca + per aggiungerne uno.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else if (filteredGames.isEmpty()) {
        Text(
          text = "Nessun gioco trovato per \"$gameSearch\".",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        // 4 chip rows = 4 * 48.dp + 8.dp vertical padding = 200.dp
        ScrollableChipBox(
          maxHeight = 200.dp,
          scrollState = gameScrollState,
          testTag = "editor_games_box",
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            filteredGames.forEach { game ->
              val selected = selectedGameId == game.id
              FilterChip(
                selected = selected,
                onClick = { selectedGameId = game.id },
                label = {
                  Text(
                    text = game.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon =
                  if (selected) {
                    {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberContainer,
                    selectedLabelColor = AmberGold,
                    selectedLeadingIconColor = AmberGold,
                  ),
                modifier =
                  Modifier.onGloballyPositioned { coords ->
                    gameOffsets[game.id] = coords.positionInParent().y.roundToInt()
                  },
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Section 3: Giocatori (same bold title + yellow '+' icon on right, max 2 rows vertical scroll sorted by presences)
      EditorSectionHeader(
        title = "Giocatori (${selectedPlayerIds.size})",
        addContentDescription = "Nuovo giocatore",
        addTestTag = "inline_add_player_button",
        onAddClick = { showAddPlayerDialog = true },
      )

      if (orderedPlayers.isEmpty()) {
        Text(
          text = "Nessun giocatore nel catalogo. Tocca + per aggiungerne uno.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        // 2 chip rows = 2 * 48.dp + 8.dp vertical padding = 104.dp
        ScrollableChipBox(
          maxHeight = 104.dp,
          scrollState = playerScrollState,
          testTag = "editor_players_box",
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            orderedPlayers.forEach { player ->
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
                label = {
                  Text(
                    text = player.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon =
                  if (isSelected) {
                    {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  } else null,
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SlateSurfaceElevated,
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                  ),
                modifier =
                  Modifier.onGloballyPositioned { coords ->
                    playerOffsets[player.id] = coords.positionInParent().y.roundToInt()
                  },
              )
            }
          }
        }
      }

      // Section 4: Vincitori
      if (selectedPlayerIds.isNotEmpty()) {
        Spacer(modifier = Modifier.height(16.dp))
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
                  tint =
                    if (isWinner) AmberGold
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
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
                  color =
                    if (isWinner) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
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
            onSave(editingMatch?.id, selectedTarget, gameId, notes, participantPairs)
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
        gameSearch = ""
        onAddGame(name) { created ->
          selectedGameId = created.id
          autoScrollTargetGameId = created.id
        }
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
          autoScrollTargetPlayerId = created.id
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
        Text("La partita verrà rimossa e gli ID successivi saranno riallineati automaticamente.")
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

@Composable
private fun EditorSectionHeader(
  title: String,
  addContentDescription: String,
  addTestTag: String,
  onAddClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    IconButton(
      onClick = onAddClick,
      modifier = Modifier.minimumInteractiveComponentSize().testTag(addTestTag),
    ) {
      Icon(
        imageVector = Icons.Filled.Add,
        contentDescription = addContentDescription,
        tint = AmberGold,
      )
    }
  }
}

@Composable
private fun ScrollableChipBox(
  maxHeight: Dp,
  scrollState: androidx.compose.foundation.ScrollState,
  testTag: String,
  content: @Composable () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = ObsidianBg.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, OutlineSubtle),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(max = maxHeight)
          .drawWithContent {
            drawContent()
            if (scrollState.maxValue > 0) {
              val padY = 6.dp.toPx()
              val trackHeight = (size.height - 2f * padY).coerceAtLeast(0f)
              val contentHeight = size.height + scrollState.maxValue
              val thumbHeight =
                (trackHeight * (size.height / contentHeight))
                  .coerceAtLeast(20.dp.toPx())
                  .coerceAtMost(trackHeight)
              val fraction = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
              val thumbTop = padY + fraction * (trackHeight - thumbHeight)
              val barWidth = 3.dp.toPx()
              val barLeft = size.width - barWidth - 3.dp.toPx()
              drawRoundRect(
                color = AmberGold.copy(alpha = 0.55f),
                topLeft = Offset(barLeft, thumbTop),
                size = Size(barWidth, thumbHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
              )
            }
          }
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
      ) {
        content()
      }
    }
  }
}
