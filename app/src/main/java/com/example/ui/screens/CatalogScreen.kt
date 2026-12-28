package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.GameSummary
import com.example.domain.model.PlayerStats
import com.example.domain.model.PlayerSummary
import com.example.ui.components.GameDetailSheet
import com.example.ui.components.InitialDot
import com.example.ui.components.LedgerSubtitleBar
import com.example.ui.components.NameInputDialog
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PlayerColorPalette
import com.example.ui.theme.SkySlate
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.viewmodel.BoardLogUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
  uiState: BoardLogUiState,
  onAddGame: (String) -> Unit,
  onRenameGame: (Long, String) -> Unit,
  onAddPlayer: (String) -> Unit,
  onRenamePlayer: (Long, String) -> Unit,
  onUpdatePlayerColor: (Long, String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var showAddGame by remember { mutableStateOf(false) }
  var showAddPlayer by remember { mutableStateOf(false) }
  var renamingGame by remember { mutableStateOf<GameSummary?>(null) }
  var selectedGame by remember { mutableStateOf<GameFrequencyStats?>(null) }
  var renamingPlayer by remember { mutableStateOf<PlayerSummary?>(null) }
  var coloringPlayer by remember { mutableStateOf<PlayerSummary?>(null) }

  Column(modifier = modifier.fillMaxSize().testTag("catalog_screen")) {
    uiState.activeLedger?.let { ledger ->
      LedgerSubtitleBar(
        ledgerName = ledger.name,
        modifier = Modifier.padding(top = 6.dp),
      )
    }
    SingleChoiceSegmentedButtonRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      listOf("Giochi (${uiState.games.size})", "Giocatori (${uiState.players.size})").forEachIndexed {
        index,
        label ->
        SegmentedButton(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
          colors =
            SegmentedButtonDefaults.colors(
              activeContainerColor = AmberContainer,
              activeContentColor = AmberGold,
              inactiveContainerColor = SlateSurface,
              inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
          Text(label, maxLines = 1)
        }
      }
    }

    if (selectedTab == 0) {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Button(
            onClick = { showAddGame = true },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
            modifier = Modifier.fillMaxWidth().testTag("catalog_add_game_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aggiungi nuovo gioco")
          }
        }

        // Scaffale da Rispolverare (least played overall, independent of chronology)
        if (uiState.dustyShelfGames.isNotEmpty() && uiState.gameStats.size > 1) {
          item {
            Card(
              colors = CardDefaults.cardColors(containerColor = SlateSurface),
              border = BorderStroke(1.dp, SkySlate.copy(alpha = 0.45f)),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.Inventory2,
                    contentDescription = "Scaffale da rispolverare",
                    tint = SkySlate,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Scaffale da Rispolverare",
                    style = MaterialTheme.typography.titleSmall,
                    color = SkySlate,
                  )
                }
                Text(
                  text = "I giochi con meno partite e, a parità, non giocati da più tempo:",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  uiState.dustyShelfGames.forEach { g ->
                    val label =
                      if (g.lastPlayedEveningCode != null) {
                        "${g.gameName} (${g.matchCount} • ${g.lastPlayedEveningCode})"
                      } else {
                        "${g.gameName} (${g.matchCount})"
                      }
                    Surface(
                      color = SlateSurfaceElevated,
                      shape = RoundedCornerShape(50),
                    ) {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        items(uiState.gameStats, key = { it.gameId }) { game ->
          GameCatalogCard(
            stat = game,
            onClick = { if (game.matchCount > 0) selectedGame = game },
            onRename = { renamingGame = GameSummary(game.gameId, game.gameName) },
          )
        }
      }
    } else {
      val statsById = uiState.playerStats.associateBy { it.playerId }
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item {
          Button(
            onClick = { showAddPlayer = true },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
            modifier = Modifier.fillMaxWidth().testTag("catalog_add_player_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aggiungi nuovo giocatore")
          }
        }

        items(uiState.players, key = { it.id }) { player ->
          PlayerCatalogCard(
            player = player,
            stats = statsById[player.id],
            onPickColor = { coloringPlayer = player },
            onRename = { renamingPlayer = player },
          )
        }
      }
    }
  }

  if (showAddGame) {
    NameInputDialog(
      title = "Nuovo Gioco",
      label = "Nome del gioco",
      confirmLabel = "Aggiungi",
      onConfirm = {
        showAddGame = false
        onAddGame(it)
      },
      onDismiss = { showAddGame = false },
    )
  }

  if (showAddPlayer) {
    NameInputDialog(
      title = "Nuovo Giocatore",
      label = "Nome del giocatore",
      confirmLabel = "Aggiungi",
      onConfirm = {
        showAddPlayer = false
        onAddPlayer(it)
      },
      onDismiss = { showAddPlayer = false },
    )
  }

  renamingGame?.let { target ->
    NameInputDialog(
      title = "Rinomina Gioco",
      label = "Nuovo nome",
      initialValue = target.name,
      confirmLabel = "Rinomina",
      onConfirm = { newName ->
        renamingGame = null
        onRenameGame(target.id, newName)
      },
      onDismiss = { renamingGame = null },
    )
  }

  renamingPlayer?.let { target ->
    NameInputDialog(
      title = "Rinomina Giocatore",
      label = "Nuovo nome",
      initialValue = target.name,
      confirmLabel = "Rinomina",
      onConfirm = { newName ->
        renamingPlayer = null
        onRenamePlayer(target.id, newName)
      },
      onDismiss = { renamingPlayer = null },
    )
  }

  coloringPlayer?.let { target ->
    PlayerColorPickerDialog(
      player = target,
      onSelectColor = { hex ->
        coloringPlayer = null
        onUpdatePlayerColor(target.id, hex)
      },
      onDismiss = { coloringPlayer = null },
    )
  }
  selectedGame?.let { game ->
    val freshGame = uiState.gameStats.firstOrNull { it.gameId == game.gameId } ?: game
    GameDetailSheet(
      game = freshGame,
      matches = uiState.matches,
      players = uiState.players,
      onDismiss = { selectedGame = null },
    )
  }
}

@Composable
private fun GameCatalogCard(
  stat: GameFrequencyStats,
  onClick: () -> Unit,
  onRename: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .then(if (stat.matchCount > 0) Modifier.clickable(onClick = onClick) else Modifier),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stat.gameName,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text =
            if (stat.matchCount == 0) "Nessuna partita registrata"
            else "${stat.matchCount} partite (${String.format(Locale.ITALIAN, "%.0f%%", stat.sharePercent)}) • Media ${String.format(Locale.ITALIAN, "%.1f", stat.avgPlayers)} gioc." +
              (stat.topWinnerName?.let { " • Top: $it (${stat.topWinnerWins}V)" } ?: ""),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onRename) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = "Rinomina ${stat.gameName}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun PlayerCatalogCard(
  player: PlayerSummary,
  stats: PlayerStats?,
  onPickColor: () -> Unit,
  onRename: () -> Unit,
) {
  val playerColor = PlayerColorPalette.resolvePlayerColor(player.id, player.colorHex)

  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
    ) {
      Box(
        modifier =
          Modifier.clip(CircleShape)
            .clickable(onClick = onPickColor)
            .padding(4.dp)
            .testTag("player_color_dot_${player.id}"),
      ) {
        InitialDot(name = player.name, color = playerColor)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = player.name,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            if (stats == null || stats.matchesPlayed == 0) "Nessuna partita ancora"
            else "${stats.wins}V / ${stats.matchesPlayed}G (${String.format(Locale.ITALIAN, "%.1f%%", stats.winRatePercent)}) • Indice ${String.format(Locale.ITALIAN, "%.2fx", stats.weightedPerformanceIndex)}",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onPickColor,
        modifier = Modifier.testTag("player_color_button_${player.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Palette,
          contentDescription = "Cambia colore ${player.name}",
          tint = playerColor,
        )
      }
      IconButton(onClick = onRename) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = "Rinomina ${player.name}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerColorPickerDialog(
  player: PlayerSummary,
  onSelectColor: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val currentResolved = PlayerColorPalette.resolvePlayerColor(player.id, player.colorHex)

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SlateSurface,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        InitialDot(name = player.name, color = currentResolved)
        Text(
          text = "Colore di ${player.name}",
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Scegli il colore mostrato accanto al giocatore nella classifica e nel catalogo:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          PlayerColorPalette.options.forEach { option ->
            val isSelected =
              player.colorHex?.equals(option.hex, ignoreCase = true) == true ||
                (player.colorHex == null && currentResolved == option.color)
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .background(option.color.copy(alpha = 0.22f))
                  .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) Color.White else option.color.copy(alpha = 0.65f),
                    shape = CircleShape,
                  )
                  .clickable { onSelectColor(option.hex) }
                  .testTag("color_swatch_${option.hex}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(30.dp).clip(CircleShape).background(option.color),
              ) {
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "${option.label} selezionato",
                    tint = ObsidianBg,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (player.colorHex != null) {
        TextButton(onClick = { onSelectColor(null) }) {
          Text("Ripristina predefinito")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Chiudi")
      }
    },
  )
}
