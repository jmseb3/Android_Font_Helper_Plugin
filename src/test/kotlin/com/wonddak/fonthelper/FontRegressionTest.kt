package com.wonddak.fonthelper

import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.FontType
import com.wonddak.fonthelper.model.ModuleData
import com.wonddak.fonthelper.setting.FontMatchSettingsState
import com.wonddak.fonthelper.util.*
import com.wonddak.fonthelper.widget.normalizeDroppedPath
import com.wonddak.fonthelper.widget.collectDroppedFontFiles
import com.wonddak.fonthelper.widget.projectRelativePath
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FontRegressionTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun outputPreviewUsesCanonicalProjectPathAndKeepsSiblingPathsAbsolute() {
        val root = temporary.newFolder("project")
        val alias = File(root, "src").apply { mkdir() }.resolve("..")
        val output = File(root.canonicalFile, "src/Sample.kt")
        val sibling = File(root.parentFile, "project-other/src/Sample.kt")

        assertEquals("./src/Sample.kt", projectRelativePath(alias.path, output.path))
        assertEquals(sibling.path, projectRelativePath(root.path, sibling.path))
    }

    @Test fun kotlinKeywordsAreEscapedInGeneratedCode() {
        val data = FontData("When", ModuleData("app", temporary.root.path), "com.example.object")
            .updateNormalFont(3, "Sample-Regular.ttf")

        val content = FontUtil.buildFontFamilyContent(data)
        assertTrue(content.contains("package com.example.`object`"))
        assertTrue(content.contains("val `when` = FontFamily("))
        assertTrue(content.contains("R.font.when_normal"))
    }

    @Test fun generationEligibilityExplainsEveryBlockingCondition() {
        val module = ModuleData("app", temporary.root.path)
        val empty = FontData()
        assertEquals("Select a module.", empty.generationIssue())
        val selected = empty.copy(selectedModule = module)
        assertEquals("Enter a font class name.", selected.generationIssue())
        assertFalse(selected.copy(fileName = "123Font").enabledOk())
        val named = selected.copy(fileName = "Sample")
        assertEquals("Enter a valid package name.", named.copy(packageName = "invalid-package").generationIssue())
        assertEquals("Add at least one font file.", named.generationIssue())
        val ready = named.updateNormalFont(3, "Sample-Regular.ttf")
        assertNull(ready.generationIssue())
        assertTrue(ready.enabledOk())
    }

    @Test fun copyingAnAlreadyGeneratedFontPreservesItsBytes() {
        val font = temporary.newFile("sample_normal.ttf").apply { writeText("font data") }
        FontUtil.copyFontFile(font.path, font.parent, font.name)
        assertEquals("font data", font.readText())
    }

    @Test fun replacingSameNamedFontInSameSlotUsesNewPath() {
        val original = FontData().updateNormalFont(3, "/first/Family-Regular.ttf")
        val replaced = original.updateNormalFont(3, "/second/Family-Regular.ttf")
        assertEquals("/second/Family-Regular.ttf", replaced.normalFontPath[3]?.path)
        assertEquals("family_normal.ttf", FontType.Normal("Family-Regular.TTF", 3).makeFontFileName("family"))
    }

    @Test fun differentFilesWithTheSameNameCanFillDifferentSlots() {
        val regular = File(temporary.newFolder("regular"), "Font.ttf").apply { createNewFile() }
        val italic = File(temporary.newFolder("italic"), "Font.ttf").apply { createNewFile() }
        val data = applyImportedFonts(
            FontData(),
            mapOf(FontSlotKey(false, 3) to regular, FontSlotKey(true, 3) to italic),
        )

        assertEquals(regular.path, data.normalFontPath[3]?.path)
        assertEquals(italic.path, data.italicFontPath[3]?.path)
        assertEquals(data, data.updateNormalFont(6, File(regular.parentFile, "./Font.ttf").path))
    }

    @Test fun dropDecodesFileUriAndRetainsAllVariants() {
        val font = temporary.newFile("My Font-Regular.ttf")
        assertEquals(font.path, font.toURI().toString().normalizeDroppedPath())
        val bold = temporary.newFile("My Font-Bold.ttf")
        val files = collectDroppedFontFiles(listOf(font.toURI().toString(), bold.path))
        val result = prepareZipImportResult(FontData(), files, FontMatchSettingsState()).updatedFontData
        assertEquals(2, result.totalFontPath.size)
        assertEquals(font.path, result.normalFontPath[3]?.path)
        assertEquals(bold.path, result.normalFontPath[6]?.path)
    }

    @Test fun droppingUnmatchedSingleFontUsesRegular() {
        val font = temporary.newFile("Custom.ttf")
        val files = collectDroppedFontFiles(listOf(font.path))
        val result = prepareZipImportResult(FontData(), files, FontMatchSettingsState(), "Font files", true)
        assertEquals(font.path, result.updatedFontData.normalFontPath[3]?.path)
    }

    @Test fun droppingConflictingFontsDoesNotChangeAssignmentsUntilApplied() {
        val regular = temporary.newFile("Family-Regular.ttf")
        val first = temporary.newFile("First-Bold.ttf")
        val second = temporary.newFile("Second-Bold.ttf")
        val files = collectDroppedFontFiles(listOf(regular.path, first.path, second.path))
        val current = FontData()
        val result = prepareZipImportResult(current, files, FontMatchSettingsState(), "Font files", true)
        assertEquals(current, result.updatedFontData)
        val conflict = result.conflictSelectionState!!
        assertEquals(setOf(first, second), conflict.conflicts.single().candidates.toSet())
        val applied = applyImportedFonts(conflict.currentFontData, mapOf(FontSlotKey(false, 6) to second))
        assertEquals(regular.path, applied.normalFontPath[3]?.path)
        assertEquals(second.path, applied.normalFontPath[6]?.path)
    }

    @Test fun androidNamespaceTakesPrecedenceAndIsImportedForOtherPackages() = runBlocking {
        val root = temporary.newFolder("app")
        File(root, "build.gradle.kts").writeText("android { namespace = \"com.example.app\" }")
        val source = File(root, "src/main").apply { mkdirs() }
        File(source, "AndroidManifest.xml").writeText("<manifest package=\"old.package\" />")
        val module = ModuleFinder.resolveModuleData("app", root)!!
        assertEquals("com.example.app", PackageNameResolver.resolve(module))
        val data = FontData("Sample", module, "com.example.fonts").updateNormalFont(3, "Sample-Regular.ttf")
        assertTrue(FontUtil.buildFontFamilyContent(data).contains("import com.example.app.R"))
    }

    @Test fun composeResourcePackageAndClassNameFollowConfiguration() {
        val root = temporary.newFolder("shared")
        File(root, "build.gradle.kts").writeText("""
            compose.resources {
                packageOfResClass = "custom.resources"
                nameOfResClass = "SharedRes"
            }
        """.trimIndent())
        File(root, "src/main").mkdirs()
        File(root, "src/commonMain").mkdirs()
        val module = ModuleFinder.resolveModuleData("ide.shared.commonMain", root)!!
        assertTrue(module.isCMP)
        val data = FontData("Sample", module).updateNormalFont(3, "Sample-Regular.ttf")
        val content = FontUtil.buildFontFamilyContent(data)
        assertTrue(content.contains("import custom.resources.SharedRes as Res"))
        assertTrue(content.contains("import custom.resources.sample_normal"))
    }

    @Test fun composeDefaultPackageUsesGradleRootAndModuleName() {
        val root = temporary.newFolder("project")
        File(root, "settings.gradle.kts").writeText("rootProject.name = \"Example-App\"")
        val moduleDir = File(root, "feature/shared").apply { mkdirs() }
        File(moduleDir, "build.gradle.kts").writeText("")
        val source = File(moduleDir, "src/commonMain").apply { mkdirs() }
        val module = ModuleData("ide.module.commonMain", source.path, true)
        assertEquals("example_app.feature.shared.generated.resources", resolveComposeResourceClass(module).packageName)
    }

    @Test fun googleManifestIgnoresNonFontsAndKeepsRealConflicts() {
        val refs = listOf(
            GoogleFontFileRef("Family-Regular.txt", "https://example.org/license"),
            GoogleFontFileRef("static/Family-Regular.ttf", "https://example.org/font1"),
            GoogleFontFileRef("other/Family-Regular.ttf", "https://example.org/font2"),
        )
        val result = prepareGoogleFontSelectionResult("Family", refs, FontMatchSettingsState())
        assertEquals(refs.drop(1).toSet(), result.selectionState!!.conflictCandidatesBySlot.values.single().toSet())
    }

    @Test fun zipImportsOnlyFontsAndPreservesDuplicateEntryNames() = runBlocking {
        val zip = temporary.newFile("fonts.zip")
        ZipOutputStream(zip.outputStream()).use { stream ->
            listOf("one/Foo-Regular.ttf", "two/Foo-Regular.ttf", "README.txt").forEach {
                stream.putNextEntry(ZipEntry(it))
                stream.write(it.toByteArray())
                stream.closeEntry()
            }
        }
        val fonts = GoogleFontsUtil.importFontsFromZip(zip)
        try {
            assertEquals(2, fonts.size)
            assertEquals(2, fonts.map { it.readText() }.distinct().size)
            assertEquals(2, prepareZipImportResult(FontData(), fonts, FontMatchSettingsState())
                .conflictSelectionState!!.conflicts.single().candidates.size)
        } finally {
            fonts.first().parentFile.parentFile.deleteRecursively()
        }
    }

    @Test fun cacheIdentityIncludesDownloadUrl() {
        assertNotEquals(GoogleFontsUtil.cacheKey("Family\nhttps://example.org/v1"),
            GoogleFontsUtil.cacheKey("Family\nhttps://example.org/v2"))
        assertFalse(GoogleFontsUtil.isManagedDownloadedFile("/other/fonthelper-google-fonts-cache/font.ttf"))
    }
}
