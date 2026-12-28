package com.example.domain.stats

import com.example.domain.model.EveningSummary
import com.example.domain.model.GameFrequencyStats
import com.example.domain.model.GamePlayerStanding
import com.example.domain.model.GameSummary
import com.example.domain.model.HeadToHeadStats
import com.example.domain.model.MatchDetail
import com.example.domain.model.PlayerGameBreakdown
import com.example.domain.model.PlayerStats
import com.example.domain.model.PlayerSummary
import com.example.domain.model.TrophyAward
import com.example.domain.model.TrophyType
import java.util.Locale
import kotlin.math.abs

object StatsEngine {

  fun computePlayerStats(
    players: List<PlayerSummary>,
    matches: List<MatchDetail>,
    weightedSmoothingK: Int = 0,
  ): List<PlayerStats> {
    if (players.isEmpty()) return emptyList()

    val accMap =
      players.associate { it.id to MutablePlayerAcc(it.id, it.name, it.colorHex) }

    for (match in matches) {
      val n = match.participants.size
      if (n == 0) continue
      val winnersCount = match.participants.count { it.won }
      val expectedPerPlayer = 1.0 / n.toDouble()
      val actualPerWinner = if (winnersCount > 0) 1.0 / winnersCount.toDouble() else 0.0

      for (part in match.participants) {
        val acc = accMap[part.playerId] ?: continue
        acc.matchesPlayed++
        acc.weightedExpected += expectedPerPlayer
        acc.eveningsPlayed.add(match.eveningCode)
        acc.gameIdsByName[match.gameName] = match.gameId
        acc.gameCounts[match.gameName] = (acc.gameCounts[match.gameName] ?: 0) + 1
        if (part.won) {
          acc.wins++
          acc.weightedActual += actualPerWinner
          acc.gameWins[match.gameName] = (acc.gameWins[match.gameName] ?: 0) + 1
        }
      }
    }

    val mvpCountByPlayerName = HashMap<String, Int>()
    computeEvenings(matches).forEach { evening ->
      val mvp = evening.mvpName ?: return@forEach
      mvpCountByPlayerName[mvp] = (mvpCountByPlayerName[mvp] ?: 0) + 1
    }

    return accMap.values
      .map { acc ->
        val winRate =
          if (acc.matchesPlayed > 0) (acc.wins.toDouble() / acc.matchesPlayed) * 100.0 else 0.0
        val smoothing = weightedSmoothingK.coerceAtLeast(0).toDouble()
        val perfIndex =
          if (acc.matchesPlayed > 0 && (acc.weightedExpected + smoothing) > 0.0) {
            (acc.weightedActual + smoothing) / (acc.weightedExpected + smoothing)
          } else {
            0.0
          }
        val gameBreakdown =
          acc.gameCounts.entries
            .map { (gameName, played) ->
              val wins = acc.gameWins[gameName] ?: 0
              val rate = if (played > 0) (wins.toDouble() / played) * 100.0 else 0.0
              PlayerGameBreakdown(
                gameId = acc.gameIdsByName[gameName] ?: 0L,
                gameName = gameName,
                matchesPlayed = played,
                wins = wins,
                winRatePercent = rate,
              )
            }
            .sortedWith(
              compareByDescending<PlayerGameBreakdown> { it.matchesPlayed }
                .thenByDescending { it.wins }
                .thenBy { it.gameName.lowercase(Locale.ROOT) }
            )
        val favGame = gameBreakdown.firstOrNull()?.gameName

        PlayerStats(
          playerId = acc.id,
          playerName = acc.name,
          colorHex = acc.colorHex,
          matchesPlayed = acc.matchesPlayed,
          wins = acc.wins,
          winRatePercent = winRate,
          weightedExpectedWins = acc.weightedExpected,
          weightedActualWins = acc.weightedActual,
          weightedPerformanceIndex = perfIndex,
          favoriteGame = favGame,
          distinctGamesPlayed = acc.gameCounts.size,
          eveningsPlayed = acc.eveningsPlayed.size,
          mvpCount = mvpCountByPlayerName[acc.name] ?: 0,
          gameBreakdown = gameBreakdown,
        )
      }
      .sortedWith(
        compareByDescending<PlayerStats> { it.winRatePercent }
          .thenByDescending { it.weightedPerformanceIndex }
          .thenByDescending { it.matchesPlayed }
          .thenBy { it.playerName.lowercase(Locale.ROOT) }
      )
  }

