package com.ibroadcast.firetv.data

import android.content.Context
import com.ibroadcast.firetv.BuildConfig
import java.io.File

class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("ibroadcast_firetv_prefs", Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, "library_cache.json")

    var clientId: String
        get() = prefs.getString(KEY_CLIENT_ID, null)?.takeIf { it.isNotBlank() }
            ?: BuildConfig.DEFAULT_CLIENT_ID
        set(value) {
            prefs.edit().putString(KEY_CLIENT_ID, value.trim()).apply()
        }

    var bitrate: BitrateOption
        get() {
            val saved = prefs.getString(KEY_BITRATE, BitrateOption.KBPS_320.name)
            return BitrateOption.entries.firstOrNull { it.name == saved } ?: BitrateOption.KBPS_320
        }
        set(value) {
            prefs.edit().putString(KEY_BITRATE, value.name).apply()
        }

    var albumSortOrder: AlbumSortOrder
        get() {
            val saved = prefs.getString(KEY_ALBUM_SORT, AlbumSortOrder.TITLE_ASC.name)
            return AlbumSortOrder.entries.firstOrNull { it.name == saved } ?: AlbumSortOrder.TITLE_ASC
        }
        set(value) {
            prefs.edit().putString(KEY_ALBUM_SORT, value.name).apply()
        }

    var artistSortOrder: ArtistSortOrder
        get() {
            val saved = prefs.getString(KEY_ARTIST_SORT, ArtistSortOrder.NAME_ASC.name)
            return ArtistSortOrder.entries.firstOrNull { it.name == saved } ?: ArtistSortOrder.NAME_ASC
        }
        set(value) {
            prefs.edit().putString(KEY_ARTIST_SORT, value.name).apply()
        }

    var trackSortOrder: TrackSortOrder
        get() {
            val saved = prefs.getString(KEY_TRACK_SORT, TrackSortOrder.TITLE_ASC.name)
            return TrackSortOrder.entries.firstOrNull { it.name == saved } ?: TrackSortOrder.TITLE_ASC
        }
        set(value) {
            prefs.edit().putString(KEY_TRACK_SORT, value.name).apply()
        }

    var libraryLastModified: String
        get() = prefs.getString(KEY_LIBRARY_LAST_MODIFIED, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_LIBRARY_LAST_MODIFIED, value).apply()
        }

    var autoVisualizerDelay: AutoVisualizerDelay
        get() {
            val saved = prefs.getString(KEY_AUTO_VIZ_DELAY, AutoVisualizerDelay.OFF.name)
            return AutoVisualizerDelay.entries.firstOrNull { it.name == saved } ?: AutoVisualizerDelay.OFF
        }
        set(value) {
            prefs.edit().putString(KEY_AUTO_VIZ_DELAY, value.name).apply()
        }

    fun saveTokens(tokenSet: TokenSet) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokenSet.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokenSet.refreshToken)
            .putLong(KEY_EXPIRES_AT, tokenSet.expiresAtMillis)
            .apply()
    }

    fun loadTokens(): TokenSet? {
        val access = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, "") ?: ""
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        return TokenSet(access, refresh, expiresAt)
    }

    fun saveAccountStatus(status: AccountStatus) {
        prefs.edit()
            .putString(KEY_USER_ID, status.userId)
            .putString(KEY_USER_TOKEN, status.userToken)
            .putString(KEY_STREAMING_SERVER, status.streamingServer)
            .putString(KEY_ARTWORK_SERVER, status.artworkServer)
            .apply()
    }

    fun loadAccountStatus(): AccountStatus? {
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val userToken = prefs.getString(KEY_USER_TOKEN, "") ?: ""
        val streaming = prefs.getString(KEY_STREAMING_SERVER, DEFAULT_STREAMING_SERVER)
            ?: DEFAULT_STREAMING_SERVER
        val artwork = prefs.getString(KEY_ARTWORK_SERVER, DEFAULT_ARTWORK_SERVER)
            ?: DEFAULT_ARTWORK_SERVER
        return AccountStatus(userId, userToken, streaming, artwork)
    }

    fun saveLibraryJson(rawJson: String) {
        runCatching { cacheFile.writeText(rawJson) }
    }

    fun loadLibraryJson(): String? {
        return runCatching {
            if (cacheFile.exists()) cacheFile.readText() else null
        }.getOrNull()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_TOKEN)
            .remove(KEY_STREAMING_SERVER)
            .remove(KEY_ARTWORK_SERVER)
            .remove(KEY_LIBRARY_LAST_MODIFIED)
            .apply()
        runCatching { cacheFile.delete() }
    }

    companion object {
        const val DEFAULT_STREAMING_SERVER = "https://streaming.ibroadcast.com"
        const val DEFAULT_ARTWORK_SERVER = "https://artwork.ibroadcast.com"

        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_TOKEN = "user_token"
        private const val KEY_STREAMING_SERVER = "streaming_server"
        private const val KEY_ARTWORK_SERVER = "artwork_server"
        private const val KEY_BITRATE = "bitrate"
        private const val KEY_ALBUM_SORT = "album_sort"
        private const val KEY_ARTIST_SORT = "artist_sort"
        private const val KEY_TRACK_SORT = "track_sort"
        private const val KEY_LIBRARY_LAST_MODIFIED = "library_last_modified"
        private const val KEY_AUTO_VIZ_DELAY = "auto_visualizer_delay"
    }
}
