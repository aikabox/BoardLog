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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.EveningSummary
import com.example.domain.model.MatchDetail
import com.example.ui.components.CodeBadge
import com.example.ui.components.MatchCard
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldSync
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SlateSurface

@Composable
fun EveningsScreen(
  evenings: List<EveningSummary>,
  onEditMatch: (MatchDetail) -> Unit,
  modifier: Modifier = Modifier,
) {
  val expandedState = remember { mutableStateMapOf<String, Boolean>() }

  LazyColumn(
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxSize().testTag("evenings_screen"),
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
    } else {
      items(evenings, key = { it.code }) { evening ->
        val isExpanded = expandedState[evening.code] ?: (evenings.firstOrNull()?.code == evening.code)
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

              Icon(
                imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (isExpanded) "Comprimi" else "Espandi",
                tint = AmberGold,
              )
            }

            AnimatedVisibility(visible = isExpanded) {
              Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
              ) {
                evening.matches.forEach { match ->
                  MatchCard(match = match, onClick = { onEditMatch(match) })
                }
              }
            }
          }
        }
      }
    }
  }
}
