package com.example.data.local

import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerSummary
import java.security.MessageDigest
import java.util.Locale

object SyncFingerprint {

  fun compute(
    matches: List<MatchDetail>,
    players: List<PlayerSummary>,
  ): String {
    val sb = StringBuilder()

    val sortedPlayers =
      players.map { it.name.trim() }.sortedBy { it.lowercase(Locale.ROOT) }
    for (p in sortedPlayers) {
      sb.append("PL|").append(p).append('\n')
    }

    val sortedMatches =
      matches.sortedWith(
        compareBy<MatchDetail> { it.numericOrder }
          .thenBy { it.matchCode }
      )
    for (m in sortedMatches) {
      sb.append("M|")
        .append(m.matchCode.trim())
        .append('|')
        .append(m.eveningCode.trim())
        .append('|')
        .append(m.gameName.trim())
        .append('|')
        .append(m.notes?.trim().orEmpty())
        .append('\n')
      val sortedParticipants =
        m.participants.sortedBy { it.playerName.trim().lowercase(Locale.ROOT) }
      for (part in sortedParticipants) {
        sb.append("P|")
          .append(part.playerName.trim())
          .append('|')
          .append(if (part.won) '1' else '0')
          .append('\n')
      }
    }

    val digest =
      MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { b -> "%02x".format(b) }
  }
}
