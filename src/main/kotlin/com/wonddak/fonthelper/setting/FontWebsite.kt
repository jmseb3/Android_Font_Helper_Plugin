package com.wonddak.fonthelper.setting

import java.net.URI

data class FontWebsite(
    var name: String = "",
    var url: String = "",
) {
    companion object {
        val builtIn: List<FontWebsite>
            get() = listOf(
                FontWebsite("Google Fonts", "https://fonts.google.com/"),
                FontWebsite("눈누 (Noonnu)", "https://noonnu.cc/"),
                FontWebsite("Font Squirrel", "https://www.fontsquirrel.com/"),
            )

        fun isValidUrl(url: String): Boolean {
            val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
            return !uri.host.isNullOrBlank() &&
                (uri.scheme.equals("https", ignoreCase = true) ||
                    uri.scheme.equals("http", ignoreCase = true))
        }
    }
}
