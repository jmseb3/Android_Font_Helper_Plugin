package com.wonddak.fonthelper.util

import com.intellij.openapi.application.PathManager
import java.nio.file.Files
import java.nio.file.Path

internal object FontCachePaths {
    val root: Path get() = Path.of(PathManager.getConfigPath(), "fonthelper-cache")
    val favorites: Path get() = root.resolve("favorites")
    val downloads: Path get() = root.resolve("downloads")
    val legacyFavorites: Path get() = Path.of(PathManager.getConfigPath(), "fonthelper-favorites")
    val legacyDownloads: Path get() = Path.of(System.getProperty("java.io.tmpdir"), "fonthelper-google-fonts-cache")

    fun newDownloadDirectory(prefix: String): Path {
        Files.createDirectories(downloads)
        return Files.createTempDirectory(downloads, prefix)
    }
}
