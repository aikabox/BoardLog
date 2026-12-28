package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.GamePlayerStanding
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerSummary
import com.example.domain.stats.StatsEngine
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PlayerColorPalette
import com.example.ui.theme.SkySlate
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameDetailSheet(
  game: GameFrequencyStats,
  matches: List<MatchDetail>,
  players: List<PlayerSummary>,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val standings =
    remember(game.gameId, matches, players) {
      StatsEngine.computeGameStandings(game.gameId, matches, players)
    }
  val maxWins = (standings.maxOfOrNull { it.wins } ?: 0).coerceAtLeast(1)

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
          .testTag("game_detail_sheet"),
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = game.gameName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (game.matchCount == 1) "1 partita registrata"
              else "${game.matchCount} partite registrate",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("game_detail_close_button"),
        ) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = "Chiudi")
        }
      }

      // Quick metrics
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        GameMetricBox(
          label = "Partite",
          value = game.matchCount.toString(),
          subValue = String.format(Locale.ITALIAN, "%.0f%% del tot.", game.sharePercent),
          accent = AmberGold,
          modifier = Modifier.weight(1f),
        )
        GameMetricBox(
          label = "Media gioc.",
          value = String.format(Locale.ITALIAN, "%.1f", game.avgPlayers),
          subValue = "${game.distinctPlayers} unici",
          accent = SkySlate,
          modifier = Modifier.weight(1f),
        )
        GameMetricBox(
          label = "Ultima",
          value = game.lastPlayedEveningCode ?: "—",
          subValue = game.topWinnerName?.let { "Top: $it" } ?: "Nessun leader",
          accent = EmeraldSync,
          modifier = Modifier.weight(1f),
        )
      }

      HorizontalDivider(color = OutlineSubtle)

      Text(
        text = "Classifica vittorie",
        style = MaterialTheme.typography.titleMedium,
      )

      if (standings.isEmpty()) {
        Text(
          text = "Nessuna partita registrata per questo gioco.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          standings.forEach { standing ->
            GameStandingBarRow(standing = standing, maxWins = maxWins)
          }
        }
      }
    }
  }
}

@Composable
private fun GameMetricBox(
  label: String,
  value: String,
  subValue: String,
  accent: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = SlateSurfaceElevated,
    shape = RoundedCornerShape(12.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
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
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subValue,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun GameStandingBarRow(
  standing: GamePlayerStanding,
  maxWins: Int,
) {
  val playerColor = PlayerColorPalette.resolvePlayerColor(standing.playerId, standing.colorHex)
  val ratio =
    if (standing.wins > 0) (standing.wins.toFloat() / maxWins.toFloat()).coerceIn(0.05f, 1f)
    else 0f

  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f),
      ) {
        InitialDot(name = standing.playerName, color = playerColor)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = standing.playerName,
          style = MaterialTheme.typography.bodyMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "${standing.wins}V / ${standing.matchesPlayed}G",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = if (standing.wins > 0) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
      drawRoundRect(
        color = SlateSurfaceElevated,
        cornerRadius = CornerRadius(8f, 8f),
        size = size,
      )
      if (ratio > 0f) {
        drawRoundRect(
          color = playerColor,
          cornerRadius = CornerRadius(8f, 8f),
          size = Size(width = size.width * ratio, height = size.height),
        )
      }
    }
  }
}
