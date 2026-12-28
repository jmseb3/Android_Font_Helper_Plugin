package com.wonddak.fonthelper

import com.intellij.util.xmlb.XmlSerializer
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.ModuleData
import com.wonddak.fonthelper.setting.FontMatchSettingsState
import com.wonddak.fonthelper.setting.FontMatchSettingsService
import com.wonddak.fonthelper.setting.FontWebsite
import com.wonddak.fonthelper.util.FavoriteFontStorage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FavoriteFontTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun savedFontSurvivesSourceDeletionAndRestoresProjectSettings() {
        val regular = temporary.newFile("Family-Regular.ttf").apply { writeText("regular") }
        val italic = temporary.newFile("Family-Italic.otf").apply { writeText("italic") }
        val storage = FavoriteFontStorage(temporary.newFolder("favorites").toPath())
        val favorite = storage.save(FontData("Family").updateNormalFont(3, regular.path).updateItalicFont(3, italic.path))
        regular.delete()
        italic.delete()

        val current = FontData("Old", ModuleData("target", temporary.root.path, true), "example.target", true)
            .updateNormalFont(6, "Old-Bold.ttf")
        val restored = storage.restore(current, favorite)
        try {
            assertEquals("Family", restored.fileName)
            assertEquals(current.selectedModule, restored.selectedModule)
            assertEquals(current.packageName, restored.packageName)
            assertEquals(current.useKotlinPath, restored.useKotlinPath)
            assertNull(restored.normalFontPath[6])
            assertEquals("regular", File(restored.normalFontPath[3]!!.path).readText())
            assertEquals("italic", File(restored.italicFontPath[3]!!.path).readText())
            storage.delete(favorite)
            assertEquals("regular", File(restored.normalFontPath[3]!!.path).readText())
        } finally {
            File(restored.normalFontPath[3]!!.path).parentFile.parentFile.deleteRecursively()
        }
    }

    @Test fun identicalFileNamesAcrossFavoritesAreIsolated() {
        val first = File(temporary.newFolder("first"), "Family-Regular.ttf").apply { writeText("first") }
        val second = File(temporary.newFolder("second"), "Family-Regular.ttf").apply { writeText("second") }
        val root = temporary.newFolder("favorites")
        val storage = FavoriteFontStorage(root.toPath())
        val firstFavorite = storage.save(FontData("Family").updateNormalFont(3, first.path))
        val secondFavorite = storage.save(FontData("Family").updateNormalFont(3, second.path))
        assertNotEquals(firstFavorite.id, secondFavorite.id)
        storage.delete(firstFavorite)
        assertFalse(File(root, firstFavorite.id).exists())
        assertEquals("second", File(root, "${secondFavorite.id}/normal-3/Family-Regular.ttf").readText())
        assertEquals("first", first.readText())
    }

    @Test fun failedSaveRemovesPartialFavorite() {
        val source = temporary.newFile("Family-Regular.ttf").apply { writeText("regular") }
        val root = temporary.newFolder("favorites")
        val storage = FavoriteFontStorage(root.toPath())
        val data = FontData("Family").updateNormalFont(3, source.path).updateItalicFont(3, "missing.otf")
        assertTrue(runCatching { storage.save(data) }.isFailure)
        assertTrue(root.listFiles()!!.isEmpty())
    }

    @Test fun settingsRoundTripAndOldSettingsKeepDefaults() {
        val source = temporary.newFile("Family-Regular.ttf").apply { writeText("regular") }
        val storage = FavoriteFontStorage(temporary.newFolder("favorites").toPath())
        val favorite = storage.save(FontData("Family").updateNormalFont(3, source.path))
        val old = FontMatchSettingsState(regularKeywords = listOf("-custom"))
        val oldRestored = XmlSerializer.deserialize(XmlSerializer.serialize(old), FontMatchSettingsState::class.java)
        assertEquals(listOf("-custom"), oldRestored.regularKeywords)
        assertTrue(oldRestored.favoriteFonts.isEmpty())
        assertTrue(oldRestored.customFontWebsites.isEmpty())
        val current = old.copy(favoriteFonts = listOf(favorite), customFontWebsites = listOf(FontWebsite("Example", "https://example.org/fonts")))
        val restored = XmlSerializer.deserialize(XmlSerializer.serialize(current), FontMatchSettingsState::class.java)
        assertEquals(current, restored)
    }

    @Test fun websiteUrlsRequireHttpOrHttpsAndHost() {
        listOf("https://example.org/fonts", "http://localhost:8080", "HTTPS://example.org").forEach {
            assertTrue(it, FontWebsite.isValidUrl(it))
        }
        listOf("", "example.org", "file:///tmp/font.ttf", "javascript:alert(1)", "https:example.org", "https://", "http://bad host").forEach {
            assertFalse(it, FontWebsite.isValidUrl(it))
        }
        assertEquals(3, FontWebsite.builtIn.size)
        assertTrue(FontWebsite.builtIn.all { FontWebsite.isValidUrl(it.url) })
    }

    @Test fun customWebsitesCanBeAddedEditedDeletedAndReloaded() {
        val service = FontMatchSettingsService()
        service.saveWebsite(null, " Example ", " https://example.org/fonts ")
        service.saveWebsite(null, "Example", "https://example.org/fonts")
        assertEquals(listOf(FontWebsite("Example", "https://example.org/fonts")), service.customWebsites())
        val original = service.customWebsites().single()
        service.saveWebsite(original, "Updated", "http://example.org/new")
        val updated = FontWebsite("Updated", "http://example.org/new")
        assertEquals(listOf(updated), service.customWebsites())
        assertTrue(runCatching { service.saveWebsite(null, "Invalid", "file:///tmp") }.isFailure)

        val reloaded = FontMatchSettingsService()
        reloaded.loadState(XmlSerializer.deserialize(XmlSerializer.serialize(service.state), FontMatchSettingsState::class.java))
        assertEquals(listOf(updated), reloaded.customWebsites())
        reloaded.deleteWebsite(updated)
        assertTrue(reloaded.customWebsites().isEmpty())
        assertEquals(3, FontWebsite.builtIn.size)
    }

    @Test fun legacyFavoritesMigrateAndSurviveDownloadCacheRemoval() {
        val legacy = temporary.newFolder("fonthelper-favorites")
        val common = temporary.newFolder("fonthelper-cache")
        val source = temporary.newFile("Family-Regular.ttf").apply { writeText("font data") }
        val favorite = FavoriteFontStorage(legacy.toPath()).save(FontData("Family").updateNormalFont(3, source.path))
        val storage = FavoriteFontStorage(File(common, "favorites").toPath(), legacy.toPath())
        val restored = storage.restore(FontData(), favorite)
        assertTrue(File(restored.normalFontPath[3]!!.path).canonicalPath.startsWith(File(common, "downloads").canonicalPath))
        assertFalse(File(legacy, favorite.id).exists())
        File(common, "downloads").deleteRecursively()
        source.delete()
        val restoredAgain = storage.restore(FontData(), favorite)
        assertEquals("font data", File(restoredAgain.normalFontPath[3]!!.path).readText())
        assertTrue(File(common, "favorites/${favorite.id}").isDirectory)
    }
}