  fun computeGameFrequency(
    games: List<GameSummary>,
    matches: List<MatchDetail>,
  ): List<GameFrequencyStats> {
    if (games.isEmpty()) return emptyList()
    val totalMatches = matches.size.coerceAtLeast(1)
    val matchesByGame = matches.groupBy { it.gameId }

    return games
      .map { game ->
        val gameMatches = matchesByGame[game.id].orEmpty()
        val count = gameMatches.size
        val share = if (matches.isNotEmpty()) (count.toDouble() / totalMatches) * 100.0 else 0.0
        val avgPlayers =
          if (count > 0) gameMatches.sumOf { it.participants.size }.toDouble() / count else 0.0
        val playerSet = HashSet<Long>()
        val winCounts = HashMap<String, Int>()

        for (m in gameMatches) {
          for (p in m.participants) {
            playerSet.add(p.playerId)
            if (p.won) {
              winCounts[p.playerName] = (winCounts[p.playerName] ?: 0) + 1
            }
          }
        }
        val maxWins = winCounts.values.maxOrNull() ?: 0
        val topWinners =
          if (maxWins > 0) winCounts.filterValues { it == maxWins } else emptyMap()
        val uniqueTopWinner = if (topWinners.size == 1) topWinners.entries.first() else null

        val lastPlayedMatch =
          gameMatches.maxWithOrNull(
            compareBy<MatchDetail> {
                com.example.data.local.CodeFormatter.extractNumericOrder(
                  it.eveningCode,
                  it.numericOrder,
                )
              }
              .thenBy { it.numericOrder }
              .thenBy { it.id }
          )
        val lastEveningOrder =
          lastPlayedMatch?.let {
            com.example.data.local.CodeFormatter.extractNumericOrder(
              it.eveningCode,
              it.numericOrder,
            )
          } ?: -1

        GameFrequencyStats(
          gameId = game.id,
          gameName = game.name,
          matchCount = count,
          sharePercent = share,
          avgPlayers = avgPlayers,
          distinctPlayers = playerSet.size,
          topWinnerName = uniqueTopWinner?.key,
          topWinnerWins = uniqueTopWinner?.value ?: 0,
          lastPlayedEveningCode = lastPlayedMatch?.eveningCode,
          lastPlayedEveningOrder = lastEveningOrder,
          lastPlayedMatchOrder = lastPlayedMatch?.numericOrder ?: -1,
        )
      }
      .sortedWith(
        compareByDescending<GameFrequencyStats> { it.matchCount }
          .thenBy { it.gameName.lowercase(Locale.ROOT) }
      )
  }

  fun computeGameStandings(
    gameId: Long,
    matches: List<MatchDetail>,
    players: List<PlayerSummary>,
  ): List<GamePlayerStanding> {
    val gameMatches = matches.filter { it.gameId == gameId }
    if (gameMatches.isEmpty()) return emptyList()

    val colorsById = players.associate { it.id to it.colorHex }
    val namesById = HashMap<Long, String>()
    val playedById = HashMap<Long, Int>()
    val winsById = HashMap<Long, Int>()

    for (m in gameMatches) {
      for (p in m.participants) {
        namesById[p.playerId] = p.playerName
        playedById[p.playerId] = (playedById[p.playerId] ?: 0) + 1
        if (p.won) {
          winsById[p.playerId] = (winsById[p.playerId] ?: 0) + 1
        }
      }
    }

    return playedById.keys
      .map { id ->
        val played = playedById[id] ?: 0
        val wins = winsById[id] ?: 0
        val rate = if (played > 0) (wins.toDouble() / played.toDouble()) * 100.0 else 0.0
        GamePlayerStanding(
          playerId = id,
          playerName = namesById[id].orEmpty(),
          colorHex = colorsById[id],
          wins = wins,
          matchesPlayed = played,
          winRatePercent = rate,
        )
      }
      .sortedWith(
        compareByDescending<GamePlayerStanding> { it.wins }
          .thenByDescending { it.winRatePercent }
          .thenByDescending { it.matchesPlayed }
          .thenBy { it.playerName.lowercase(Locale.ROOT) }
      )
  }

