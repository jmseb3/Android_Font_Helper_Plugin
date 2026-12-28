package com.wonddak.fonthelper.widget

import java.io.File
import java.net.URI

internal fun String.isSupportedFontFile(): Boolean {
    val normalized = normalizeDroppedPath().lowercase()
    return normalized.endsWith(".ttf") || normalized.endsWith(".otf")
}

internal fun String.normalizeDroppedPath(): String {
    if (!startsWith("file:", ignoreCase = true)) return this
    return runCatching { File(URI.create(this)).path }.getOrDefault(this)
}

internal fun collectDroppedFontFiles(paths: List<String>): List<File> = paths
    .filter { it.isSupportedFontFile() }
    .map { File(it.normalizeDroppedPath()) }
    .filter { it.isFile }
    .distinctBy { it.absolutePath }
