package com.wonddak.fonthelper.util

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.FontType
import java.io.File

/**
 * Font Helper Object
 */
object FontUtil {
    const val NORMAL = "Normal"
    const val ITALIC = "Italic"

    object FontTypeConst {
        const val THIN = "Thin"
        const val EXTRA_LIGHT = "ExtraLight"
        const val LIGHT = "Light"
        const val NORMAL = "Normal"
        const val REGULAR = "Regular"
        const val MEDIUM = "Medium"
        const val SEMI_BOLD = "SemiBold"
        const val BOLD = "Bold"
        const val EXTRA_BOLD = "ExtraBold"
        const val BLACK = "Black"
    }


    private val indexToWeight: Map<Int, String> = mapOf(
        0 to FontTypeConst.THIN,
        1 to FontTypeConst.EXTRA_LIGHT,
        2 to FontTypeConst.LIGHT,
        3 to FontTypeConst.NORMAL,
        4 to FontTypeConst.MEDIUM,
        5 to FontTypeConst.SEMI_BOLD,
        6 to FontTypeConst.BOLD,
        7 to FontTypeConst.EXTRA_BOLD,
        8 to FontTypeConst.BLACK
    )


    fun getWeightTextByIndex(index: Int): String {
        return indexToWeight[index] ?: ""
    }

    internal fun copyFontFile(srcPath: String, savePath: String, name: String) {
        // Source file
        val sourceFile = File(srcPath)

        // Destination directory
        val destinationDir = File(savePath)

        // Create the destination directory if it doesn't exist
        if (!destinationDir.exists()) {
            destinationDir.mkdirs()
        }

        // Destination file
        val destinationFile = File(destinationDir, name)

        // A font can already be located at its generated resource path.
        if (sourceFile.canonicalFile == destinationFile.canonicalFile) return

        // Copy the file
        FileUtil.copy(sourceFile, destinationFile)
    }


    // make File
    fun makeFontFamilyFile(
        project: Project,
        fontData: FontData
    ): String {
        val issue = fontData.generationIssue()
        require(issue == null) { issue.orEmpty() }
        val classContent = buildFontFamilyContent(fontData)
        val fontDirectory = File(fontData.saveFontPath)
        val resourceExtensions = setOf("ttf", "otf", "ttc", "xml")
        val existingResources = fontDirectory.listFiles { file ->
            file.isFile && file.extension.lowercase() in resourceExtensions
        }.orEmpty()
        val resourceBaseName = fontData.fileName.toSnakeCase()
        val resources = fontData.totalFontPath.map { font ->
            val source = File(font.path)
            require(source.isFile) { "Font file not found: ${font.path}" }
            val destination = File(fontDirectory, font.makeFontFileName(resourceBaseName))
            val conflict = existingResources.firstOrNull {
                it.nameWithoutExtension == destination.nameWithoutExtension && it.name != destination.name
            }
            if (conflict != null) {
                error("Font resource already exists with a different extension: ${conflict.path}. " +
                    "Rename or remove it, or choose a different font class name.")
            }
            source to destination.name
        }
        val directory = File(fontData.getSaveClassPath())
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create output directory: $directory" }
        val generatedFile = File(directory, fontData.savingClassFileName)
        resources.forEach { (source, outputName) -> copyFontFile(source.path, fontDirectory.path, outputName) }
        generatedFile.writeText(classContent)

        val fileSystem = LocalFileSystem.getInstance()
        fileSystem.refreshIoFiles(listOf(generatedFile, File(fontData.saveFontPath)), true, true) {
            ApplicationManager.getApplication().invokeLater {
                if (project.isDisposed) return@invokeLater
                val target = fileSystem.findFileByIoFile(generatedFile) ?: return@invokeLater
                OpenFileDescriptor(project, target).navigate(true)
            }
        }
        return generatedFile.path
    }

