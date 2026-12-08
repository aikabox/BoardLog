package com.example.data.excel

import com.example.domain.model.ExcelImportPreview
import com.example.domain.model.ExcelParseResult
import com.example.domain.model.ExcelRowRecord
import com.example.domain.model.ParsedMatchGroup
import com.example.domain.model.ParsedPlayerEntry
import com.example.domain.model.PlayerStats
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.helpers.DefaultHandler

object XlsxEngine {

  private const val MAX_ENTRY_BYTES = 25 * 1024 * 1024

  fun parse(inputStream: InputStream, fileName: String): ExcelParseResult {
    return try {
      val entries = readZipEntries(inputStream)
      if (entries.isEmpty()) {
        return ExcelParseResult.Error("Il file selezionato è vuoto o non è un archivio .xlsx valido.")
      }

      val sharedStrings =
        entries["xl/sharedstrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
      val sheetPath = resolveFirstSheetPath(entries)
      val sheetBytes =
        entries[sheetPath.lowercase(Locale.ROOT)]
          ?: entries["xl/worksheets/sheet1.xml"]
          ?: return ExcelParseResult.Error("Nessun foglio di lavoro trovato nel file .xlsx.")

      val rawRows = parseWorksheet(sheetBytes, sharedStrings)
      val nonEmptyRows = rawRows.filter { row -> row.any { it.isNotBlank() } }
      if (nonEmptyRows.isEmpty()) {
        return ExcelParseResult.Error("Il foglio Excel non contiene dati.")
      }

      val headerRow = nonEmptyRows.first()
      val colMap = mapColumns(headerRow)
      val missing = mutableListOf<String>()
      if (colMap.matchId < 0) missing.add("ID Partita")
      if (colMap.eveningId < 0) missing.add("ID Serata")
      if (colMap.game < 0) missing.add("Gioco")
      if (colMap.player < 0) missing.add("Giocatore")
      if (colMap.win < 0) missing.add("Vittoria")

      if (missing.isNotEmpty()) {
        return ExcelParseResult.Error(
          "Intestazioni mancanti nella prima riga: ${missing.joinToString(", ")}. " +
            "Assicurati che il file contenga ID Partita, ID Serata, Gioco, Giocatore, Vittoria."
        )
      }

      val warnings = mutableListOf<String>()
      var skippedRows = 0
      var totalDataRows = 0
      val grouped = LinkedHashMap<String, MutableMatchBuilder>()

      for (idx in 1 until nonEmptyRows.size) {
        val row = nonEmptyRows[idx]
        totalDataRows++

        val matchCode = row.getOrNull(colMap.matchId)?.trim().orEmpty()
        val eveningCode = row.getOrNull(colMap.eveningId)?.trim().orEmpty()
        val gameName = row.getOrNull(colMap.game)?.trim().orEmpty()
        val playerName = row.getOrNull(colMap.player)?.trim().orEmpty()
        val winRaw = row.getOrNull(colMap.win)?.trim().orEmpty()
        val note =
          if (colMap.note >= 0) row.getOrNull(colMap.note)?.trim()?.takeIf { it.isNotEmpty() }
          else null

        if (matchCode.isEmpty() || eveningCode.isEmpty() || gameName.isEmpty() || playerName.isEmpty()) {
          skippedRows++
          if (warnings.size < 10) {
            warnings.add("Riga ${idx + 1} ignorata: campi obbligatori mancanti.")
          }
          continue
        }

        val won = parseWinFlag(winRaw)
        if (won == null) {
          skippedRows++
          if (warnings.size < 10) {
            warnings.add("Riga ${idx + 1} ignorata: valore Vittoria non valido ('$winRaw').")
          }
          continue
        }

        val builder =
          grouped.getOrPut(matchCode) {
            MutableMatchBuilder(matchCode = matchCode, eveningCode = eveningCode, gameName = gameName)
          }

        if (builder.eveningCode != eveningCode || !builder.gameName.equals(gameName, ignoreCase = true)) {
          if (warnings.size < 10) {
            warnings.add(
              "Partita $matchCode (riga ${idx + 1}): serata/gioco incoerenti, mantenuto '${builder.gameName}' (${builder.eveningCode})."
            )
          }
        }
        if (note != null) {
          if (builder.note == null) {
            builder.note = note
          } else if (!builder.note!!.contains(note)) {
            builder.note = "${builder.note} | $note"
          }
        }

        val existingIdx = builder.entries.indexOfFirst { it.playerName.equals(playerName, ignoreCase = true) }
        if (existingIdx >= 0) {
          val prev = builder.entries[existingIdx]
          builder.entries[existingIdx] = prev.copy(won = prev.won || won)
        } else {
          builder.entries.add(ParsedPlayerEntry(playerName = playerName, won = won))
        }
      }

      if (grouped.isEmpty()) {
        return ExcelParseResult.Error("Nessuna partita valida trovata dopo la riga di intestazione.")
      }

      val matches =
        grouped.values.map { b ->
          ParsedMatchGroup(
            matchCode = b.matchCode,
            eveningCode = b.eveningCode,
            gameName = b.gameName,
            note = b.note,
            entries = b.entries.toList(),
          )
        }

      val uniqueEvenings = matches.map { it.eveningCode }.distinct().size
      val uniqueGames = matches.map { it.gameName.lowercase(Locale.ROOT) }.distinct().size
      val uniquePlayers =
        matches.flatMap { it.entries }.map { it.playerName.lowercase(Locale.ROOT) }.distinct().size
      val notesCount = matches.count { !it.note.isNullOrBlank() }

      ExcelParseResult.Success(
        ExcelImportPreview(
          fileName = fileName,
          totalRows = totalDataRows,
          skippedRows = skippedRows,
          matches = matches,
          uniqueEvenings = uniqueEvenings,
          uniqueGames = uniqueGames,
          uniquePlayers = uniquePlayers,
          notesCount = notesCount,
          warnings = warnings,
        )
      )
    } catch (e: Exception) {
      ExcelParseResult.Error("Errore nella lettura del file .xlsx: ${e.localizedMessage ?: "formato non valido"}")
    }
  }

  fun write(
    outputStream: OutputStream,
    rows: List<ExcelRowRecord>,
    playerStats: List<PlayerStats> = emptyList(),
  ) {
    val sharedStrings = LinkedHashMap<String, Int>()
    fun stringIndex(value: String): Int =
      sharedStrings.getOrPut(value) { sharedStrings.size }

    val sheet1Xml = buildRegistroSheetXml(rows, ::stringIndex)
    val sheet2Xml = buildStatsSheetXml(playerStats, ::stringIndex)
    val sharedStringsXml = buildSharedStringsXml(sharedStrings.keys.toList())

    ZipOutputStream(outputStream, StandardCharsets.UTF_8).use { zip ->
      writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
      writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
      writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
      writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
      writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
      writeZipEntry(zip, "xl/sharedStrings.xml", sharedStringsXml)
      writeZipEntry(zip, "xl/worksheets/sheet1.xml", sheet1Xml)
      writeZipEntry(zip, "xl/worksheets/sheet2.xml", sheet2Xml)
    }
  }

  private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
    zip.putNextEntry(ZipEntry(name))
    zip.write(content.toByteArray(StandardCharsets.UTF_8))
    zip.closeEntry()
  }

