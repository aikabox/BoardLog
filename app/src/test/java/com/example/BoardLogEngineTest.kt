package com.example

import com.example.data.excel.XlsxEngine
import com.example.data.local.CodeFormatter
import com.example.data.local.CodeRenumberEngine
import com.example.data.local.MatchOrderingSnapshot
import com.example.data.local.MatchTargetEvening
import com.example.data.local.MoveEveningTarget
import com.example.data.local.SyncFingerprint
import com.example.data.update.AppUpdateParser
import com.example.domain.model.ExcelParseResult
import com.example.domain.model.ExcelRowRecord
import com.example.domain.model.GameSummary
import com.example.domain.model.MatchDetail
import com.example.domain.model.MatchParticipantDetail
import com.example.domain.model.PlayerSummary
import com.example.domain.model.TrophyType
import com.example.domain.stats.StatsEngine
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardLogEngineTest {

  @Test
  fun `xlsx roundtrip preserves 6 columns including Note`() {
    val rows =
      listOf(
        ExcelRowRecord("P0001", "S001", "Clack", "Mario", false, "Partita veloce & divertente"),
        ExcelRowRecord("P0001", "S001", "Clack", "Luca", true, "Partita veloce & divertente"),
        ExcelRowRecord("P0001", "S001", "Clack", "Anna", false, "Partita veloce & divertente"),
        ExcelRowRecord("P0002", "S001", "Agricola", "Mario", true, null),
        ExcelRowRecord("P0002", "S001", "Agricola", "Luca", false, null),
        ExcelRowRecord("P0002", "S001", "Agricola", "Anna", false, null),
      )

    val out = ByteArrayOutputStream()
    XlsxEngine.write(out, rows)

    val parsed = XlsxEngine.parse(ByteArrayInputStream(out.toByteArray()), "test.xlsx")
    assertTrue(parsed is ExcelParseResult.Success)
    val preview = (parsed as ExcelParseResult.Success).preview

    assertEquals(2, preview.matches.size)
    assertEquals(1, preview.uniqueEvenings)
    assertEquals(2, preview.uniqueGames)
    assertEquals(3, preview.uniquePlayers)
    assertEquals(1, preview.notesCount)

    val p1 = preview.matches.first { it.matchCode == "P0001" }
    assertEquals("Clack", p1.gameName)
    assertEquals("Partita veloce & divertente", p1.note)
    assertTrue(p1.entries.first { it.playerName == "Luca" }.won)
    assertFalse(p1.entries.first { it.playerName == "Mario" }.won)

    val p2 = preview.matches.first { it.matchCode == "P0002" }
    assertEquals(null, p2.note)
    assertTrue(p2.entries.first { it.playerName == "Mario" }.won)
  }

  @Test
  fun `stats engine computes winRatePercent weightedIndex dustyShelf and playful trophies`() {
    val mario = PlayerSummary(1, "Mario")
    val luca = PlayerSummary(2, "Luca")
    val anna = PlayerSummary(3, "Anna")
    val sara = PlayerSummary(4, "Sara")

    val agricola = GameSummary(1, "Agricola")
    val clack = GameSummary(2, "Clack")
    val catan = GameSummary(3, "Catan")

    val matches =
      listOf(
        // Mario dominates Agricola (3/3 wins)
        MatchDetail(1, "P0001", "S001", 1, "Agricola", null, 1,
          listOf(MatchParticipantDetail(1, "Mario", true), MatchParticipantDetail(2, "Luca", false), MatchParticipantDetail(3, "Anna", false))),
        MatchDetail(2, "P0002", "S001", 1, "Agricola", null, 2,
          listOf(MatchParticipantDetail(1, "Mario", true), MatchParticipantDetail(2, "Luca", false), MatchParticipantDetail(3, "Anna", false), MatchParticipantDetail(4, "Sara", false))),
        MatchDetail(3, "P0003", "S002", 1, "Agricola", null, 3,
          listOf(MatchParticipantDetail(1, "Mario", true), MatchParticipantDetail(2, "Luca", false), MatchParticipantDetail(3, "Anna", false))),
        // Clack played twice: Luca wins 1, Anna wins 1
        MatchDetail(4, "P0004", "S002", 2, "Clack", null, 4,
          listOf(MatchParticipantDetail(1, "Mario", false), MatchParticipantDetail(2, "Luca", true), MatchParticipantDetail(3, "Anna", false))),
        MatchDetail(5, "P0005", "S003", 2, "Clack", null, 5,
          listOf(MatchParticipantDetail(2, "Luca", false), MatchParticipantDetail(3, "Anna", true), MatchParticipantDetail(4, "Sara", false))),
        // Catan played once: Sara wins
        MatchDetail(6, "P0006", "S003", 3, "Catan", null, 6,
          listOf(MatchParticipantDetail(1, "Mario", false), MatchParticipantDetail(4, "Sara", true))),
      )

    val players = listOf(mario, luca, anna, sara)
    val games = listOf(agricola, clack, catan)

    val playerStats = StatsEngine.computePlayerStats(players, matches)
    val marioStats = playerStats.first { it.playerName == "Mario" }
    val lucaStats = playerStats.first { it.playerName == "Luca" }
    val annaStats = playerStats.first { it.playerName == "Anna" }

    // Mario: 3 wins out of 5 matches = 60%, Agricola (3/3) before Clack (0/1) and Catan (0/1)
    assertEquals(5, marioStats.matchesPlayed)
    assertEquals(3, marioStats.wins)
    assertEquals(60.0, marioStats.winRatePercent, 0.01)
    assertEquals(3, marioStats.eveningsPlayed)
    assertEquals(1, marioStats.mvpCount)
    assertEquals(3, marioStats.gameBreakdown.size)
    assertEquals("Agricola", marioStats.gameBreakdown[0].gameName)
    assertEquals(3, marioStats.gameBreakdown[0].wins)
    assertEquals(3, marioStats.gameBreakdown[0].matchesPlayed)
    assertEquals(1, marioStats.gameBreakdown[1].matchesPlayed)
    assertEquals(1, marioStats.gameBreakdown[2].matchesPlayed)

    // Sempre al Tavolo should tie Mario, Luca, Anna (all 5 matches)
    val trophies = StatsEngine.computeTrophies(playerStats, matches, minMatchesThreshold = 3)
    val sempre = trophies.first { it.type == TrophyType.SEMPRE_AL_TAVOLO }
    assertEquals(listOf("Mario", "Anna", "Luca").sorted(), sempre.playerNames.sorted())

    // Game dominance trophy has goat emoji and game name WITHOUT the word GOAT
    val goatAward = trophies.firstOrNull { it.type == TrophyType.GAME_GOAT }
    assertTrue(goatAward != null)
    assertEquals("🐐", goatAward!!.emoji)
    assertEquals("Agricola", goatAward.title)
    assertFalse(goatAward.title.contains("GOAT", ignoreCase = true))
    assertEquals(listOf("Mario"), goatAward.playerNames)

    // Dusty shelf highlights Catan (1 match) first
    val gameFreq = StatsEngine.computeGameFrequency(games, matches)
    val dusty = StatsEngine.computeDustyShelfGames(gameFreq, limit = 2)
    assertEquals("Catan", dusty.first().gameName)

    // Head-to-head Mario vs Luca
    val h2h = StatsEngine.computeHeadToHead(mario, luca, matches)
    assertEquals(4, h2h.sharedMatches)
    assertEquals(3, h2h.winsA)
    assertEquals(1, h2h.winsB)

    // Mario is both Cecchino and top weighted index -> Sopra la Media must not be awarded
    assertFalse(trophies.any { it.type == TrophyType.SOPRA_LA_MEDIA })

    // Evenings: S001 has unique MVP Mario (2 wins); S002 and S003 are tied at 1 win each -> null MVP
    val evenings = StatsEngine.computeEvenings(matches)
    val s001 = evenings.first { it.code == "S001" }
    val s002 = evenings.first { it.code == "S002" }
    val s003 = evenings.first { it.code == "S003" }
    assertEquals("Mario", s001.mvpName)
    assertEquals(2, s001.mvpWins)
    assertEquals(null, s002.mvpName)
    assertEquals(null, s003.mvpName)

    // MVP Trophy awarded to Mario (1 evening MVP), and Esploratore trophy removed
    val mvpAward = trophies.firstOrNull { it.type == TrophyType.MVP }
    assertTrue(mvpAward != null)
    assertEquals("👑", mvpAward!!.emoji)
    assertEquals(listOf("Mario"), mvpAward.playerNames)
    assertEquals("1 serata MVP", mvpAward.metricText)
    assertFalse(trophies.any { it.title == "Esploratore" })
  }

  @Test
  fun `sopra la media is awarded when weighted leader differs from cecchino`() {
    val pA = PlayerSummary(1, "Alice")
    val pB = PlayerSummary(2, "Bruno")
    val pC = PlayerSummary(3, "Carla")
    val pD = PlayerSummary(4, "Dario")
    val pE = PlayerSummary(5, "Elena")
    val pF = PlayerSummary(6, "Franco")
    val players = listOf(pA, pB, pC, pD, pE, pF)

    // Alice wins 2 of 4 two-player games (50% winRate, 1.00x weighted)
    // Bruno wins 2 of 5 five-player games (40% winRate, 2.00x weighted)
    val matches =
      listOf(
        MatchDetail(1, "P1", "S1", 1, "Scacchi", null, 1,
          listOf(MatchParticipantDetail(1, "Alice", true), MatchParticipantDetail(3, "Carla", false))),
        MatchDetail(2, "P2", "S1", 1, "Scacchi", null, 2,
          listOf(MatchParticipantDetail(1, "Alice", true), MatchParticipantDetail(4, "Dario", false))),
        MatchDetail(3, "P3", "S2", 1, "Scacchi", null, 3,
          listOf(MatchParticipantDetail(1, "Alice", false), MatchParticipantDetail(3, "Carla", true))),
        MatchDetail(4, "P4", "S2", 1, "Scacchi", null, 4,
          listOf(MatchParticipantDetail(1, "Alice", false), MatchParticipantDetail(4, "Dario", true))),
        MatchDetail(5, "P5", "S3", 2, "Catan", null, 5,
          listOf(MatchParticipantDetail(2, "Bruno", true), MatchParticipantDetail(3, "Carla", false), MatchParticipantDetail(4, "Dario", false), MatchParticipantDetail(5, "Elena", false), MatchParticipantDetail(6, "Franco", false))),
        MatchDetail(6, "P6", "S3", 2, "Catan", null, 6,
          listOf(MatchParticipantDetail(2, "Bruno", true), MatchParticipantDetail(3, "Carla", false), MatchParticipantDetail(4, "Dario", false), MatchParticipantDetail(5, "Elena", false), MatchParticipantDetail(6, "Franco", false))),
        MatchDetail(7, "P7", "S4", 2, "Catan", null, 7,
          listOf(MatchParticipantDetail(2, "Bruno", false), MatchParticipantDetail(3, "Carla", true), MatchParticipantDetail(4, "Dario", false), MatchParticipantDetail(5, "Elena", false), MatchParticipantDetail(6, "Franco", false))),
        MatchDetail(8, "P8", "S4", 2, "Catan", null, 8,
          listOf(MatchParticipantDetail(2, "Bruno", false), MatchParticipantDetail(3, "Carla", false), MatchParticipantDetail(4, "Dario", true), MatchParticipantDetail(5, "Elena", false), MatchParticipantDetail(6, "Franco", false))),
        MatchDetail(9, "P9", "S4", 2, "Catan", null, 9,
          listOf(MatchParticipantDetail(2, "Bruno", false), MatchParticipantDetail(3, "Carla", false), MatchParticipantDetail(4, "Dario", false), MatchParticipantDetail(5, "Elena", true), MatchParticipantDetail(6, "Franco", false))),
      )

    val stats = StatsEngine.computePlayerStats(players, matches)
    val trophies = StatsEngine.computeTrophies(stats, matches, minMatchesThreshold = 3)
    val cecchino = trophies.first { it.type == TrophyType.CECCHINO }
    val sopra = trophies.firstOrNull { it.type == TrophyType.SOPRA_LA_MEDIA }

    assertEquals(listOf("Alice"), cecchino.playerNames)
    assertTrue(sopra != null)
    assertEquals(listOf("Bruno"), sopra!!.playerNames)

    // Regression: Bruno has 2 wins in 5 Catan matches, check 2/3 exact integer formatting on a 3-match game
    val catan3 =
      listOf(
        MatchDetail(1, "P1", "S1", 1, "Azul", null, 1,
          listOf(MatchParticipantDetail(1, "Alice", true), MatchParticipantDetail(2, "Bruno", false), MatchParticipantDetail(3, "Carla", false))),
        MatchDetail(2, "P2", "S1", 1, "Azul", null, 2,
          listOf(MatchParticipantDetail(1, "Alice", true), MatchParticipantDetail(2, "Bruno", false), MatchParticipantDetail(3, "Carla", false), MatchParticipantDetail(4, "Dario", false))),
        MatchDetail(3, "P3", "S2", 1, "Azul", null, 3,
          listOf(MatchParticipantDetail(1, "Alice", false), MatchParticipantDetail(2, "Bruno", true), MatchParticipantDetail(3, "Carla", false))),
      )
    val azulStats = StatsEngine.computePlayerStats(listOf(pA, pB, pC, pD), catan3)
    val azulTrophies = StatsEngine.computeTrophies(azulStats, catan3, minMatchesThreshold = 2)
    val azulGoat = azulTrophies.first { it.type == TrophyType.GAME_GOAT }
    assertEquals("67% (2/3 partite)", azulGoat.metricText)
  }

  @Test
  fun `code formatter increments max id regardless of row order`() {
    assertEquals("P0015", CodeFormatter.nextCode(listOf("P0014", "P0002", "P0009"), "P", 4))
    assertEquals("S004", CodeFormatter.nextCode(listOf("S003", "S001"), "S", 3))
  }

  @Test
  fun `github release parser selects apk asset and compares versions accurately`() {
    val json =
      """
      {
        "tag_name": "v1.2.0",
        "name": "BoardLog v1.2.0 (build 3)",
        "draft": false,
        "prerelease": false,
        "body": "Nuova sezione aggiornamenti.",
        "assets": [
          {
            "name": "source-notes.txt",
            "size": 120,
            "browser_download_url": "https://example.com/notes.txt"
          },
          {
            "name": "BoardLog-v1.2.0.apk",
            "size": 4812345,
            "browser_download_url": "https://github.com/aikabox/BoardLog/releases/download/v1.2.0/BoardLog-v1.2.0.apk"
          }
        ]
      }
      """.trimIndent()

    val release = AppUpdateParser.parseLatestReleaseJson(json)
    assertTrue(release != null)
    assertEquals("1.2.0", release!!.versionName)
    assertEquals(3, release.buildNumber)
    assertEquals("BoardLog-v1.2.0.apk", release.apkName)
    assertEquals(4812345L, release.sizeBytes)

    assertTrue(AppUpdateParser.isNewerRelease(release, "1.1.0", 2))
    assertFalse(AppUpdateParser.isNewerRelease(release, "1.2.0", 3))
    assertFalse(AppUpdateParser.isNewerRelease(release, "1.3.0", 4))

    // Same versionName but higher buildNumber also counts as newer
    assertTrue(AppUpdateParser.isNewerRelease(release, "1.2.0", 2))
  }

  @Test
  fun `evening filter uses AND across players and game while preserving full evening matches`() {
    val mario = MatchParticipantDetail(1, "Mario", true)
    val luca = MatchParticipantDetail(2, "Luca", false)
    val sara = MatchParticipantDetail(4, "Sara", false)

    val matches =
      listOf(
        // S001 has Agricola (Mario + Luca) and Catan (Mario + Sara)
        MatchDetail(1, "P1", "S001", 10, "Agricola", null, 1, listOf(mario, luca)),
        MatchDetail(2, "P2", "S001", 20, "Catan", null, 2, listOf(mario, sara)),
        // S002 has Agricola (Mario + Sara) and Clack (Luca + Sara) -> Luca & Mario never played Agricola together here
        MatchDetail(3, "P3", "S002", 10, "Agricola", null, 3, listOf(mario, sara)),
        MatchDetail(4, "P4", "S002", 30, "Clack", null, 4, listOf(luca, sara)),
      )

    val evenings = StatsEngine.computeEvenings(matches)

    // Filter: Game = Agricola (10) AND Players = {Mario (1), Luca (2)}
    val filtered = StatsEngine.filterEvenings(evenings, gameId = 10L, playerIds = setOf(1L, 2L))
    assertEquals(1, filtered.size)
    assertEquals("S001", filtered.first().code)
    // All matches inside S001 remain visible (both Agricola and Catan)
    assertEquals(2, filtered.first().matches.size)

    // Filter: Game = Clack (30) AND Players = {Mario (1), Luca (2)} -> empty
    val none = StatsEngine.filterEvenings(evenings, gameId = 30L, playerIds = setOf(1L, 2L))
    assertTrue(none.isEmpty())
  }

  @Test
  fun `code renumber engine adds match to past evening and shifts subsequent match codes`() {
    val existing =
      listOf(
        MatchOrderingSnapshot(1L, "P0001", "S001", eveningOrder = 1, numericOrder = 1),
        MatchOrderingSnapshot(2L, "P0002", "S001", eveningOrder = 1, numericOrder = 2),
        MatchOrderingSnapshot(3L, "P0003", "S002", eveningOrder = 2, numericOrder = 3),
        MatchOrderingSnapshot(4L, "P0004", "S002", eveningOrder = 2, numericOrder = 4),
      )

    val plan = CodeRenumberEngine.planInsertMatch(existing, MatchTargetEvening.ExistingOrEnd("S001"))

    assertEquals("S001", plan.newEveningCode)
    assertEquals(1, plan.newEveningOrder)
    assertEquals("P0003", plan.newMatchCode)
    assertEquals(3, plan.newMatchOrder)

    assertEquals(2, plan.updatesForExisting.size)
    val u3 = plan.updatesForExisting.first { it.id == 3L }
    val u4 = plan.updatesForExisting.first { it.id == 4L }
    assertEquals("P0004", u3.matchCode)
    assertEquals("S002", u3.eveningCode)
    assertEquals(4, u3.numericOrder)
    assertEquals("P0005", u4.matchCode)
    assertEquals("S002", u4.eveningCode)
    assertEquals(5, u4.numericOrder)
  }

  @Test
  fun `code renumber engine inserts new evening before and after existing evening consistently`() {
    val existing =
      listOf(
        MatchOrderingSnapshot(1L, "P0001", "S001", eveningOrder = 1, numericOrder = 1),
        MatchOrderingSnapshot(2L, "P0002", "S002", eveningOrder = 2, numericOrder = 2),
      )

    val beforeS002 = CodeRenumberEngine.planInsertMatch(existing, MatchTargetEvening.InsertBefore("S002"))
    assertEquals("S002", beforeS002.newEveningCode)
    assertEquals(2, beforeS002.newEveningOrder)
    assertEquals("P0002", beforeS002.newMatchCode)
    assertEquals(2, beforeS002.newMatchOrder)
    assertEquals(1, beforeS002.updatesForExisting.size)
    assertEquals("S003", beforeS002.updatesForExisting.first().eveningCode)
    assertEquals("P0003", beforeS002.updatesForExisting.first().matchCode)
    assertEquals(3, beforeS002.updatesForExisting.first().eveningOrder)
    assertEquals(3, beforeS002.updatesForExisting.first().numericOrder)

    val afterS001 = CodeRenumberEngine.planInsertMatch(existing, MatchTargetEvening.InsertAfter("S001"))
    assertEquals(beforeS002, afterS001)
  }

  @Test
  fun `code renumber engine collapses evening codes on deletion and renumbers on move`() {
    val existing =
      listOf(
        MatchOrderingSnapshot(1L, "P0001", "S001", eveningOrder = 1, numericOrder = 1),
        MatchOrderingSnapshot(2L, "P0002", "S002", eveningOrder = 2, numericOrder = 2),
        MatchOrderingSnapshot(3L, "P0003", "S003", eveningOrder = 3, numericOrder = 3),
        MatchOrderingSnapshot(4L, "P0004", "S003", eveningOrder = 3, numericOrder = 4),
      )

    // Deleting the sole match of S002 shifts S003 -> S002 and renumbers P0003/P0004 -> P0002/P0003
    val deleteUpdates = CodeRenumberEngine.planDeleteMatch(existing, matchIdToDelete = 2L)
    assertEquals(2, deleteUpdates.size)
    assertEquals("S002", deleteUpdates[0].eveningCode)
    assertEquals("P0002", deleteUpdates[0].matchCode)
    assertEquals(2, deleteUpdates[0].eveningOrder)
    assertEquals(2, deleteUpdates[0].numericOrder)
    assertEquals("S002", deleteUpdates[1].eveningCode)
    assertEquals("P0003", deleteUpdates[1].matchCode)
    assertEquals(2, deleteUpdates[1].eveningOrder)
    assertEquals(3, deleteUpdates[1].numericOrder)

    // Moving match 4 from S003 to S001 puts it as P0002 in S001 and leaves id=2 in S002 (P0003) and id=3 in S003 (P0004)
    val moveUpdates = CodeRenumberEngine.planMoveExistingMatch(existing, matchId = 4L, targetEveningCode = "S001")
    val moved4 = moveUpdates.first { it.id == 4L }
    val shifted2 = moveUpdates.first { it.id == 2L }
    val shifted3 = moveUpdates.first { it.id == 3L }
    assertEquals("S001", moved4.eveningCode)
    assertEquals("P0002", moved4.matchCode)
    assertEquals(1, moved4.eveningOrder)
    assertEquals(2, moved4.numericOrder)
    assertEquals("S002", shifted2.eveningCode)
    assertEquals("P0003", shifted2.matchCode)
    assertEquals("S003", shifted3.eveningCode)
    assertEquals("P0004", shifted3.matchCode)
  }

  @Test
  fun `sync fingerprint is order independent and detects match or player mutations`() {
    val players = listOf(PlayerSummary(1L, "Mario"), PlayerSummary(2L, "Luca"))
    val m1 =
      MatchDetail(
        1L,
        "P0001",
        "S001",
        10L,
        "Agricola",
        null,
        1,
        listOf(MatchParticipantDetail(1L, "Mario", true), MatchParticipantDetail(2L, "Luca", false)),
      )
    val m2 =
      MatchDetail(
        2L,
        "P0002",
        "S001",
        20L,
        "Catan",
        "Nota",
        2,
        listOf(MatchParticipantDetail(2L, "Luca", true), MatchParticipantDetail(1L, "Mario", false)),
      )

    val ascHash = SyncFingerprint.compute(listOf(m1, m2), players)
    val descHash = SyncFingerprint.compute(listOf(m2, m1), players.reversed())
    assertEquals(ascHash, descHash)

    // Changing a note or adding a player must alter the fingerprint
    val editedNoteHash = SyncFingerprint.compute(listOf(m1.copy(notes = "Modificata"), m2), players)
    assertFalse(ascHash == editedNoteHash)

    val addedPlayerHash = SyncFingerprint.compute(listOf(m1, m2), players + PlayerSummary(3L, "Anna"))
    assertFalse(ascHash == addedPlayerHash)
  }

  @Test
  fun `dusty shelf sorts by fewest matches then longest time unplayed`() {
    val games =
      listOf(
        GameSummary(1L, "Alpha"),
        GameSummary(2L, "Zeta"),
        GameSummary(3L, "Beta"),
        GameSummary(4L, "Gamma"),
      )
    val mario = listOf(MatchParticipantDetail(1L, "Mario", true))
    val matches =
      listOf(
        // Alpha: 1 match in S003 (more recent than Zeta)
        MatchDetail(1L, "P0003", "S003", 1L, "Alpha", null, 3, mario),
        // Zeta: 1 match in S001 (oldest last play -> must beat Alpha despite name 'Zeta' > 'Alpha')
        MatchDetail(2L, "P0001", "S001", 2L, "Zeta", null, 1, mario),
        // Beta: 1 match in S001, P0002 (same evening as Zeta, played slightly later)
        MatchDetail(3L, "P0002", "S001", 3L, "Beta", null, 2, mario),
        // Gamma: 2 matches (S001 and S004 -> last on shelf)
        MatchDetail(4L, "P0004", "S001", 4L, "Gamma", null, 4, mario),
        MatchDetail(5L, "P0005", "S004", 4L, "Gamma", null, 5, mario),
      )

    val freq = StatsEngine.computeGameFrequency(games, matches)
    val dusty = StatsEngine.computeDustyShelfGames(freq, limit = 5)

    assertEquals(listOf("Zeta", "Beta", "Alpha", "Gamma"), dusty.map { it.gameName })
    assertEquals("S001", dusty[0].lastPlayedEveningCode)
    assertEquals("S003", dusty[2].lastPlayedEveningCode)
    assertEquals("S004", dusty[3].lastPlayedEveningCode)
  }

  @Test
  fun `code renumber engine moves entire evening preserving internal match order`() {
    val existing =
      listOf(
        MatchOrderingSnapshot(1L, "P0001", "S001", eveningOrder = 1, numericOrder = 1),
        MatchOrderingSnapshot(2L, "P0002", "S001", eveningOrder = 1, numericOrder = 2),
        MatchOrderingSnapshot(3L, "P0003", "S002", eveningOrder = 2, numericOrder = 3),
        MatchOrderingSnapshot(4L, "P0004", "S003", eveningOrder = 3, numericOrder = 4),
      )

    // Move S001 (ids 1, 2) after S003 (id 4) -> order becomes: [3], [4], [1, 2]
    val afterS003 =
      CodeRenumberEngine.planMoveEvening(existing, "S001", MoveEveningTarget.After("S003"))
    assertEquals(4, afterS003.size)
    val u3 = afterS003.first { it.id == 3L }
    val u4 = afterS003.first { it.id == 4L }
    val u1 = afterS003.first { it.id == 1L }
    val u2 = afterS003.first { it.id == 2L }
    assertEquals("S001", u3.eveningCode)
    assertEquals("P0001", u3.matchCode)
    assertEquals("S002", u4.eveningCode)
    assertEquals("P0002", u4.matchCode)
    assertEquals("S003", u1.eveningCode)
    assertEquals("P0003", u1.matchCode)
    assertEquals("S003", u2.eveningCode)
    assertEquals("P0004", u2.matchCode)

    // Move S003 (id 4) before S001 (ids 1, 2) -> order becomes: [4], [1, 2], [3]
    val beforeS001 =
      CodeRenumberEngine.planMoveEvening(existing, "S003", MoveEveningTarget.Before("S001"))
    assertEquals("S001", beforeS001.first { it.id == 4L }.eveningCode)
    assertEquals("P0001", beforeS001.first { it.id == 4L }.matchCode)
    assertEquals("S002", beforeS001.first { it.id == 1L }.eveningCode)
    assertEquals("P0002", beforeS001.first { it.id == 1L }.matchCode)
    assertEquals("S002", beforeS001.first { it.id == 2L }.eveningCode)
    assertEquals("P0003", beforeS001.first { it.id == 2L }.matchCode)
    assertEquals("S003", beforeS001.first { it.id == 3L }.eveningCode)
    assertEquals("P0004", beforeS001.first { it.id == 3L }.matchCode)

    // Self-target and no-op adjacent move return empty list
    assertTrue(
      CodeRenumberEngine.planMoveEvening(existing, "S002", MoveEveningTarget.Before("S002")).isEmpty()
    )
    assertTrue(
      CodeRenumberEngine.planMoveEvening(existing, "S002", MoveEveningTarget.Before("S003")).isEmpty()
    )
  }

  @Test
  fun `bayesian smoothing k damps small sample spikes while preserving zero for unplayed players`() {
    val newbie = PlayerSummary(1L, "Novizio")
    val veteran = PlayerSummary(2L, "Veterano")
    val p3 = PlayerSummary(3L, "P3")
    val p4 = PlayerSummary(4L, "P4")
    val unused = PlayerSummary(5L, "MaiGiocato")

    val matches = mutableListOf<MatchDetail>()
    // Novizio: 1 win in 1 four-player match (actual=1.0, expected=0.25)
    matches.add(
      MatchDetail(
        1L,
        "P0001",
        "S001",
        1L,
        "Catan",
        null,
        1,
        listOf(
          MatchParticipantDetail(1L, "Novizio", true),
          MatchParticipantDetail(2L, "Veterano", false),
          MatchParticipantDetail(3L, "P3", false),
          MatchParticipantDetail(4L, "P4", false),
        ),
      )
    )
    // Veterano: 15 more wins across 39 more four-player matches (total: 15 wins / 40 matches, expected=10.0)
    for (i in 2..40) {
      val vetWon = i <= 16
      matches.add(
        MatchDetail(
          i.toLong(),
          "P%04d".format(i),
          "S002",
          1L,
          "Catan",
          null,
          i,
          listOf(
            MatchParticipantDetail(2L, "Veterano", vetWon),
            MatchParticipantDetail(3L, "P3", !vetWon),
            MatchParticipantDetail(4L, "P4", false),
            MatchParticipantDetail(10L, "Ospite", false),
          ),
        )
      )
    }

    val players = listOf(newbie, veteran, p3, p4, unused)

    // Without smoothing (k=0): Novizio = 4.00x > Veterano = 1.50x
    val raw = StatsEngine.computePlayerStats(players, matches, weightedSmoothingK = 0)
    assertEquals(4.0, raw.first { it.playerName == "Novizio" }.weightedPerformanceIndex, 0.001)
    assertEquals(1.5, raw.first { it.playerName == "Veterano" }.weightedPerformanceIndex, 0.001)
    assertEquals(0.0, raw.first { it.playerName == "MaiGiocato" }.weightedPerformanceIndex, 0.001)

    // With Bayesian smoothing (k=2): Novizio = (1+2)/(0.25+2)=1.333x < Veterano = (15+2)/(10+2)=1.417x
    val smoothed = StatsEngine.computePlayerStats(players, matches, weightedSmoothingK = 2)
    val newbieIdx = smoothed.first { it.playerName == "Novizio" }.weightedPerformanceIndex
    val vetIdx = smoothed.first { it.playerName == "Veterano" }.weightedPerformanceIndex
    assertEquals(3.0 / 2.25, newbieIdx, 0.001)
    assertEquals(17.0 / 12.0, vetIdx, 0.001)
    assertTrue(vetIdx > newbieIdx)
    assertEquals(0.0, smoothed.first { it.playerName == "MaiGiocato" }.weightedPerformanceIndex, 0.001)
  }

  @Test
  fun `mvp is disabled for single match evenings`() {
    val mario = PlayerSummary(1L, "Mario")
    val luca = PlayerSummary(2L, "Luca")
    val players = listOf(mario, luca)

    val singleMatchEvening =
      listOf(
        MatchDetail(
          1L,
          "P0001",
          "S001",
          1L,
          "Catan",
          null,
          1,
          listOf(
            MatchParticipantDetail(1L, "Mario", true),
            MatchParticipantDetail(2L, "Luca", false),
          ),
        )
      )

    val eveningsSingle = StatsEngine.computeEvenings(singleMatchEvening)
    assertEquals(null, eveningsSingle.first().mvpName)
    assertEquals(0, eveningsSingle.first().mvpWins)

    val statsSingle = StatsEngine.computePlayerStats(players, singleMatchEvening)
    assertEquals(0, statsSingle.first { it.playerName == "Mario" }.mvpCount)

    val trophiesSingle = StatsEngine.computeTrophies(statsSingle, singleMatchEvening, minMatchesThreshold = 1)
    assertFalse(trophiesSingle.any { it.type == TrophyType.MVP })
  }

  @Test
  fun `top winner requires unique leader and game standings sort by wins descending`() {
    val games = listOf(GameSummary(1L, "Azul"), GameSummary(2L, "Splendor"))
    val players =
      listOf(
        PlayerSummary(1L, "Alice", "#111111"),
        PlayerSummary(2L, "Bruno", "#222222"),
        PlayerSummary(3L, "Carla", "#333333"),
      )
    val matches =
      listOf(
        // Azul: 2 matches, Alice 1V, Bruno 1V -> tie! topWinnerName must be null
        MatchDetail(1L, "P0001", "S001", 1L, "Azul", null, 1,
          listOf(MatchParticipantDetail(1L, "Alice", true), MatchParticipantDetail(2L, "Bruno", false))),
        MatchDetail(2L, "P0002", "S001", 1L, "Azul", null, 2,
          listOf(MatchParticipantDetail(1L, "Alice", false), MatchParticipantDetail(2L, "Bruno", true))),
        // Splendor: 3 matches, Carla 2V/2G, Bruno 1V/3G, Alice 0V/3G -> unique top winner Carla (2V)
        MatchDetail(3L, "P0003", "S002", 2L, "Splendor", null, 3,
          listOf(MatchParticipantDetail(1L, "Alice", false), MatchParticipantDetail(2L, "Bruno", true))),
        MatchDetail(4L, "P0004", "S002", 2L, "Splendor", null, 4,
          listOf(MatchParticipantDetail(1L, "Alice", false), MatchParticipantDetail(2L, "Bruno", false), MatchParticipantDetail(3L, "Carla", true))),
        MatchDetail(5L, "P0005", "S002", 2L, "Splendor", null, 5,
          listOf(MatchParticipantDetail(1L, "Alice", false), MatchParticipantDetail(2L, "Bruno", false), MatchParticipantDetail(3L, "Carla", true))),
      )

    val freq = StatsEngine.computeGameFrequency(games, matches)
    val azul = freq.first { it.gameName == "Azul" }
    val splendor = freq.first { it.gameName == "Splendor" }

    assertEquals(null, azul.topWinnerName)
    assertEquals(0, azul.topWinnerWins)
    assertEquals("Carla", splendor.topWinnerName)
    assertEquals(2, splendor.topWinnerWins)

    val standings = StatsEngine.computeGameStandings(2L, matches, players)
    assertEquals(listOf("Carla", "Bruno", "Alice"), standings.map { it.playerName })
    assertEquals(listOf(2, 1, 0), standings.map { it.wins })
    assertEquals(listOf(2, 3, 3), standings.map { it.matchesPlayed })
  }
}
