package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class GitHubReleaseInfo(
  val tagName: String,
  val versionName: String,
  val releaseTitle: String,
  val buildNumber: Int?,
  val notes: String?,
  val apkName: String,
  val downloadUrl: String,
  val sizeBytes: Long,
)

sealed interface AppUpdateState {
  data object Idle : AppUpdateState

  data object Checking : AppUpdateState

  data class UpToDate(val currentVersion: String) : AppUpdateState

  data class Available(val release: GitHubReleaseInfo) : AppUpdateState

  data class Downloading(
    val release: GitHubReleaseInfo,
    val progress: Float?,
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : AppUpdateState

  data class ReadyToInstall(
    val release: GitHubReleaseInfo,
    val apkFile: File,
  ) : AppUpdateState

  data class Error(
    val message: String,
    val previousRelease: GitHubReleaseInfo? = null,
  ) : AppUpdateState
}

object AppUpdateParser {
  const val REPO_OWNER = "aikabox"
  const val REPO_NAME = "BoardLog"
  const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

  private val buildNumberRegex = Regex("""\(build\s+(\d+)\)""", RegexOption.IGNORE_CASE)

  fun parseLatestReleaseJson(jsonBody: String): GitHubReleaseInfo? {
    val root = JsonMiniParser(jsonBody).parseValue() as? Map<*, *> ?: return null
    if (root["draft"] == true || root["prerelease"] == true) return null

    val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
    if (tagName.isBlank()) return null

    val versionName = normalizeVersion(tagName)
    val releaseTitle = (root["name"] as? String)?.trim().takeUnless { it.isNullOrBlank() } ?: tagName
    val buildNumber =
      buildNumberRegex.find(releaseTitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val notes = (root["body"] as? String)?.trim()?.takeIf { it.isNotBlank() }

    val assets = root["assets"] as? List<*> ?: emptyList<Any?>()
    val apkAssets =
      assets.mapNotNull { entry ->
        val obj = entry as? Map<*, *> ?: return@mapNotNull null
        val name = (obj["name"] as? String)?.trim().orEmpty()
        val url = (obj["browser_download_url"] as? String)?.trim().orEmpty()
        val size = (obj["size"] as? Number)?.toLong() ?: 0L
        if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
          Triple(name, url, size)
        } else {
          null
        }
      }

    val chosen =
      apkAssets.firstOrNull { it.first.contains("BoardLog", ignoreCase = true) }
        ?: apkAssets.firstOrNull()
        ?: return null

    return GitHubReleaseInfo(
      tagName = tagName,
      versionName = versionName,
      releaseTitle = releaseTitle,
      buildNumber = buildNumber,
      notes = notes,
      apkName = chosen.first,
      downloadUrl = chosen.second,
      sizeBytes = chosen.third,
    )
  }

  fun isNewerRelease(
    remote: GitHubReleaseInfo,
    localVersionName: String,
    localVersionCode: Int,
  ): Boolean {
    val cmp = compareVersions(remote.versionName, localVersionName)
    if (cmp > 0) return true
    if (cmp == 0 && remote.buildNumber != null && remote.buildNumber > localVersionCode) {
      return true
    }
    return false
  }

  fun normalizeVersion(version: String): String =
    version.trim().removePrefix("v").removePrefix("V")

  fun compareVersions(remoteVersion: String, localVersion: String): Int {
    val remoteParts = parseVersionParts(remoteVersion)
    val localParts = parseVersionParts(localVersion)
    val maxLen = maxOf(remoteParts.size, localParts.size)
    for (i in 0 until maxLen) {
      val r = remoteParts.getOrElse(i) { 0 }
      val l = localParts.getOrElse(i) { 0 }
      if (r != l) return r.compareTo(l)
    }
    return 0
  }

  private fun parseVersionParts(version: String): List<Int> {
    val clean = normalizeVersion(version).substringBefore('-').substringBefore('+')
    if (clean.isBlank()) return emptyList()
    return clean.split('.').map { segment ->
      segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
    }
  }
}

class AppUpdateManager(private val context: Context) {

