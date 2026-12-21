package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.HeadToHeadStats
import com.example.domain.model.PlayerStats
import com.example.domain.model.PlayerSummary
import com.example.domain.model.TrophyAward
import com.example.domain.model.TrophyType
import com.example.ui.components.InitialDot
import com.example.ui.components.LedgerSubtitleBar
import com.example.ui.components.PlayerDetailSheet
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PlayerColorPalette
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.viewmodel.BoardLogUiState
import java.util.Locale

@Composable
fun StatsScreen(
  uiState: BoardLogUiState,
  onSelectH2H: (Long, Long) -> Unit,
  onOpenEveningsFiltered: (Long, Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Classifica", "Testa a Testa", "Trofei")

  Column(modifier = modifier.fillMaxSize().testTag("stats_screen")) {
    uiState.activeLedger?.let { ledger ->
      LedgerSubtitleBar(
        ledgerName = ledger.name,
        modifier = Modifier.padding(top = 6.dp),
      )
    }
    SingleChoiceSegmentedButtonRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      tabs.forEachIndexed { index, title ->
        SegmentedButton(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
          colors =
            SegmentedButtonDefaults.colors(
              activeContainerColor = AmberContainer,
              activeContentColor = AmberGold,
              inactiveContainerColor = SlateSurface,
              inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
          Text(title, maxLines = 1)
        }
      }
    }

    when (selectedTab) {
      0 ->
        LeaderboardTab(
          playerStats = uiState.playerStats,
          trophies = uiState.trophies,
          minMatchesForLeaderboard = uiState.minMatchesForLeaderboard,
          weightedSmoothingK = uiState.weightedSmoothingK,
          onOpenEveningsFiltered = onOpenEveningsFiltered,
        )
      1 ->
        HeadToHeadTab(
          players = uiState.players,
          selectedAId = uiState.h2hPlayerAId,
          selectedBId = uiState.h2hPlayerBId,
          h2h = uiState.headToHead,
          onSelect = onSelectH2H,
        )
      2 ->
        TrophiesTab(
          trophies = uiState.trophies,
          minMatches = uiState.minMatchesForTrophies,
        )
    }
  }
}

@Composable
private fun LeaderboardTab(
  playerStats: List<PlayerStats>,
  trophies: List<TrophyAward>,
  minMatchesForLeaderboard: Int,
  weightedSmoothingK: Int,
  onOpenEveningsFiltered: (Long, Long) -> Unit,
) {
  var sortByWeighted by remember { mutableStateOf(false) }
  var selectedPlayerId by remember { mutableStateOf<Long?>(null) }

  val trophiesByPlayerName =
    remember(trophies) {
      val map = HashMap<String, MutableList<TrophyAward>>()
      for (award in trophies) {
        for (name in award.playerNames) {
          map.getOrPut(name) { mutableListOf() }.add(award)
        }
      }
      map
    }

  val sorted =
    remember(playerStats, sortByWeighted) {
      if (sortByWeighted) {
        playerStats.sortedWith(
          compareByDescending<PlayerStats> { it.weightedPerformanceIndex }
            .thenByDescending { it.winRatePercent }
            .thenByDescending { it.matchesPlayed }
        )
      } else {
        playerStats.sortedWith(
          compareByDescending<PlayerStats> { it.winRatePercent }
            .thenByDescending { it.weightedPerformanceIndex }
            .thenByDescending { it.matchesPlayed }
        )
      }
    }

  val (qualified, qualifying) =
    remember(sorted, minMatchesForLeaderboard) {
      sorted.partition { it.matchesPlayed >= minMatchesForLeaderboard }
    }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          FilterChip(
            selected = !sortByWeighted,
            onClick = { sortByWeighted = false },
            label = { Text("Ordina per % Vittorie") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AmberContainer,
                selectedLabelColor = AmberGold,
              ),
          )
          FilterChip(
            selected = sortByWeighted,
            onClick = { sortByWeighted = true },
            label = { Text("Ordina per Indice Pesato") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = EmeraldContainer,
                selectedLabelColor = EmeraldSync,
              ),
          )
        }
        val paramsCaption =
          buildString {
            append("Qualifica: ≥$minMatchesForLeaderboard partite")
            if (weightedSmoothingK > 0) {
              append(" • Smorzamento k=$weightedSmoothingK")
            }
          }
        Text(
          text = paramsCaption,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 2.dp),
        )
      }
    }

    if (sorted.isEmpty()) {
      item {
        EmptyStatsCard("Nessun giocatore con partite registrate.")
      }
    } else {
      if (qualified.isNotEmpty()) {
        itemsIndexed(qualified, key = { _, p -> p.playerId }) { index, stat ->
          val playerTrophies = trophiesByPlayerName[stat.playerName].orEmpty()
          PlayerLeaderboardCard(
            rank = index + 1,
            stat = stat,
            playerTrophies = playerTrophies,
            isQualifying = false,
            onClick = { selectedPlayerId = stat.playerId },
          )
        }
      }

      if (qualifying.isNotEmpty()) {
        item(key = "qualifying_section_header") {
          Text(
            text =
              if (qualified.isEmpty()) {
                "In qualifica (nessun giocatore ha ancora $minMatchesForLeaderboard partite)"
              } else {
                "In qualifica (meno di $minMatchesForLeaderboard partite)"
              },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = if (qualified.isNotEmpty()) 8.dp else 2.dp),
          )
        }
        items(qualifying, key = { p -> "q_${p.playerId}" }) { stat ->
          val playerTrophies = trophiesByPlayerName[stat.playerName].orEmpty()
          PlayerLeaderboardCard(
            rank = null,
            stat = stat,
            playerTrophies = playerTrophies,
            isQualifying = true,
            onClick = { selectedPlayerId = stat.playerId },
          )
        }
      }
    }
  }

  val selectedPlayer = selectedPlayerId?.let { id -> playerStats.firstOrNull { it.playerId == id } }
  if (selectedPlayer != null) {
    PlayerDetailSheet(
      stat = selectedPlayer,
      playerTrophies = trophiesByPlayerName[selectedPlayer.playerName].orEmpty(),
      onGameClick = { gameId ->
        selectedPlayerId = null
        onOpenEveningsFiltered(selectedPlayer.playerId, gameId)
      },
      onDismiss = { selectedPlayerId = null },
    )
  }
}

