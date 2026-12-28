package com.wonddak.fonthelper.util

import com.wonddak.fonthelper.model.ModuleData
import java.io.File

internal data class ComposeResourceClass(val packageName: String, val className: String)

internal fun resolveComposeResourceClass(module: ModuleData): ComposeResourceClass {
    val moduleDir = File(module.path).parentFile.parentFile
    val buildFile = listOf("build.gradle.kts", "build.gradle")
        .map { File(moduleDir, it) }.firstOrNull { it.isFile }
    val build = buildFile?.readText().orEmpty()
    val configuredPackage = build.literalProperty("packageOfResClass")
    val configuredName = build.literalProperty("nameOfResClass")
    val generated = File(moduleDir, "build/generated/compose/resourceGenerator/kotlin/commonResClass")
        .walkTopDown().firstOrNull { it.isFile && it.extension == "kt" }
    val generatedPackage = generated?.readText()?.let {
        Regex("(?m)^package\\s+([\\w.]+)").find(it)?.groupValues?.get(1)
    }
    val group = build.literalProperty("group") ?: defaultGradleGroup(moduleDir)
    val defaultPackage = listOf(group, moduleDir.name).filter { it.isNotEmpty() }
        .joinToString(".") { it.lowercase().replace('-', '_').let { name ->
            if (name.first().isDigit()) "_$name" else name
        } } + ".generated.resources"
    return ComposeResourceClass(
        configuredPackage ?: generatedPackage ?: defaultPackage,
        configuredName ?: generated?.nameWithoutExtension ?: "Res",
    )
}

private fun defaultGradleGroup(moduleDir: File): String {
    val settings = generateSequence(moduleDir) { it.parentFile }
        .mapNotNull { dir -> listOf("settings.gradle.kts", "settings.gradle").map { File(dir, it) }.firstOrNull { it.isFile } }
        .firstOrNull() ?: return ""
    val root = settings.parentFile
    if (root == moduleDir) return ""
    val rootName = settings.readText().literalProperty("rootProject.name") ?: root.name
    val parents = moduleDir.parentFile.relativeTo(root).invariantSeparatorsPath.replace('/', '.')
    return listOf(rootName, parents).filter { it.isNotEmpty() }.joinToString(".")
}

private fun String.literalProperty(name: String): String? =
    Regex("(?m)^\\s*${Regex.escape(name)}\\s*(?:=\\s*)?[\"']([^\"']+)[\"']")
        .find(this)?.groupValues?.get(1)
