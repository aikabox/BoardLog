package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerStats
import com.example.ui.components.MatchCard
import com.example.ui.components.StatMiniCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SkySlate
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.viewmodel.BoardLogUiState
import java.util.Locale

@Composable
fun DashboardScreen(
  uiState: BoardLogUiState,
  onEditMatch: (MatchDetail) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxSize().testTag("dashboard_screen"),
  ) {
    // 2x2 KPI Summary
    item {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        StatMiniCard(
          label = "Partite giocate",
          value = uiState.matches.size.toString(),
          accent = AmberGold,
          modifier = Modifier.weight(1f),
        )
        StatMiniCard(
          label = "Serate registrate",
          value = uiState.evenings.size.toString(),
          accent = EmeraldSync,
          modifier = Modifier.weight(1f),
        )
      }
    }

    item {
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        StatMiniCard(
          label = "Giochi in catalogo",
          value = uiState.games.size.toString(),
          accent = SkySlate,
          modifier = Modifier.weight(1f),
        )
        StatMiniCard(
          label = "Giocatori attivi",
          value = uiState.players.size.toString(),
          accent = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Highlight leader card
    val topPlayer: PlayerStats? = uiState.playerStats.firstOrNull { it.matchesPlayed > 0 }
    if (topPlayer != null) {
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
              Text(
                text = "Miglior % Vittorie attuale",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = topPlayer.playerName,
                style = MaterialTheme.typography.titleLarge,
                color = AmberGold,
              )
              Text(
                text =
                  "${topPlayer.wins} vittorie su ${topPlayer.matchesPlayed} partite • Indice ${String.format(Locale.ITALIAN, "%.2fx", topPlayer.weightedPerformanceIndex)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = String.format(Locale.ITALIAN, "%.1f%%", topPlayer.winRatePercent),
              style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
              color = AmberGold,
            )
          }
        }
      }
    }

    // Top Games Bar Chart (Canvas)
    val playedGames: List<GameFrequencyStats> = uiState.gameStats.filter { it.matchCount > 0 }.take(5)
    if (playedGames.isNotEmpty()) {
      item {
        val maxCount = playedGames.maxOf { it.matchCount }.coerceAtLeast(1)
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Giochi più frequenti",
              style = MaterialTheme.typography.titleMedium,
            )
            playedGames.forEach { game ->
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  horizontalArrangement = Arrangement.SpaceBetween,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = game.gameName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      "${game.matchCount} (${String.format(Locale.ITALIAN, "%.0f%%", game.sharePercent)})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = AmberGold,
                  )
                }
                val ratio = (game.matchCount.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
                  drawRoundRect(
                    color = SlateSurfaceElevated,
                    cornerRadius = CornerRadius(8f, 8f),
                    size = size,
                  )
                  drawRoundRect(
                    color = AmberGold,
                    cornerRadius = CornerRadius(8f, 8f),
                    size = Size(width = size.width * ratio, height = size.height),
                  )
                }
              }
            }
          }
        }
      }
    }

    item {
      Text(
        text = if (uiState.matches.isEmpty()) "Nessuna partita ancora" else "Partite nel registro",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 4.dp),
      )
    }

    if (uiState.matches.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = SlateSurface),
          border = BorderStroke(1.dp, OutlineSubtle),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(20.dp)) {
            Text(
              text = "Il tavolo è pronto!",
              style = MaterialTheme.typography.titleMedium,
              color = AmberGold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "Premi '+ Nuova Partita' qui sotto per registrare la prima sessione, oppure importa un file .xlsx dalle Impostazioni.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(uiState.matches.take(25), key = { it.id }) { match ->
        MatchCard(match = match, onClick = { onEditMatch(match) })
      }
    }
  }
}