  private fun buildRegistroSheetXml(
    rows: List<ExcelRowRecord>,
    stringIndex: (String) -> Int,
  ): String {
    val sb = StringBuilder(4096)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheetViews>
    <sheetView tabSelected="1" workbookViewId="0">
      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>
    </sheetView>
  </sheetViews>
  <sheetFormatPr defaultRowHeight="20"/>
  <cols>
    <col min="1" max="1" width="14" customWidth="1"/>
    <col min="2" max="2" width="14" customWidth="1"/>
    <col min="3" max="3" width="24" customWidth="1"/>
    <col min="4" max="4" width="20" customWidth="1"/>
    <col min="5" max="5" width="12" customWidth="1"/>
    <col min="6" max="6" width="38" customWidth="1"/>
  </cols>
  <sheetData>
"""
    )

    val headers = listOf("ID Partita", "ID Serata", "Gioco", "Giocatore", "Vittoria", "Note")
    sb.append("""    <row r="1" ht="24" customHeight="1">""")
    headers.forEachIndexed { colIdx, title ->
      val ref = "${colLetter(colIdx)}1"
      val sIdx = stringIndex(title)
      sb.append("""<c r="$ref" t="s" s="1"><v>$sIdx</v></c>""")
    }
    sb.append("</row>\n")

    rows.forEachIndexed { idx, rec ->
      val r = idx + 2
      sb.append("""    <row r="$r">""")
      sb.append("""<c r="A$r" t="s" s="2"><v>${stringIndex(rec.matchCode)}</v></c>""")
      sb.append("""<c r="B$r" t="s" s="2"><v>${stringIndex(rec.eveningCode)}</v></c>""")
      sb.append("""<c r="C$r" t="s" s="0"><v>${stringIndex(rec.gameName)}</v></c>""")
      sb.append("""<c r="D$r" t="s" s="0"><v>${stringIndex(rec.playerName)}</v></c>""")
      sb.append("""<c r="E$r" s="2"><v>${if (rec.won) 1 else 0}</v></c>""")
      val noteText = rec.note.orEmpty()
      if (noteText.isNotEmpty()) {
        sb.append("""<c r="F$r" t="s" s="0"><v>${stringIndex(noteText)}</v></c>""")
      } else {
        sb.append("""<c r="F$r" s="0"/>""")
      }
      sb.append("</row>\n")
    }

    val lastRow = (rows.size + 1).coerceAtLeast(1)
    sb.append(
      """  </sheetData>
  <autoFilter ref="A1:F$lastRow"/>
</worksheet>"""
    )
    return sb.toString()
  }

  private fun buildStatsSheetXml(
    stats: List<PlayerStats>,
    stringIndex: (String) -> Int,
  ): String {
    val sb = StringBuilder(2048)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView workbookViewId="0">
      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>
    </sheetView>
  </sheetViews>
  <cols>
    <col min="1" max="1" width="22" customWidth="1"/>
    <col min="2" max="2" width="14" customWidth="1"/>
    <col min="3" max="3" width="14" customWidth="1"/>
    <col min="4" max="4" width="16" customWidth="1"/>
    <col min="5" max="5" width="18" customWidth="1"/>
    <col min="6" max="6" width="24" customWidth="1"/>
  </cols>
  <sheetData>
"""
    )
    val headers =
      listOf("Giocatore", "Partite", "Vittorie", "% Vittorie", "Indice Pesato", "Gioco Preferito")
    sb.append("""    <row r="1" ht="24" customHeight="1">""")
    headers.forEachIndexed { colIdx, title ->
      val ref = "${colLetter(colIdx)}1"
      sb.append("""<c r="$ref" t="s" s="1"><v>${stringIndex(title)}</v></c>""")
    }
    sb.append("</row>\n")

