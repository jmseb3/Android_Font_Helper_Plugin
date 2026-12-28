package com.wonddak.fonthelper.setting

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.util.FavoriteFontStorage
import com.wonddak.fonthelper.util.FontCachePaths

@State(
    name = "FontMatchSettings",
    storages = [Storage("FontMatchSettings.xml")]
)
class FontMatchSettingsService : PersistentStateComponent<FontMatchSettingsState> {

    private var state = FontMatchSettingsState()
    private val favoriteStorage by lazy {
        FavoriteFontStorage(FontCachePaths.favorites, FontCachePaths.legacyFavorites)
    }

    override fun getState(): FontMatchSettingsState = state

    override fun loadState(state: FontMatchSettingsState) {
        this.state = state
    }

    @Synchronized
    fun favorites(): List<FavoriteFont> = state.favoriteFonts

    @Synchronized
    fun saveFavorite(fontData: FontData): FavoriteFont {
        val favorite = favoriteStorage.save(fontData)
        state.favoriteFonts = state.favoriteFonts + favorite
        return favorite
    }

    @Synchronized
    fun applyFavorite(current: FontData, favorite: FavoriteFont): FontData {
        val saved = state.favoriteFonts.firstOrNull { it.id == favorite.id }
            ?: error("Favorite no longer exists.")
        return favoriteStorage.restore(current, saved)
    }

    @Synchronized
    fun deleteFavorite(favorite: FavoriteFont) {
        val saved = state.favoriteFonts.firstOrNull { it.id == favorite.id } ?: return
        favoriteStorage.delete(saved)
        state.favoriteFonts = state.favoriteFonts.filterNot { it.id == saved.id }
    }

    @Synchronized
    fun customWebsites(): List<FontWebsite> = state.customFontWebsites

    @Synchronized
    fun saveWebsite(previous: FontWebsite?, name: String, url: String) {
        require(name.isNotBlank()) { "Enter a website name." }
        require(FontWebsite.isValidUrl(url)) { "Enter a valid HTTP or HTTPS URL." }
        val website = FontWebsite(name.trim(), url.trim())
        val websites = state.customFontWebsites
        state.customFontWebsites = (if (previous == null) {
            websites + website
        } else {
            websites.map { if (it == previous) website else it }
        }).distinct()
    }

    @Synchronized
    fun deleteWebsite(website: FontWebsite) {
        state.customFontWebsites = state.customFontWebsites - website
    }

    companion object {

        fun getInstance(): FontMatchSettingsService =
            ApplicationManager.getApplication().getService(FontMatchSettingsService::class.java)
    }
}
