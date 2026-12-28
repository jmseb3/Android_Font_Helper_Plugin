package com.wonddak.fonthelper

import com.sun.net.httpserver.HttpServer
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.setting.FontMatchSettingsState
import com.wonddak.fonthelper.util.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DirectFontDownloadTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun directFontRedirectUsesSafeResponseFilenameAndMatchesSlot() = runBlocking {
        val server = server()
        try {
            server.createContext("/redirect") { exchange ->
                exchange.responseHeaders.add("Location", "/download")
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            server.createContext("/download") { exchange ->
                exchange.responseHeaders.add("Content-Disposition", "attachment; filename=\"../../Family-Bold.ttf\"")
                val bytes = fontBytes()
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            val directory = temporary.newFolder("download").toPath()
            val file = DirectFontDownload.download(url(server, "/redirect"), directory)
            assertEquals("Family-Bold.ttf", file.name)
            assertEquals(directory, file.toPath().parent)
            assertArrayEquals(fontBytes(), file.readBytes())
            val result = prepareZipImportResult(FontData(), listOf(file), FontMatchSettingsState(), "URL", true)
            assertEquals(file.path, result.updatedFontData.normalFontPath[6]?.path)
        } finally {
            server.stop(0)
        }
    }

    @Test fun directZipUsesExistingMatchingAndConflictResolution() = runBlocking {
        val zip = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { stream ->
                for (entry in listOf("../../Family-Regular.ttf", "other/Family-Regular.ttf", "Family-Italic.otf")) {
                    stream.putNextEntry(ZipEntry(entry))
                    stream.write(fontBytes(entry.endsWith("otf")))
                    stream.closeEntry()
                }
            }
        }.toByteArray()
        val server = server()
        try {
            server.createContext("/fonts.zip") { exchange ->
                exchange.sendResponseHeaders(200, zip.size.toLong())
                exchange.responseBody.use { it.write(zip) }
            }
            val imported = DirectFontDownload.importFonts(url(server, "/fonts.zip"))
            try {
                assertFalse(imported.singleFont)
                assertEquals(3, imported.files.size)
                assertTrue(imported.files.all { GoogleFontsUtil.isManagedDownloadedFile(it.path) })
                val result = prepareZipImportResult(FontData(), imported.files, FontMatchSettingsState(), "URL")
                assertEquals(2, result.conflictSelectionState!!.conflicts.single().candidates.size)
                assertEquals("URL", result.conflictSelectionState.sourceLabel)
                assertNull(result.updatedFontData.italicFontPath[3])
                assertNotNull(result.conflictSelectionState.currentFontData.italicFontPath[3])
            } finally {
                imported.files.first().parentFile.parentFile.deleteRecursively()
            }
        } finally {
            server.stop(0)
        }
    }

    @Test fun rejectsHttpErrorsHtmlInvalidRedirectAndTruncatedFont() {
        val server = server()
        try {
            server.createContext("/missing") { exchange ->
                exchange.sendResponseHeaders(404, -1)
                exchange.close()
            }
            server.createContext("/fake.ttf") { exchange ->
                val bytes = "<html>Not a font</html>".toByteArray()
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            server.createContext("/unsafe") { exchange ->
                exchange.responseHeaders.add("Location", "file:///tmp/font.ttf")
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            server.createContext("/truncated.ttf") { exchange ->
                val bytes = fontBytes().copyOf(12)
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            val directory = temporary.newFolder("invalid").toPath()
            for (path in listOf("/missing", "/fake.ttf", "/unsafe", "/truncated.ttf")) {
                assertTrue(path, runCatching { DirectFontDownload.download(url(server, path), directory) }.isFailure)
            }
            assertTrue(directory.toFile().listFiles()!!.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test fun safeNamesUseContentDispositionAndActualFileType() {
        val uri = URI("https://example.org/download?token=secret")
        assertEquals("Family-Regular.otf", DirectFontDownload.safeFilename(uri, "attachment; filename*=UTF-8''Family-Regular.ttf", "otf"))
        assertEquals("_CON.ttf", DirectFontDownload.safeFilename(uri, "attachment; filename=CON.ttf", "ttf"))
        assertEquals("download.ttf", DirectFontDownload.safeFilename(uri, null, "ttf"))
        val file = temporary.newFile("download.ttf").apply { writeBytes(fontBytes()) }
        val result = prepareZipImportResult(FontData(), listOf(file), FontMatchSettingsState(), "URL", true)
        assertEquals(file.path, result.updatedFontData.normalFontPath[3]?.path)
    }

    @Test fun invalidDownloadedZipFontIsRejected() = runBlocking {
        val zip = temporary.newFile("invalid.zip")
        ZipOutputStream(zip.outputStream()).use { stream ->
            stream.putNextEntry(ZipEntry("Invalid-Regular.ttf"))
            stream.write("invalid".toByteArray())
            stream.closeEntry()
        }
        assertTrue(runCatching { GoogleFontsUtil.importFontsFromZip(zip, validateDownloadedFonts = true) }.isFailure)
    }

    private fun server(): HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { start() }
    private fun url(server: HttpServer, path: String) = "http://127.0.0.1:${server.address.port}$path"

    private fun fontBytes(otf: Boolean = false): ByteArray = ByteArray(28).apply {
        val signature = if (otf) "OTTO".toByteArray() else byteArrayOf(0, 1, 0, 0)
        signature.copyInto(this)
        this[5] = 1
    }
}