    stats.forEachIndexed { idx, st ->
      val r = idx + 2
      val winPct = String.format(Locale.US, "%.1f%%", st.winRatePercent)
      val perfIdx = String.format(Locale.US, "%.2fx", st.weightedPerformanceIndex)
      val fav = st.favoriteGame ?: "-"
      sb.append("""    <row r="$r">""")
      sb.append("""<c r="A$r" t="s" s="0"><v>${stringIndex(st.playerName)}</v></c>""")
      sb.append("""<c r="B$r" s="2"><v>${st.matchesPlayed}</v></c>""")
      sb.append("""<c r="C$r" s="2"><v>${st.wins}</v></c>""")
      sb.append("""<c r="D$r" t="s" s="2"><v>${stringIndex(winPct)}</v></c>""")
      sb.append("""<c r="E$r" t="s" s="2"><v>${stringIndex(perfIdx)}</v></c>""")
      sb.append("""<c r="F$r" t="s" s="0"><v>${stringIndex(fav)}</v></c>""")
      sb.append("</row>\n")
    }

    sb.append("  </sheetData>\n</worksheet>")
    return sb.toString()
  }

  private fun buildSharedStringsXml(strings: List<String>): String {
    val sb = StringBuilder(2048)
    sb.append(
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${strings.size}" uniqueCount="${strings.size}">
"""
    )
    for (s in strings) {
      val escaped = escapeXml(s)
      sb.append("""  <si><t xml:space="preserve">$escaped</t></si>""").append('\n')
    }
    sb.append("</sst>")
    return sb.toString()
  }

  private fun readZipEntries(inputStream: InputStream): Map<String, ByteArray> {
    val map = LinkedHashMap<String, ByteArray>()
    ZipInputStream(inputStream).use { zip ->
      var entry = zip.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          val buffer = ByteArrayOutputStream()
          val chunk = ByteArray(8192)
          var total = 0
          var read = zip.read(chunk)
          while (read > 0) {
            total += read
            if (total > MAX_ENTRY_BYTES) break
            buffer.write(chunk, 0, read)
            read = zip.read(chunk)
          }
          val normalized = entry.name.trimStart('/').lowercase(Locale.ROOT)
          map[normalized] = buffer.toByteArray()
        }
        zip.closeEntry()
        entry = zip.nextEntry
      }
    }
    return map
  }

  private fun resolveFirstSheetPath(entries: Map<String, ByteArray>): String {
    val workbookBytes = entries["xl/workbook.xml"] ?: return "xl/worksheets/sheet1.xml"
    val relsBytes = entries["xl/_rels/workbook.xml.rels"]

    var firstSheetRid: String? = null
    parseSax(workbookBytes, object : DefaultHandler() {
      override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
        val tag = localName?.takeIf { it.isNotEmpty() } ?: qName
        if (tag == "sheet" && firstSheetRid == null && attributes != null) {
          for (i in 0 until attributes.length) {
            val attrQ = attributes.getQName(i)
            val attrLocal = attributes.getLocalName(i)
            if (attrLocal == "id" || attrQ == "r:id" || attrQ.endsWith(":id")) {
              firstSheetRid = attributes.getValue(i)
              break
            }
          }
        }
      }
    })

    var resolvedTarget: String? = null
    if (firstSheetRid != null && relsBytes != null) {
      parseSax(relsBytes, object : DefaultHandler() {
        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
          val tag = localName?.takeIf { it.isNotEmpty() } ?: qName
          if (tag == "Relationship" && resolvedTarget == null && attributes != null) {
            val id = attributes.getValue("Id")
            val target = attributes.getValue("Target")
            if (id == firstSheetRid && !target.isNullOrBlank()) {
              val clean = target.trimStart('/')
              resolvedTarget = if (clean.startsWith("xl/", ignoreCase = true)) clean else "xl/$clean"
            }
          }
        }
      })
    }

    return resolvedTarget ?: "xl/worksheets/sheet1.xml"
  }

  private fun parseSharedStrings(bytes: ByteArray): List<String> {
    val result = mutableListOf<String>()
    parseSax(bytes, object : DefaultHandler() {
      private var inSi = false
      private var inPhonetic = false
      private var inText = false
      private val currentSi = StringBuilder()

      override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
        when (localName?.takeIf { it.isNotEmpty() } ?: qName) {
          "si" -> {
            inSi = true
            currentSi.setLength(0)
          }
          "rPh" -> inPhonetic = true
          "t" -> if (inSi && !inPhonetic) inText = true
        }
      }

      override fun characters(ch: CharArray?, start: Int, length: Int) {
        if (inText && ch != null) {
          currentSi.append(ch, start, length)
        }
      }

      override fun endElement(uri: String?, localName: String?, qName: String?) {
        when (localName?.takeIf { it.isNotEmpty() } ?: qName) {
          "t" -> inText = false
          "rPh" -> inPhonetic = false
          "si" -> {
            if (inSi) {
              result.add(currentSi.toString())
              inSi = false
            }
          }
        }
      }
    })
    return result
  }

  private fun parseWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    parseSax(bytes, object : DefaultHandler() {
      private var currentRow: MutableList<String>? = null
      private var seqCol = 0
      private var currentCellCol = 0
      private var currentCellType: String? = null
      private var inValue = false
      private var inInlineStr = false
      private var inInlineText = false
      private val textBuf = StringBuilder()

      override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes?) {
        when (localName?.takeIf { it.isNotEmpty() } ?: qName) {
          "row" -> {
            currentRow = mutableListOf()
            seqCol = 0
          }
          "c" -> {
            val ref = attributes?.getValue("r")
            currentCellCol = if (ref != null) parseColIndex(ref) else seqCol
            seqCol = currentCellCol + 1
            currentCellType = attributes?.getValue("t")
            textBuf.setLength(0)
          }
          "v" -> {
            inValue = true
            textBuf.setLength(0)
          }
          "is" -> {
            inInlineStr = true
            textBuf.setLength(0)
          }
          "t" -> {
            if (inInlineStr) inInlineText = true
          }
        }
      }

      override fun characters(ch: CharArray?, start: Int, length: Int) {
        if ((inValue || inInlineText) && ch != null) {
          textBuf.append(ch, start, length)
        }
      }

      override fun endElement(uri: String?, localName: String?, qName: String?) {
        when (localName?.takeIf { it.isNotEmpty() } ?: qName) {
          "v" -> {
            inValue = false
            val rawVal = textBuf.toString()
            val resolved =
              when (currentCellType) {
                "s" -> rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                "b" -> if (rawVal == "1" || rawVal.equals("true", true)) "1" else "0"
                "str" -> rawVal
                "e" -> ""
                else -> normalizeNumericCell(rawVal)
              }
            currentRow?.let { setCell(it, currentCellCol, resolved) }
          }
          "t" -> inInlineText = false
          "is" -> {
            inInlineStr = false
            currentRow?.let { setCell(it, currentCellCol, textBuf.toString()) }
          }
          "row" -> {
            currentRow?.let { rows.add(it) }
            currentRow = null
          }
        }
      }
    })
    return rows
  }

  private fun parseSax(bytes: ByteArray, handler: DefaultHandler) {
    val factory = SAXParserFactory.newInstance()
    factory.isNamespaceAware = false
    val saxParser = factory.newSAXParser()
    saxParser.parse(ByteArrayInputStream(bytes), handler)
  }

  private fun setCell(row: MutableList<String>, colIdx: Int, value: String) {
    if (colIdx < 0) return
    while (row.size <= colIdx) {
      row.add("")
    }
    row[colIdx] = value
  }

  private fun parseColIndex(cellRef: String): Int {
    var col = 0
    for (ch in cellRef) {
      if (ch in 'A'..'Z') {
        col = col * 26 + (ch - 'A' + 1)
      } else if (ch in 'a'..'z') {
        col = col * 26 + (ch - 'a' + 1)
      } else {
        break
      }
    }
    return (col - 1).coerceAtLeast(0)
  }

  private fun colLetter(index: Int): String {
    var n = index
    val sb = StringBuilder()
    while (n >= 0) {
      sb.append(('A' + (n % 26)))
      n = n / 26 - 1
    }
    return sb.reverse().toString()
  }

  private fun normalizeNumericCell(raw: String): String {
    if (raw.endsWith(".0")) {
      return raw.dropLast(2)
    }
    return raw
  }

  private fun parseWinFlag(raw: String): Boolean? {
    return when (raw.trim().lowercase(Locale.ROOT)) {
      "1", "1.0", "true", "si", "sì", "yes", "v", "x" -> true
      "0", "0.0", "false", "no", "" -> false
      else -> null
    }
  }

  private fun mapColumns(headerRow: List<String>): ColumnMapping {
    var matchId = -1
    var eveningId = -1
    var game = -1
    var player = -1
    var win = -1
    var note = -1

    headerRow.forEachIndexed { idx, raw ->
      val key =
        raw.trim().lowercase(Locale.ROOT).replace("_", " ").replace(Regex("\\s+"), " ")
      when (key) {
        "id partita", "idpartita", "partita", "match id", "matchid" -> if (matchId < 0) matchId = idx
        "id serata", "idserata", "serata", "evening id", "session id" ->
          if (eveningId < 0) eveningId = idx
        "gioco", "game", "titolo", "nome gioco" -> if (game < 0) game = idx
        "giocatore", "player", "nome giocatore" -> if (player < 0) player = idx
        "vittoria", "vittorie", "win", "vinto", "esito" -> if (win < 0) win = idx
        "note", "nota", "notes", "commento", "commenti" -> if (note < 0) note = idx
      }
    }

    return ColumnMapping(matchId, eveningId, game, player, win, note)
  }

  private fun escapeXml(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when {
        ch == '&' -> sb.append("&amp;")
        ch == '<' -> sb.append("&lt;")
        ch == '>' -> sb.append("&gt;")
        ch == '"' -> sb.append("&quot;")
        ch == '\'' -> sb.append("&apos;")
        ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20 -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  private data class ColumnMapping(
    val matchId: Int,
    val eveningId: Int,
    val game: Int,
    val player: Int,
    val win: Int,
    val note: Int,
  )

  private class MutableMatchBuilder(
    val matchCode: String,
    val eveningCode: String,
    val gameName: String,
    var note: String? = null,
    val entries: MutableList<ParsedPlayerEntry> = mutableListOf(),
  )

  private const val CONTENT_TYPES_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/sharedStrings.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml"/>
</Types>"""

  private const val ROOT_RELS_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

  private const val WORKBOOK_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Registro" sheetId="1" r:id="rId1"/>
    <sheet name="Statistiche" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

  private const val WORKBOOK_RELS_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings" Target="sharedStrings.xml"/>
</Relationships>"""

  private const val STYLES_XML =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFF5A623"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1F232C"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><bottom style="thin"><color rgb="FF323846"/></bottom></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""
}