    internal fun buildFontFamilyContent(fontData: FontData): String {
        val st = StringBuilder()
        if (fontData.packageName.isNotEmpty()) {
            st.append("package ")
            st.append(fontData.packageName.asKotlinPackage())
            st.append("\n")
        }
        val resourceBaseName = fontData.fileName.toSnakeCase()
        val valueName = fontData.fileName.toLowerCamelCase().asKotlinIdentifier()
        val functionName = fontData.fileName.toUpperCamelCase()
        st.appendLine()
        fontData.selectedModule?.let { module ->
            val isCMPProject = module.isCMP
            if (isCMPProject) {
                val resourceClass = resolveComposeResourceClass(module)
                st.appendLine("import androidx.compose.runtime.Composable")
                st.appendLine("import androidx.compose.ui.text.font.FontFamily")
                st.appendLine("import androidx.compose.ui.text.font.FontStyle")
                st.appendLine("import androidx.compose.ui.text.font.FontWeight")

                val resourcePackage = resourceClass.packageName.asKotlinPackage()
                st.appendLine("import $resourcePackage.${resourceClass.className.asKotlinIdentifier()}" +
                    if (resourceClass.className == "Res") "" else " as Res")
                fontData.totalFontPath.forEach { font ->
                    val fontName = font.makeFontFileName(resourceBaseName, false)
                    st.appendLine("import $resourcePackage.$fontName")
                }
                st.appendLine("import org.jetbrains.compose.resources.Font")
                st.appendLine()
                st.appendLine("@Composable")
                st.appendLine("fun get${functionName}Font(): FontFamily {")
                st.appendLine("\treturn FontFamily(")
            } else {
                st.appendLine("import androidx.compose.ui.text.font.Font")
                st.appendLine("import androidx.compose.ui.text.font.FontFamily")
                st.appendLine("import androidx.compose.ui.text.font.FontStyle")
                st.appendLine("import androidx.compose.ui.text.font.FontWeight")
                val namespace = PackageNameResolver.resolveAndroidNamespace(module)
                if (namespace != null && namespace != fontData.packageName) {
                    st.appendLine("import ${namespace.asKotlinPackage()}.R")
                }
                st.appendLine()
                st.appendLine("val $valueName = FontFamily(")
            }

            fontData.totalFontPath.forEach { font ->
                st.appendLine(makeFontString(isCMPProject, resourceBaseName, font))
            }

            if (isCMPProject) {
                st.appendLine("\t)")
                st.appendLine("}")
            } else {
                st.appendLine()
                st.append(")")
            }
        }

        return st.toString().trimIndent()
    }

    private fun makeFontString(isCMPProject: Boolean, name: String, fontType: FontType): String {
        val st = StringBuilder()
        val type = getWeightTextByIndex(fontType.weight)
        val fontFile = "${name.toSnakeCase()}_${type.toSnakeCase()}"
        val isItalic = fontType is FontType.Italic

        if (isCMPProject) {
            st.append("\t\tFont(")
            st.append("resource = Res.font.${fontFile}")
            if (isItalic) {
                st.append("_italic")
            }
            st.append(", ")
            st.append("weight = FontWeight.${type}, ")
            st.append("style = FontStyle.")
        } else {
            st.append("\tFont(")
            st.append("R.font.${fontFile}")
            if (isItalic) {
                st.append("_italic")
            }
            st.append(", FontWeight.${type}, FontStyle.")
        }
        if (isItalic) {
            st.append("Italic")
        } else {
            st.append("Normal")
        }
        st.append("),")
        return st.toString()
    }

    private fun String.toUpperCamelCase(): String {
        val trimmed = trim()
        if (trimmed.isEmpty()) return ""

        val normalized = trimmed
            .replace(Regex("[^A-Za-z0-9]+"), " ")
            .trim()
        if (normalized.isEmpty()) return ""

        val parts = normalized.split(Regex("\\s+"))
        return buildString {
            parts.forEach { part ->
                append(part.lowercase().replaceFirstChar { it.uppercase() })
            }
        }
    }

    private fun String.toLowerCamelCase(): String {
        val upperCamel = toUpperCamelCase()
        return upperCamel.replaceFirstChar { it.lowercase() }
    }

    private fun String.asKotlinPackage(): String = split('.').joinToString(".") { it.asKotlinIdentifier() }

    private fun String.asKotlinIdentifier(): String = if (this in kotlinKeywords) "`$this`" else this

    private val kotlinKeywords = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if",
        "in", "interface", "is", "null", "object", "package", "return", "super", "this",
        "throw", "true", "try", "typealias", "typeof", "val", "var", "when", "while",
    )

    private fun String.toSnakeCase(): String {
        return trim()
            .replace(Regex("([a-z0-9])([A-Z])"), "$1_$2")
            .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1_$2")
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
            .lowercase()
    }

}
