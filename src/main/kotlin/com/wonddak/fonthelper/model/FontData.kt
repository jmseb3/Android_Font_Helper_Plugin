package com.wonddak.fonthelper.model

import java.io.File

/**
 * FontSaveData
 * @param[fileName] saveFileName if roboto then Roboto.kt
 * @param[selectedModule] selectModule in project
 * @param[packageName] packageName in project
 * @param[useKotlinPath] use "kotlin" path instead "java" this is work only android project
 * @param[normalFontPath] normal font List
 * @param[italicFontPath] italic font List
 */
data class FontData(
    val fileName: String = "",
    val selectedModule: ModuleData? = null,
    var packageName: String = "",
    var useKotlinPath: Boolean = false,
    var normalFontPath: List<FontType.Normal?> = List(9) { null },
    var italicFontPath: List<FontType.Italic?> = List(9) { null },
) {
    /**
     * safe file name trim
     */
    private val safeFileName: String
        get() = fileName.trim()

    /**
     * saving class file formant
     */
    val savingClassFileName: String
        get() = if (safeFileName.isEmpty()) {
            ""
        } else {
            val result = if (safeFileName.length == 1) {
                safeFileName.uppercase()
            } else {
                "${safeFileName[0].uppercase()}${safeFileName.slice(IntRange(1, safeFileName.length - 1))}"
            }
            "${result}.kt"
        }

    /**
     * make save class File Path with packageName
     */
    fun getSaveClassPath(): String {
        val st = StringBuilder()
        if (selectedModule != null) {
            st.append(selectedModule.getClassPath(useKotlinPath))
        }
        if (packageName.isNotEmpty()) {
            st.append(packageName.replace(".", "/"))
            st.append("/")
        }
        return st.toString()
    }

    /**
     * make save class File Path Preview
     */
    fun previewClassPath(): String {
        return getSaveClassPath() + savingClassFileName
    }

    /**
     * save Font Path
     */
    val saveFontPath: String
        get() = (selectedModule?.getFontFilePath() ?: "")

    /**
     * get Total FontType List not null
     */
    val totalFontPath: List<FontType>
        get() = normalFontPath.filterNotNull() + italicFontPath.filterNotNull()


    /**
     * update Normal Font List
     */
    fun updateNormalFont(
        index: Int,
        path: String
    ): FontData {
        if (path.isBlank()) {
            val current = normalFontPath.getOrNull(index) ?: return this
            if (current.path.isBlank()) return this
            val temp = normalFontPath.toMutableList()
            temp[index] = null
            return this.copy(normalFontPath = temp)
        }
        if (hasDuplicateFilePath(path, index, isItalic = false)) return this
        val currentPath = normalFontPath.getOrNull(index)?.path
        if (currentPath == path) return this
        val temp = normalFontPath.toMutableList()
        temp[index] = FontType.Normal(path, index)
        return this.copy(normalFontPath = temp)
    }

    /**
     * update Italic Font List
     */
    fun updateItalicFont(
        index: Int,
        path: String
    ): FontData {
        if (path.isBlank()) {
            val current = italicFontPath.getOrNull(index) ?: return this
            if (current.path.isBlank()) return this
            val temp = italicFontPath.toMutableList()
            temp[index] = null
            return this.copy(italicFontPath = temp)
        }
        if (hasDuplicateFilePath(path, index, isItalic = true)) return this
        val currentPath = italicFontPath.getOrNull(index)?.path
        if (currentPath == path) return this
        val temp = italicFontPath.toMutableList()
        temp[index] = FontType.Italic(path, index)
        return this.copy(italicFontPath = temp)
    }

    fun clearAllFont() : FontData {
        return this.copy(
            normalFontPath = List(9) { null },
            italicFontPath = List(9) { null }
        )
    }

    fun enabledOk(): Boolean = generationIssue() == null

    fun generationIssue(): String? {
        if (selectedModule == null) return "Select a module."
        if (fileName.isBlank()) return "Enter a font class name."
        if (!fileName.trim().matches(Regex("[A-Za-z][A-Za-z0-9 _-]*"))) {
            return "Use a class name starting with a letter, followed by letters, digits, spaces, underscores or hyphens."
        }

        if (packageName.isNotEmpty() && !packageName.matches(Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*"))) {
            return "Enter a valid package name."
        }

        if (totalFontPath.isEmpty()) return "Add at least one font file."
        return null
    }

    private fun hasDuplicateFilePath(path: String, index: Int, isItalic: Boolean): Boolean {
        val targetFile = File(path).absoluteFile.normalize()

        val duplicatesInNormal = normalFontPath.anyIndexed { currentIndex, font ->
            val isCurrentSlot = !isItalic && currentIndex == index
            !isCurrentSlot && font != null && File(font.path).absoluteFile.normalize() == targetFile
        }
        if (duplicatesInNormal) return true

        return italicFontPath.anyIndexed { currentIndex, font ->
            val isCurrentSlot = isItalic && currentIndex == index
            !isCurrentSlot && font != null && File(font.path).absoluteFile.normalize() == targetFile
        }
    }

    private inline fun <T> List<T>.anyIndexed(predicate: (Int, T) -> Boolean): Boolean {
        for (i in indices) {
            if (predicate(i, get(i))) return true
        }
        return false
    }
}