  fun computeDustyShelfGames(gameStats: List<GameFrequencyStats>, limit: Int = 5): List<GameFrequencyStats> {
    if (gameStats.isEmpty()) return emptyList()
    return gameStats
      .sortedWith(
        compareBy<GameFrequencyStats> { it.matchCount }
          .thenBy { it.lastPlayedEveningOrder }
          .thenBy { it.lastPlayedMatchOrder }
          .thenBy { it.gameName.lowercase(Locale.ROOT) }
      )
      .take(limit)
  }

  fun computeEvenings(matches: List<MatchDetail>): List<EveningSummary> {
    if (matches.isEmpty()) return emptyList()
    return matches
      .groupBy { it.eveningCode }
      .map { (code, eveningMatches) ->
        val sortedMatches =
          eveningMatches.sortedWith(
            compareByDescending<MatchDetail> { it.numericOrder }.thenByDescending { it.id }
          )
        val numericOrder = sortedMatches.maxOfOrNull { it.numericOrder } ?: 0
        val winsByPlayer = HashMap<String, Int>()
        val uniqueGames = HashSet<Long>()
        val uniquePlayers = HashSet<Long>()

        for (m in sortedMatches) {
          uniqueGames.add(m.gameId)
          for (p in m.participants) {
            uniquePlayers.add(p.playerId)
            if (p.won) {
              winsByPlayer[p.playerName] = (winsByPlayer[p.playerName] ?: 0) + 1
            }
          }
        }

        val maxWins = winsByPlayer.values.maxOrNull() ?: 0
        val topWinners =
          if (sortedMatches.size >= 2 && maxWins > 0) {
            winsByPlayer.filterValues { it == maxWins }
          } else {
            emptyMap()
          }
        val uniqueMvp = if (topWinners.size == 1) topWinners.entries.first() else null

        EveningSummary(
          code = code,
          numericOrder = numericOrder,
          matches = sortedMatches,
          mvpName = uniqueMvp?.key,
          mvpWins = uniqueMvp?.value ?: 0,
          uniqueGamesCount = uniqueGames.size,
          uniquePlayersCount = uniquePlayers.size,
        )
      }
      .sortedWith(
        compareByDescending<EveningSummary> {
          com.example.data.local.CodeFormatter.extractNumericOrder(it.code, it.numericOrder)
        }.thenByDescending { it.code }
      )
  }

  fun matchMatchesFilter(
    match: MatchDetail,
    gameId: Long?,
    playerIds: Set<Long>,
  ): Boolean {
    if (gameId != null && match.gameId != gameId) return false
    if (playerIds.isNotEmpty()) {
      val participantIds = match.participants.mapTo(HashSet(match.participants.size)) { it.playerId }
      if (!participantIds.containsAll(playerIds)) return false
    }
    return true
  }

  fun filterEvenings(
    evenings: List<EveningSummary>,
    gameId: Long?,
    playerIds: Set<Long>,
  ): List<EveningSummary> {
    if (gameId == null && playerIds.isEmpty()) return evenings
    return evenings.filter { evening ->
      evening.matches.any { matchMatchesFilter(it, gameId, playerIds) }
    }
  }

  fun computeHeadToHead(
    playerA: PlayerSummary,
    playerB: PlayerSummary,
    matches: List<MatchDetail>,
  ): HeadToHeadStats {
    var shared = 0
    var winsA = 0
    var winsB = 0
    var coWins = 0
    var otherWins = 0
    val commonGames = HashMap<String, Int>()

    for (m in matches) {
      val partA = m.participants.firstOrNull { it.playerId == playerA.id }
      val partB = m.participants.firstOrNull { it.playerId == playerB.id }
      if (partA != null && partB != null) {
        shared++
        commonGames[m.gameName] = (commonGames[m.gameName] ?: 0) + 1
        when {
          partA.won && partB.won -> coWins++
          partA.won -> winsA++
          partB.won -> winsB++
          else -> otherWins++
        }
      }
    }

    val sortedGames =
      commonGames.entries
        .sortedWith(
          compareByDescending<Map.Entry<String, Int>> { it.value }
            .thenBy { it.key.lowercase(Locale.ROOT) }
        )
        .map { it.key to it.value }

    return HeadToHeadStats(
      playerA = playerA,
      playerB = playerB,
      sharedMatches = shared,
      winsA = winsA,
      winsB = winsB,
      coWins = coWins,
      otherPlayerWins = otherWins,
      commonGames = sortedGames,
    )
  }

