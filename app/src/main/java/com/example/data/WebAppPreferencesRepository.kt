package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppAccentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.webAppDataStore: DataStore<Preferences> by preferencesDataStore(name = "riskpedia_settings")

object SiteConstants {
    const val HOME_URL = "https://getriskpedia.com/"
    const val APP_TITLE = "RiskPedia"
}

data class SiteBookmark(
    val title: String,
    val url: String
)

data class WebAppConfig(
    val homeUrl: String = SiteConstants.HOME_URL,
    val appTitle: String = SiteConstants.APP_TITLE,
    val accentTheme: AppAccentTheme = AppAccentTheme.AEGEAN,
    val isFullscreenMode: Boolean = false,
    val isDesktopMode: Boolean = false,
    val openExternalLinksInBrowser: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    val bookmarks: List<SiteBookmark> = emptyList()
)

class WebAppPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val FULLSCREEN_MODE = booleanPreferencesKey("fullscreen_mode")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val EXTERNAL_LINKS_BROWSER = booleanPreferencesKey("external_links_browser")
        val PINCH_ZOOM_ENABLED = booleanPreferencesKey("pinch_zoom_enabled")
        val BOOKMARKS_RAW = stringPreferencesKey("bookmarks_raw")
    }

    val configFlow: Flow<WebAppConfig> = context.webAppDataStore.data.map { prefs ->
        WebAppConfig(
            homeUrl = SiteConstants.HOME_URL,
            appTitle = SiteConstants.APP_TITLE,
            accentTheme = AppAccentTheme.fromId(prefs[Keys.ACCENT_THEME]),
            isFullscreenMode = prefs[Keys.FULLSCREEN_MODE] ?: false,
            isDesktopMode = prefs[Keys.DESKTOP_MODE] ?: false,
            openExternalLinksInBrowser = prefs[Keys.EXTERNAL_LINKS_BROWSER] ?: true,
            pinchZoomEnabled = prefs[Keys.PINCH_ZOOM_ENABLED] ?: true,
            bookmarks = decodeBookmarks(prefs[Keys.BOOKMARKS_RAW].orEmpty())
        )
    }

    suspend fun updateAccentTheme(theme: AppAccentTheme) {
        context.webAppDataStore.edit { prefs ->
            prefs[Keys.ACCENT_THEME] = theme.id
        }
    }

    suspend fun updateFullscreenMode(enabled: Boolean) {
        context.webAppDataStore.edit { prefs ->
            prefs[Keys.FULLSCREEN_MODE] = enabled
        }
    }

    suspend fun updateDesktopMode(enabled: Boolean) {
        context.webAppDataStore.edit { prefs ->
            prefs[Keys.DESKTOP_MODE] = enabled
        }
    }

    suspend fun updateOpenExternalLinksInBrowser(enabled: Boolean) {
        context.webAppDataStore.edit { prefs ->
            prefs[Keys.EXTERNAL_LINKS_BROWSER] = enabled
        }
    }

    suspend fun updatePinchZoomEnabled(enabled: Boolean) {
        context.webAppDataStore.edit { prefs ->
            prefs[Keys.PINCH_ZOOM_ENABLED] = enabled
        }
    }

    suspend fun addBookmark(bookmark: SiteBookmark) {
        context.webAppDataStore.edit { prefs ->
            val current = decodeBookmarks(prefs[Keys.BOOKMARKS_RAW].orEmpty())
            if (current.none { it.url == bookmark.url }) {
                val updated = listOf(bookmark) + current
                prefs[Keys.BOOKMARKS_RAW] = encodeBookmarks(updated.take(25))
            }
        }
    }

    suspend fun removeBookmark(url: String) {
        context.webAppDataStore.edit { prefs ->
            val current = decodeBookmarks(prefs[Keys.BOOKMARKS_RAW].orEmpty())
            val updated = current.filterNot { it.url == url }
            prefs[Keys.BOOKMARKS_RAW] = encodeBookmarks(updated)
        }
    }

    private fun encodeBookmarks(bookmarks: List<SiteBookmark>): String {
        return bookmarks.joinToString(separator = "\n") { item ->
            val safeTitle = item.title.replace("\n", " ").replace("\t", " ").trim()
            val safeUrl = item.url.replace("\n", "").replace("\t", "").trim()
            "$safeTitle\t$safeUrl"
        }
    }

    private fun decodeBookmarks(raw: String): List<SiteBookmark> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("\t", limit = 2)
                if (parts.size == 2 && UrlSanitizer.isWebUrl(parts[1])) {
                    SiteBookmark(
                        title = parts[0].ifBlank { UrlSanitizer.extractDisplayHost(parts[1]) },
                        url = parts[1]
                    )
                } else {
                    null
                }
            }
            .toList()
    }
}
