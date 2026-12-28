package com.wonddak.fonthelper.util

import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.FontType
import com.wonddak.fonthelper.setting.FavoriteFont
import com.wonddak.fonthelper.setting.FavoriteFontFile
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

internal class FavoriteFontStorage(
    private val root: Path,
    private val legacyRoot: Path? = null,
    private val workingRoot: Path = root.resolveSibling("downloads"),
) {
    fun save(fontData: FontData): FavoriteFont {
        require(fontData.fileName.isNotBlank()) { "Enter a Font Class Name first." }
        require(fontData.totalFontPath.isNotEmpty()) { "Add font files first." }

        val favorite = FavoriteFont(UUID.randomUUID().toString(), fontData.fileName.trim())
        val directory = directory(favorite, root)
        Files.createDirectories(root)
        Files.createDirectory(directory)
        try {
            favorite.files = fontData.totalFontPath.map { font ->
                val source = File(font.path)
                require(source.isFile && source.extension.lowercase() in listOf("ttf", "otf")) {
                    "Font file unavailable: ${source.name}"
                }
                val entry = FavoriteFontFile(source.name, font.weight, font is FontType.Italic)
                val target = filePath(directory, entry)
                Files.createDirectories(target.parent)
                Files.copy(source.toPath(), target)
                entry
            }
            return favorite
        } catch (e: Exception) {
            delete(favorite)
            throw e
        }
    }

    fun restore(current: FontData, favorite: FavoriteFont): FontData {
        require(favorite.files.isNotEmpty()) { "Favorite has no font files." }
        val directory = directory(favorite, root)
        if (Files.notExists(directory) && legacyRoot != null) {
            val legacyDirectory = directory(favorite, legacyRoot)
            if (Files.isDirectory(legacyDirectory)) {
                Files.createDirectories(root)
                Files.move(legacyDirectory, directory)
            }
        }
        val sources = favorite.files.associateWith { entry -> filePath(directory, entry) }
        sources.values.forEach { source ->
            require(Files.isRegularFile(source)) { "Saved font file unavailable: ${source.fileName}" }
        }

        // An applied favorite remains usable even if its saved entry is later deleted.
        Files.createDirectories(workingRoot)
        val tempDirectory = Files.createTempDirectory(workingRoot, "favorite-")
        try {
            val assignments = sources.map { (entry, source) ->
                val target = filePath(tempDirectory, entry)
                Files.createDirectories(target.parent)
                Files.copy(source, target)
                FontSlotKey(entry.italic, entry.weight) to target.toFile()
            }.toMap()
            return applyImportedFonts(current.clearAllFont(), assignments).copy(fileName = favorite.className)
        } catch (e: Exception) {
            deleteDirectory(tempDirectory)
            throw e
        }
    }

    fun delete(favorite: FavoriteFont) {
        deleteDirectory(directory(favorite, root))
        legacyRoot?.let { deleteDirectory(directory(favorite, it)) }
    }

    private fun directory(favorite: FavoriteFont, storageRoot: Path): Path {
        val id = UUID.fromString(favorite.id)
        require(id.toString() == favorite.id) { "Invalid favorite ID." }
        return storageRoot.resolve(id.toString())
    }

    private fun filePath(directory: Path, entry: FavoriteFontFile): Path {
        require(entry.weight in 0..8) { "Invalid font weight." }
        require(entry.fileName.isNotBlank() && entry.fileName == File(entry.fileName).name &&
            '/' !in entry.fileName && '\\' !in entry.fileName &&
            File(entry.fileName).extension.lowercase() in listOf("ttf", "otf")) { "Invalid font filename." }
        val style = if (entry.italic) "italic" else "normal"
        return directory.resolve("$style-${entry.weight}").resolve(entry.fileName)
    }

    private fun deleteDirectory(directory: Path) {
        if (Files.notExists(directory)) return
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
