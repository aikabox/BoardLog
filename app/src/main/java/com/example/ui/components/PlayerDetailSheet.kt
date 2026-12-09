package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PlayerGameBreakdown
import com.example.domain.model.PlayerStats
import com.example.domain.model.TrophyAward
import com.example.domain.model.TrophyType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralRivalry
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PlayerColorPalette
import com.example.ui.theme.SkySlate
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerDetailSheet(
  stat: PlayerStats,
  playerTrophies: List<TrophyAward>,
  onGameClick: (gameId: Long) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val playerColor = PlayerColorPalette.resolvePlayerColor(stat.playerId, stat.colorHex)
  val perfColor =
    if (stat.weightedPerformanceIndex >= 1.0) EmeraldSync
    else MaterialTheme.colorScheme.onSurfaceVariant

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = SlateSurface,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 24.dp)
          .testTag("player_detail_sheet_${stat.playerId}"),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        InitialDot(name = stat.playerName, color = playerColor)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stat.playerName,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${stat.wins}V / ${stat.matchesPlayed}G • ${stat.distinctGamesPlayed} giochi",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("player_detail_close_button")) {
          Icon(Icons.Filled.Close, contentDescription = "Chiudi dettaglio")
        }
      }

      // Trophy Badges (same badges shown on leaderboard + details)
      if (playerTrophies.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Trofei",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            playerTrophies.forEach { award ->
              val accent =
                when (award.type) {
                  TrophyType.SFIGATO -> CoralRivalry
                  TrophyType.SOPRA_LA_MEDIA -> EmeraldSync
                  else -> AmberGold
                }
              val bg =
                when (award.type) {
                  TrophyType.SFIGATO -> CoralContainer
                  TrophyType.SOPRA_LA_MEDIA -> EmeraldContainer
                  else -> AmberContainer
                }
              Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                  Text(text = award.emoji, fontSize = 15.sp)
                  Column {
                    Text(
                      text = award.title,
                      style = MaterialTheme.typography.labelMedium,
                      color = accent,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = award.metricText,
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Summary metrics
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        DetailMetricBox(
          label = "% Vittorie",
          value = String.format(Locale.ITALIAN, "%.1f%%", stat.winRatePercent),
          subValue = "${stat.wins}V / ${stat.matchesPlayed}G",
          accent = AmberGold,
          modifier = Modifier.weight(1f),
        )
        DetailMetricBox(
          label = "Indice Pesato",
          value = String.format(Locale.ITALIAN, "%.2fx", stat.weightedPerformanceIndex),
          subValue =
            String.format(
              Locale.ITALIAN,
              "%.1f / %.1f att.",
              stat.weightedActualWins,
              stat.weightedExpectedWins,
            ),
          accent = perfColor,
          modifier = Modifier.weight(1f),
        )
        DetailMetricBox(
          label = "Serate",
          value = stat.eveningsPlayed.toString(),
          subValue = if (stat.mvpCount > 0) "${stat.mvpCount} MVP" else "0 MVP",
          accent = SkySlate,
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = OutlineSubtle)

      // Games played list (ordered descending by number of matches, showing xV/yG)
      Text(
        text = "Giochi giocati (${stat.gameBreakdown.size})",
        style = MaterialTheme.typography.titleMedium,
      )

      if (stat.gameBreakdown.isEmpty()) {
        Text(
          text = "Nessuna partita registrata per questo giocatore.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          stat.gameBreakdown.forEach { game ->
            PlayerGameRow(
              game = game,
              accentColor = playerColor,
              onClick = { onGameClick(game.gameId) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DetailMetricBox(
  label: String,
  value: String,
  subValue: String,
  accent: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = SlateSurfaceElevated,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, OutlineSubtle),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
        color = accent,
        maxLines = 1,
      )
      Text(
        text = subValue,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PlayerGameRow(
  game: PlayerGameBreakdown,
  accentColor: androidx.compose.ui.graphics.Color,
  onClick: () -> Unit,
) {
  Surface(
    color = SlateSurfaceElevated,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, OutlineSubtle),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .testTag("player_game_row_${game.gameId}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = game.gameName,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text =
            "${game.wins}V/${game.matchesPlayed}G • ${String.format(Locale.ITALIAN, "%.0f%%", game.winRatePercent)}",
          style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
          color = AmberGold,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = "Vedi serate di ${game.gameName}",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
      val ratio = (game.winRatePercent / 100.0).toFloat().coerceIn(0f, 1f)
      Canvas(modifier = Modifier.fillMaxWidth().height(5.dp)) {
        drawRoundRect(
          color = SlateSurface,
          cornerRadius = CornerRadius(5f, 5f),
          size = size,
        )
        if (ratio > 0f) {
          drawRoundRect(
            color = accentColor,
            cornerRadius = CornerRadius(5f, 5f),
            size = Size(width = size.width * ratio, height = size.height),
          )
        }
      }
    }
  }
}
