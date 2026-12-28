package com.wonddak.fonthelper.util

import com.wonddak.fonthelper.setting.FontWebsite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

internal data class DirectFontResult(val files: List<File>, val singleFont: Boolean)

internal object DirectFontDownload {
    private const val MAX_DOWNLOAD_BYTES = 100L * 1024 * 1024
    private const val MAX_REDIRECTS = 5

    suspend fun importFonts(url: String): DirectFontResult = withContext(Dispatchers.IO) {
        require(FontWebsite.isValidUrl(url)) { "Enter a valid HTTP or HTTPS URL." }
        val directory = FontCachePaths.newDownloadDirectory("url-")
        try {
            val file = download(url, directory)
            if (file.extension == "zip") {
                val fonts = GoogleFontsUtil.importFontsFromZip(file, validateDownloadedFonts = true)
                directory.toFile().deleteRecursively()
                DirectFontResult(fonts, singleFont = false)
            } else {
                DirectFontResult(listOf(file), singleFont = true)
            }
        } catch (e: Exception) {
            directory.toFile().deleteRecursively()
            throw e
        }
    }

    internal fun download(url: String, directory: Path): File {
        var uri = URI(url.trim())
        repeat(MAX_REDIRECTS + 1) { attempt ->
            require(FontWebsite.isValidUrl(uri.toString())) { "Invalid HTTP or HTTPS download URL." }
            val connection = uri.toURL().openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            try {
                val status = connection.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    require(attempt < MAX_REDIRECTS) { "Too many download redirects." }
                    val location = connection.getHeaderField("Location") ?: error("Missing redirect URL.")
                    uri = uri.resolve(location)
                } else {
                    require(status in 200..299 && status != 206) { "Download failed: HTTP $status." }
                    require(connection.contentLengthLong <= MAX_DOWNLOAD_BYTES) { "Font download exceeds 100 MB." }
                    val temporary = Files.createTempFile(directory, "download-", ".tmp")
                    try {
                        connection.inputStream.use { input ->
                            Files.newOutputStream(temporary).use { output ->
                                copyLimited(input, output, MAX_DOWNLOAD_BYTES)
                            }
                        }
                        require(connection.contentLengthLong < 0 || Files.size(temporary) == connection.contentLengthLong) {
                            "Incomplete font download."
                        }
                        val extension = detectFontFileType(temporary.toFile())
                            ?: error("Downloaded response is not a supported TTF, OTF or ZIP file.")
                        val filename = safeFilename(uri, connection.getHeaderField("Content-Disposition"), extension)
                        return Files.move(temporary, directory.resolve(filename)).toFile()
                    } finally {
                        Files.deleteIfExists(temporary)
                    }
                }
            } finally {
                connection.disconnect()
            }
        }
        error("Too many download redirects.")
    }

    internal fun safeFilename(uri: URI, disposition: String?, extension: String): String {
        val encoded = disposition?.let { Regex("(?i)(?:^|;)\\s*filename\\*\\s*=\\s*UTF-8'[^']*'([^;]+)").find(it)?.groupValues?.get(1) }
        val decoded = encoded?.let {
            runCatching { URLDecoder.decode(it.trim().replace("+", "%2B"), StandardCharsets.UTF_8) }.getOrNull()
        }
        val quoted = disposition?.let { Regex("(?i)(?:^|;)\\s*filename\\s*=\\s*(?:\"([^\"]*)\"|([^;]+))").find(it) }
        val headerName = decoded ?: quoted?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
        val candidate = headerName ?: uri.path.substringAfterLast('/')
        val safe = candidate.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\p{Cntrl}<>:\"|?*]"), "_")
            .trim().trim('.').ifBlank { "downloaded-font" }
        val base = safe.substringBeforeLast('.', safe).take(160).trimEnd('.', ' ').ifBlank { "downloaded-font" }
        val reserved = Regex("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?$")
        return "${if (reserved.matches(base)) "_$base" else base}.$extension"
    }
}

internal fun detectFontFileType(file: File): String? {
    if (file.length() < 4) return null
    val header = file.inputStream().use { it.readNBytes(12) }
    val signature = header.copyOf(4)
    if (signature.contentEquals(byteArrayOf(0x50, 0x4B, 3, 4))) return "zip"
    if (header.size < 12) return null
    val tables = ((header[4].toInt() and 0xff) shl 8) or (header[5].toInt() and 0xff)
    if (tables == 0 || file.length() < 12L + 16L * tables) return null
    return when {
        signature.contentEquals(byteArrayOf(0, 1, 0, 0)) -> "ttf"
        signature.contentEquals("true".toByteArray()) -> "ttf"
        signature.contentEquals("OTTO".toByteArray()) -> "otf"
        else -> null
    }
}

internal fun copyLimited(input: InputStream, output: java.io.OutputStream, limit: Long): Long {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) return total
        total += read
        require(total <= limit) { "Font data exceeds the supported size limit." }
        output.write(buffer, 0, read)
    }
}
