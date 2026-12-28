package com.wonddak.fonthelper

import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.ModuleData
import com.wonddak.fonthelper.util.FontUtil
import org.junit.Assert.assertThrows
import java.io.File
import java.nio.file.Files

class FontGenerationIntegrationTest : BasePlatformTestCase() {
    fun testGenerationRejectsConflictingResourceExtensionsBeforeWriting() {
        val temporaryDirectory = Files.createTempDirectory("fonthelper-resource-conflict-test").toFile()
        try {
            val source = File(temporaryDirectory, "app/src/main").apply { mkdirs() }
            val fonts = File(source, "res/font").apply { mkdirs() }
            val existing = File(fonts, "sample_bold.ttf").apply { writeText("existing font") }
            val regular = File(temporaryDirectory, "New-Regular.ttf").apply { writeText("regular font") }
            val bold = File(temporaryDirectory, "New-Bold.otf").apply { writeText("bold font") }
            val data = FontData("Sample", ModuleData("app", source.path), "com.example.typography")
                .updateNormalFont(3, regular.path)
                .updateNormalFont(6, bold.path)

            val failure = org.junit.Assert.assertThrows(IllegalStateException::class.java) {
                FontUtil.makeFontFamilyFile(project, data)
            }

            assertTrue(failure.message.orEmpty().contains(existing.name))
            assertEquals("existing font", existing.readText())
            assertEquals(listOf(existing.name), fonts.list()?.toList())
            assertFalse(File(data.previewClassPath()).exists())
        } finally {
            temporaryDirectory.deleteRecursively()
        }
    }

    fun testGenerateIntoProject() {
        val temporaryDirectory = Files.createTempDirectory("fonthelper-generation-test").toFile().canonicalFile
        VfsRootAccess.allowRootAccess(testRootDisposable, temporaryDirectory.path)
        try {
            val moduleRoot = File(temporaryDirectory, "app")
            val source = File(moduleRoot, "src/main").apply { mkdirs() }
            File(moduleRoot, "build.gradle.kts").writeText("android { namespace = \"com.example.typography\" }")
            val font = File(temporaryDirectory, "Sample-Regular.ttf").apply { writeBytes(byteArrayOf(0, 1, 0, 0)) }
            val data = FontData("Sample", ModuleData("app", source.path), "com.example.typography")
                .updateNormalFont(3, font.path)

            val generated = File(FontUtil.makeFontFamilyFile(project, data))

            assertEquals(File(data.previewClassPath()).canonicalFile, generated.canonicalFile)
            assertTrue(generated.readText().contains("R.font.sample_normal"))
            assertTrue(File(data.saveFontPath, "sample_normal.ttf").readBytes().contentEquals(font.readBytes()))
        } finally {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            val editors = FileEditorManager.getInstance(project)
            editors.openFiles.forEach { editors.closeFile(it) }
            temporaryDirectory.deleteRecursively()
        }
    }
}