  fun computeTrophies(
    playerStats: List<PlayerStats>,
    matches: List<MatchDetail>,
    minMatchesThreshold: Int,
  ): List<TrophyAward> {
    val activePlayers = playerStats.filter { it.matchesPlayed > 0 }
    if (activePlayers.isEmpty()) return emptyList()

    val trophies = mutableListOf<TrophyAward>()

    val eligible =
      activePlayers.filter { it.matchesPlayed >= minMatchesThreshold }.ifEmpty { activePlayers }

    // 1. Cecchino (highest winRatePercent)
    val maxWinRate = eligible.maxOf { it.winRatePercent }
    val cecchini = eligible.filter { abs(it.winRatePercent - maxWinRate) < 0.05 }
    val cecchinoIds =
      if (cecchini.isNotEmpty() && maxWinRate > 0.0) {
        trophies.add(
          TrophyAward(
            type = TrophyType.CECCHINO,
            emoji = "🎯",
            title = "Cecchino",
            subtitle = "Percentuale di vittorie più alta del tavolo",
            playerNames = cecchini.map { it.playerName },
            metricText = String.format(Locale.ITALIAN, "%.1f%% vittorie", maxWinRate),
          )
        )
        cecchini.map { it.playerId }.toSet()
      } else {
        emptySet()
      }

    // 2. Sfigato (lowest winRatePercent, only if >= 2 eligible players and distinct from max)
    if (eligible.size >= 2) {
      val minWinRate = eligible.minOf { it.winRatePercent }
      if (maxWinRate - minWinRate >= 0.1) {
        val sfigati = eligible.filter { abs(it.winRatePercent - minWinRate) < 0.05 }
        trophies.add(
          TrophyAward(
            type = TrophyType.SFIGATO,
            emoji = "🪦",
            title = "Sfigato",
            subtitle = "Serve un nuovo set di dadi al più presto",
            playerNames = sfigati.map { it.playerName },
            metricText = String.format(Locale.ITALIAN, "%.1f%% vittorie", minWinRate),
          )
        )
      }
    }

    // 3. Sempre al Tavolo (supports multiple tied players!)
    val maxMatches = activePlayers.maxOf { it.matchesPlayed }
    val sempreAlTavolo = activePlayers.filter { it.matchesPlayed == maxMatches }
    trophies.add(
      TrophyAward(
        type = TrophyType.SEMPRE_AL_TAVOLO,
        emoji = "🦉",
        title = "Sempre al Tavolo",
        subtitle = "Maggior numero di partite disputate",
        playerNames = sempreAlTavolo.map { it.playerName },
        metricText = "$maxMatches partite",
      )
    )

    // 4. Sopra la Media (highest weighted performance index, only if distinct from Cecchino)
    val maxPerf = eligible.maxOf { it.weightedPerformanceIndex }
    if (maxPerf > 0.0) {
      val topPerfPlayers = eligible.filter { abs(it.weightedPerformanceIndex - maxPerf) < 0.01 }
      val distinctFromCecchino = topPerfPlayers.filter { it.playerId !in cecchinoIds }
      if (distinctFromCecchino.isNotEmpty()) {
        trophies.add(
          TrophyAward(
            type = TrophyType.SOPRA_LA_MEDIA,
            emoji = "⚖️",
            title = "Sopra la Media",
            subtitle = "Miglior rendimento pesato sul numero di giocatori",
            playerNames = distinctFromCecchino.map { it.playerName },
            metricText = String.format(Locale.ITALIAN, "%.2fx vs atteso", maxPerf),
          )
        )
      }
    }

    // 5. MVP (player who won the most evening MVP awards)
    val mvpCounts = HashMap<String, Int>()
    computeEvenings(matches).forEach { evening ->
      val mvp = evening.mvpName ?: return@forEach
      mvpCounts[mvp] = (mvpCounts[mvp] ?: 0) + 1
    }
    val maxMvpCount = mvpCounts.values.maxOrNull() ?: 0
    if (maxMvpCount > 0) {
      val topMvps =
        mvpCounts.entries
          .filter { it.value == maxMvpCount }
          .map { it.key }
          .sortedBy { it.lowercase(Locale.ROOT) }
      trophies.add(
        TrophyAward(
          type = TrophyType.MVP,
          emoji = "👑",
          title = "MVP",
          subtitle = "Più volte miglior giocatore della serata",
          playerNames = topMvps,
          metricText = if (maxMvpCount == 1) "1 serata MVP" else "$maxMvpCount serate MVP",
        )
      )
    }

    // 6. Game Dominance (Capra icon 🐐 + game name, NO "GOAT" word!)
    val playerOverallMap = activePlayers.associateBy { it.playerId }
    val gameAwards = mutableListOf<Pair<Double, TrophyAward>>()
    val matchesByGame = matches.groupBy { it.gameName }

    for ((gameName, gameMatches) in matchesByGame) {
      if (gameMatches.size < 3) continue
      val totalParticipations = gameMatches.sumOf { it.participants.size }
      val totalWinsInGame = gameMatches.sumOf { m -> m.participants.count { it.won } }
      if (totalParticipations == 0) continue
      val gameAvgWinRate = (totalWinsInGame.toDouble() / totalParticipations) * 100.0

      val playedByPlayer = HashMap<Long, Int>()
      val wonByPlayer = HashMap<Long, Int>()
      val namesById = HashMap<Long, String>()

      for (m in gameMatches) {
        for (p in m.participants) {
          namesById[p.playerId] = p.playerName
          playedByPlayer[p.playerId] = (playedByPlayer[p.playerId] ?: 0) + 1
          if (p.won) {
            wonByPlayer[p.playerId] = (wonByPlayer[p.playerId] ?: 0) + 1
          }
        }
      }

      val candidates = mutableListOf<GameGoatCandidate>()
      for ((playerId, played) in playedByPlayer) {
        if (played < 2) continue
        val wins = wonByPlayer[playerId] ?: 0
        if (wins < 2) continue
        val gameWinRate = (wins.toDouble() / played) * 100.0
        val overallRate = playerOverallMap[playerId]?.winRatePercent ?: 0.0
        val imbalanceAboveGame = gameWinRate - gameAvgWinRate
        val imbalanceAboveSelf = gameWinRate - overallRate

        if (gameWinRate >= 50.0 && imbalanceAboveGame >= 15.0 && (imbalanceAboveSelf >= 8.0 || gameWinRate >= 66.0)) {
          candidates.add(GameGoatCandidate(namesById[playerId].orEmpty(), gameWinRate, wins, played))
        }
      }

      if (candidates.isNotEmpty()) {
        val topRate = candidates.maxOf { it.winRate }
        val winners = candidates.filter { abs(it.winRate - topRate) < 0.05 }
        val primary = winners.maxBy { it.played }
        val score = topRate + (primary.played * 3.0)
        gameAwards.add(
          score to
            TrophyAward(
              type = TrophyType.GAME_GOAT,
              emoji = "🐐",
              title = gameName,
              subtitle = "Dominio assoluto su questo titolo",
              playerNames = winners.map { it.playerName },
              metricText =
                String.format(
                  Locale.ITALIAN,
                  "%.0f%% (%d/%d partite)",
                  topRate,
                  primary.wins,
                  primary.played,
                ),
            )
        )
      }
    }

    gameAwards
      .sortedByDescending { it.first }
      .take(4)
      .forEach { trophies.add(it.second) }

    return trophies
  }

  private data class GameGoatCandidate(
    val playerName: String,
    val winRate: Double,
    val wins: Int,
    val played: Int,
  )

  private class MutablePlayerAcc(val id: Long, val name: String, val colorHex: String?) {
    var matchesPlayed = 0
    var wins = 0
    var weightedExpected = 0.0
    var weightedActual = 0.0
    val eveningsPlayed = HashSet<String>()
    val gameIdsByName = HashMap<String, Long>()
    val gameCounts = HashMap<String, Int>()
    val gameWins = HashMap<String, Int>()
  }
}
