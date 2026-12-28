package com.wonddak.fonthelper.setting

data class FavoriteFont(
    var id: String = "",
    var className: String = "",
    var files: List<FavoriteFontFile> = emptyList(),
)

data class FavoriteFontFile(
    var fileName: String = "",
    var weight: Int = 0,
    var italic: Boolean = false,
)