@Composable
private fun PlayerLeaderboardCard(
  rank: Int?,
  stat: PlayerStats,
  playerTrophies: List<TrophyAward>,
  isQualifying: Boolean,
  onClick: () -> Unit,
) {
  val rankColor =
    when (rank) {
      1 -> AmberGold
      2 -> MaterialTheme.colorScheme.onSurface
      3 -> CoralRivalry
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val playerColor = PlayerColorPalette.resolvePlayerColor(stat.playerId, stat.colorHex)
  val perfColor =
    if (stat.weightedPerformanceIndex >= 1.0) EmeraldSync else MaterialTheme.colorScheme.onSurfaceVariant

  Card(
    colors =
      CardDefaults.cardColors(
        containerColor = if (isQualifying) SlateSurface.copy(alpha = 0.72f) else SlateSurface
      ),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("player_card_${stat.playerId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = if (rank != null) "#$rank" else "—",
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
          color = rankColor,
          modifier = Modifier.width(34.dp),
        )
        InitialDot(name = stat.playerName, color = playerColor)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stat.playerName,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (playerTrophies.isNotEmpty()) {
              Spacer(modifier = Modifier.width(6.dp))
              Surface(
                color = SlateSurfaceElevated,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("player_trophies_badge_${stat.playerId}"),
              ) {
                Text(
                  text = playerTrophies.joinToString(" ") { it.emoji },
                  fontSize = 13.sp,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = "${stat.wins}V / ${stat.matchesPlayed}G",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          color = SlateSurfaceElevated,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
              text = "% Vittorie",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = String.format(Locale.ITALIAN, "%.1f%%", stat.winRatePercent),
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
              color = AmberGold,
            )
          }
        }
        Surface(
          color = SlateSurfaceElevated,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
              text = "Win Rate Pesata",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = String.format(Locale.ITALIAN, "%.2fx vs atteso", stat.weightedPerformanceIndex),
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
              color = perfColor,
            )
          }
        }
      }

      val ratio = (stat.winRatePercent / 100.0).toFloat().coerceIn(0f, 1f)
      Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
        drawRoundRect(
          color = SlateSurfaceElevated,
          cornerRadius = CornerRadius(6f, 6f),
          size = size,
        )
        if (ratio > 0f) {
          drawRoundRect(
            color = AmberGold,
            cornerRadius = CornerRadius(6f, 6f),
            size = Size(width = size.width * ratio, height = size.height),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeadToHeadTab(
  players: List<PlayerSummary>,
  selectedAId: Long?,
  selectedBId: Long?,
  h2h: HeadToHeadStats?,
  onSelect: (Long, Long) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    if (players.size < 2) {
      item { EmptyStatsCard("Servono almeno 2 giocatori nel registro per il confronto Testa a Testa.") }
      return@LazyColumn
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, OutlineSubtle),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Giocatore A", style = MaterialTheme.typography.labelLarge, color = AmberGold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            players.forEach { p ->
              FilterChip(
                selected = p.id == selectedAId,
                onClick = {
                  val bId = if (p.id == selectedBId) players.first { it.id != p.id }.id else (selectedBId ?: players.first { it.id != p.id }.id)
                  onSelect(p.id, bId)
                },
                label = { Text(p.name) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberContainer,
                    selectedLabelColor = AmberGold,
                  ),
              )
            }
          }

          Text("Giocatore B", style = MaterialTheme.typography.labelLarge, color = CoralRivalry)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            players.filter { it.id != selectedAId }.forEach { p ->
              FilterChip(
                selected = p.id == selectedBId,
                onClick = {
                  val aId = selectedAId ?: players.first { it.id != p.id }.id
                  onSelect(aId, p.id)
                },
                label = { Text(p.name) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CoralContainer,
                    selectedLabelColor = CoralRivalry,
                  ),
              )
            }
          }
        }
      }
    }

    if (h2h != null) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "${h2h.playerA.name} vs ${h2h.playerB.name}",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = "${h2h.sharedMatches} partite giocate insieme sullo stesso tavolo",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (h2h.sharedMatches > 0) {
              val total = h2h.sharedMatches.toFloat()
              Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                val wA = (h2h.winsA / total) * size.width
                val wCo = (h2h.coWins / total) * size.width
                val wB = (h2h.winsB / total) * size.width
                drawRoundRect(
                  color = SlateSurfaceElevated,
                  cornerRadius = CornerRadius(10f, 10f),
                  size = size,
                )
                var x = 0f
                if (wA > 0f) {
                  drawRect(color = AmberGold, topLeft = Offset(x, 0f), size = Size(wA, size.height))
                  x += wA
                }
                if (wCo > 0f) {
                  drawRect(color = EmeraldSync, topLeft = Offset(x, 0f), size = Size(wCo, size.height))
                  x += wCo
                }
                if (wB > 0f) {
                  drawRect(color = CoralRivalry, topLeft = Offset(x, 0f), size = Size(wB, size.height))
                }
              }

              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                H2HMetric(h2h.playerA.name, h2h.winsA.toString(), AmberGold)
                H2HMetric("Insieme", h2h.coWins.toString(), EmeraldSync)
                H2HMetric(h2h.playerB.name, h2h.winsB.toString(), CoralRivalry)
                H2HMetric("Altri", h2h.otherPlayerWins.toString(), MaterialTheme.colorScheme.onSurfaceVariant)
              }

              if (h2h.commonGames.isNotEmpty()) {
                Text(
                  text = "Giochi condivisi più frequenti",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                h2h.commonGames.take(5).forEach { (gameName, count) ->
                  Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(gameName, style = MaterialTheme.typography.bodyMedium)
                    Text(
                      "$count partite",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                      color = AmberGold,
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
}

@Composable
private fun H2HMetric(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
      color = color,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun TrophiesTab(trophies: List<TrophyAward>, minMatches: Int) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item {
      Text(
        text = "Trofei calcolati automaticamente (soglia Cecchino/Sfigato/Sopra la Media: $minMatches partite, regolabile in Impostazioni).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (trophies.isEmpty()) {
      item {
        EmptyStatsCard("Registra qualche partita per sbloccare i primi trofei del gruppo.")
      }
    } else {
      items(trophies) { award ->
        TrophyCard(award)
      }
    }
  }
}

@Composable
private fun TrophyCard(award: TrophyAward) {
  val accentColor =
    when (award.type) {
      TrophyType.SFIGATO -> CoralRivalry
      TrophyType.SOPRA_LA_MEDIA -> EmeraldSync
      else -> AmberGold
    }
  val containerBg =
    when (award.type) {
      TrophyType.SFIGATO -> CoralContainer
      TrophyType.SOPRA_LA_MEDIA -> EmeraldContainer
      else -> AmberContainer
    }

  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(14.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerBg),
      ) {
        Text(text = award.emoji, fontSize = 24.sp)
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = award.title,
          style = MaterialTheme.typography.titleMedium,
          color = accentColor,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = award.playerNames.joinToString(" • "),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = award.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Surface(
        color = SlateSurfaceElevated,
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = award.metricText,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
          color = accentColor,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyStatsCard(message: String) {
  Card(
    colors = CardDefaults.cardColors(containerColor = SlateSurface),
    border = BorderStroke(1.dp, OutlineSubtle),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(20.dp),
    )
  }
}