  suspend fun checkForUpdate(): Result<GitHubReleaseInfo?> =
    withContext(Dispatchers.IO) {
      runCatching {
        val conn = openConnection(AppUpdateParser.LATEST_RELEASE_API, accept = "application/vnd.github+json")
        try {
          val code = conn.responseCode
          if (code == HttpURLConnection.HTTP_NOT_FOUND) {
            throw IOException("Nessuna release pubblicata trovata su GitHub.")
          }
          if (code == HttpURLConnection.HTTP_FORBIDDEN) {
            throw IOException("Limite richieste GitHub raggiunto. Riprova tra qualche minuto.")
          }
          if (code !in 200..299) {
            throw IOException("Risposta GitHub non valida (HTTP $code).")
          }
          val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          val release =
            AppUpdateParser.parseLatestReleaseJson(body)
              ?: throw IOException("Nessun file .apk trovato nell'ultima release su GitHub.")

          if (
            AppUpdateParser.isNewerRelease(
              remote = release,
              localVersionName = BuildConfig.VERSION_NAME,
              localVersionCode = BuildConfig.VERSION_CODE,
            )
          ) {
            release
          } else {
            null
          }
        } finally {
          conn.disconnect()
        }
      }
    }

  suspend fun downloadApk(
    release: GitHubReleaseInfo,
    onProgress: (progress: Float?, downloadedBytes: Long, totalBytes: Long) -> Unit,
  ): Result<File> =
    withContext(Dispatchers.IO) {
      val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
      val safeFileName =
        release.apkName.replace(Regex("""[^A-Za-z0-9._-]"""), "_").ifBlank { "BoardLog-update.apk" }
      val finalFile = File(updatesDir, safeFileName)
      val partFile = File(updatesDir, "$safeFileName.part")

      // Clean older cached APK files before starting a fresh download
      updatesDir.listFiles()?.forEach { file ->
        if (file.name != partFile.name) {
          file.delete()
        }
      }

      try {
        val conn = openConnectionWithRedirects(release.downloadUrl)
        try {
          val code = conn.responseCode
          if (code !in 200..299) {
            throw IOException("Download non riuscito (HTTP $code).")
          }
          val headerLength = conn.contentLengthLong
          val totalBytes = if (headerLength > 0L) headerLength else release.sizeBytes

          BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
            FileOutputStream(partFile).use { output ->
              val buffer = ByteArray(16 * 1024)
              var downloaded = 0L
              var lastNotifyAt = 0L
              while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                downloaded += read
                if (downloaded - lastNotifyAt >= 64 * 1024 || downloaded == totalBytes) {
                  lastNotifyAt = downloaded
                  val progress =
                    if (totalBytes > 0L) (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    else null
                  onProgress(progress, downloaded, totalBytes)
                }
              }
              output.flush()
            }
          }

          if (finalFile.exists()) finalFile.delete()
          if (!partFile.renameTo(finalFile)) {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
          }
          val finalSize = finalFile.length()
          onProgress(1f, finalSize, finalSize)
          Result.success(finalFile)
        } finally {
          conn.disconnect()
        }
      } catch (cancel: CancellationException) {
        partFile.delete()
        throw cancel
      } catch (t: Throwable) {
        partFile.delete()
        Result.failure(t)
      }
    }

  fun canRequestPackageInstalls(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      context.packageManager.canRequestPackageInstalls()
    } else {
      true
    }
  }

  fun buildUnknownSourcesSettingsIntent(): Intent {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}"),
      )
    } else {
      Intent(Settings.ACTION_SECURITY_SETTINGS)
    }
  }

  fun buildInstallApkIntent(apkFile: File): Intent {
    val contentUri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    return Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(contentUri, "application/vnd.android.package-archive")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  private fun openConnection(urlStr: String, accept: String): HttpURLConnection {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection)
    conn.instanceFollowRedirects = true
    conn.connectTimeout = 12_000
    conn.readTimeout = 20_000
    conn.requestMethod = "GET"
    conn.setRequestProperty("Accept", accept)
    conn.setRequestProperty("User-Agent", "BoardLog-Android/${BuildConfig.VERSION_NAME}")
    return conn
  }

  private fun openConnectionWithRedirects(startUrl: String): HttpURLConnection {
    var currentUrl = startUrl
    repeat(6) {
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection)
      conn.instanceFollowRedirects = false
      conn.connectTimeout = 15_000
      conn.readTimeout = 35_000
      conn.requestMethod = "GET"
      conn.setRequestProperty("User-Agent", "BoardLog-Android/${BuildConfig.VERSION_NAME}")
      val code = conn.responseCode
      if (
        code == HttpURLConnection.HTTP_MOVED_PERM ||
          code == HttpURLConnection.HTTP_MOVED_TEMP ||
          code == HttpURLConnection.HTTP_SEE_OTHER ||
          code == 307 ||
          code == 308
      ) {
        val location = conn.getHeaderField("Location")
        conn.disconnect()
        if (location.isNullOrBlank()) throw IOException("Redirect non valido durante il download.")
        currentUrl = URL(URL(currentUrl), location).toString()
      } else {
        return conn
      }
    }
    throw IOException("Troppi reindirizzamenti durante il download dell'APK.")
  }
}

private class JsonMiniParser(private val src: String) {
  private var pos = 0

  fun parseValue(): Any? {
    skipWhitespace()
    if (pos >= src.length) return null
    return when (src[pos]) {
      '{' -> parseObject()
      '[' -> parseArray()
      '"' -> parseString()
      't', 'f' -> parseBoolean()
      'n' -> parseNull()
      '-', in '0'..'9' -> parseNumber()
      else -> throw IllegalArgumentException("Unexpected char '${src[pos]}' at $pos")
    }
  }

  private fun parseObject(): Map<String, Any?> {
    val map = LinkedHashMap<String, Any?>()
    pos++ // '{'
    skipWhitespace()
    if (pos < src.length && src[pos] == '}') {
      pos++
      return map
    }
    while (pos < src.length) {
      skipWhitespace()
      if (src[pos] != '"') break
      val key = parseString()
      skipWhitespace()
      if (pos < src.length && src[pos] == ':') pos++
      val value = parseValue()
      map[key] = value
      skipWhitespace()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else {
        if (pos < src.length && src[pos] == '}') pos++
        break
      }
    }
    return map
  }

  private fun parseArray(): List<Any?> {
    val list = ArrayList<Any?>()
    pos++ // '['
    skipWhitespace()
    if (pos < src.length && src[pos] == ']') {
      pos++
      return list
    }
    while (pos < src.length) {
      list.add(parseValue())
      skipWhitespace()
      if (pos < src.length && src[pos] == ',') {
        pos++
      } else {
        if (pos < src.length && src[pos] == ']') pos++
        break
      }
    }
    return list
  }

  private fun parseString(): String {
    pos++ // opening '"'
    val sb = StringBuilder()
    while (pos < src.length) {
      val ch = src[pos++]
      when (ch) {
        '"' -> return sb.toString()
        '\\' -> {
          if (pos >= src.length) break
          when (val esc = src[pos++]) {
            '"', '\\', '/' -> sb.append(esc)
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              if (pos + 4 <= src.length) {
                val hex = src.substring(pos, pos + 4)
                sb.append(hex.toInt(16).toChar())
                pos += 4
              }
            }
            else -> sb.append(esc)
          }
        }
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  private fun parseBoolean(): Boolean {
    return if (src.startsWith("true", pos)) {
      pos += 4
      true
    } else {
      pos += 5
      false
    }
  }

  private fun parseNull(): Any? {
    pos += 4
    return null
  }

  private fun parseNumber(): Number {
    val start = pos
    while (pos < src.length && src[pos] in "-0123456789.eE+") pos++
    val token = src.substring(start, pos)
    return if (token.contains('.') || token.contains('e', ignoreCase = true)) {
      token.toDoubleOrNull() ?: 0.0
    } else {
      token.toLongOrNull() ?: 0L
    }
  }

  private fun skipWhitespace() {
    while (pos < src.length && src[pos].isWhitespace()) pos++
  }
}
