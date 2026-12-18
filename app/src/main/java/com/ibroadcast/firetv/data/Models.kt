package com.ibroadcast.firetv.data

data class TokenSet(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMillis: Long,
) {
    val isExpired: Boolean
        get() = System.currentTimeMillis() >= (expiresAtMillis - 60_000L)
}

data class DeviceCodeResponse(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String?,
    val intervalSeconds: Int,
    val expiresInSeconds: Int,
)

data class AccountStatus(
    val userId: String,
    val userToken: String,
    val streamingServer: String,
    val artworkServer: String,
    val lastModified: String = "",
)

data class Track(
    val id: String,
    val title: String,
    val artistId: String?,
    val artistName: String,
    val albumId: String?,
    val albumName: String,
    val trackNumber: Int,
    val lengthSeconds: Int,
    val filePath: String,
    val artworkId: String?,
    val year: Int,
    val genre: String,
    val genres: List<String>,
    val uploadedOn: String,
    val plays: Int,
    val rating: Int,
)

data class Album(
    val id: String,
    val name: String,
    val artistId: String?,
    val artistName: String,
    val trackIds: List<String>,
    val year: Int,
    val disc: Int,
    val rating: Int,
    val artworkId: String?,
    val latestUploadedOn: String,
    val totalDurationSeconds: Int,
    val totalPlays: Int,
    val genre: String,
    val isVariousArtists: Boolean,
)

data class Artist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val albumIds: List<String>,
    val artworkId: String?,
    val isAlbumArtist: Boolean,
    val latestUploadedOn: String,
    val totalPlays: Int,
)

data class Playlist(
    val id: String,
    val name: String,
    val description: String,
    val trackIds: List<String>,
    val artworkId: String?,
    val isSystem: Boolean,
)

data class GenreGroup(
    val name: String,
    val trackIds: List<String>,
    val albumIds: List<String>,
    val artworkId: String?,
)

data class TagGroup(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val artworkId: String?,
)

data class LibraryData(
    val tracks: Map<String, Track>,
    val albums: List<Album>,
    val albumArtists: List<Artist>,
    val allArtists: List<Artist>,
    val playlists: List<Playlist>,
    val genres: List<GenreGroup>,
    val tags: List<TagGroup> = emptyList(),
    val lastModified: String = "",
) {
    val allTracksSorted: List<Track> by lazy {
        tracks.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
    }

    val recentlyAddedAlbums: List<Album> by lazy {
        albums.sortedByDescending { it.latestUploadedOn }.take(24)
    }

    val topPlayedTracks: List<Track> by lazy {
        tracks.values.filter { it.plays > 0 }.sortedByDescending { it.plays }.take(40)
    }
}

enum class BitrateOption(val segment: String, val label: String, val numericPref: Int?) {
    KBPS_96("96", "96 kbps", 96),
    KBPS_128("128", "128 kbps", 128),
    KBPS_192("192", "192 kbps", 192),
    KBPS_256("256", "256 kbps", 256),
    KBPS_320("320", "320 kbps", 320),
    ORIGINAL("orig", "Original", null),
}

enum class AlbumSortOrder(val label: String, val supportsAlphaJump: Boolean = false) {
    TITLE_ASC("Title A–Z", supportsAlphaJump = true),
    TITLE_DESC("Title Z–A"),
    ARTIST_ASC("Album Artist", supportsAlphaJump = true),
    YEAR_DESC("Year (Newest)"),
    YEAR_ASC("Year (Oldest)"),
    RECENTLY_ADDED("Recently Added"),
    MOST_PLAYED("Most Played"),
    RATING_DESC("Rating"),
}

enum class ArtistSortOrder(val label: String, val supportsAlphaJump: Boolean = false) {
    NAME_ASC("Name A–Z", supportsAlphaJump = true),
    NAME_DESC("Name Z–A"),
    MOST_ALBUMS("Most Albums"),
    MOST_TRACKS("Most Tracks"),
    RECENTLY_ADDED("Recently Added"),
}

enum class TrackSortOrder(val label: String, val supportsAlphaJump: Boolean = false) {
    TITLE_ASC("Title A–Z", supportsAlphaJump = true),
    ARTIST_ASC("Artist A–Z", supportsAlphaJump = true),
    RECENTLY_ADDED("Recently Added"),
    MOST_PLAYED("Most Played"),
    RATING_DESC("Rating"),
}

enum class RepeatModeOption(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One"),
}

enum class AutoVisualizerDelay(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SEC_15(15, "15 sec"),
    SEC_30(30, "30 sec"),
    SEC_60(60, "60 sec"),
}

fun String.sortKeyIgnoringArticle(): String {
    val trimmed = trim()
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("the ") && trimmed.length > 4 -> trimmed.substring(4).trimStart()
        lower.startsWith("a ") && trimmed.length > 2 -> trimmed.substring(2).trimStart()
        lower.startsWith("an ") && trimmed.length > 3 -> trimmed.substring(3).trimStart()
        else -> trimmed
    }
}

fun String.alphaBucket(): Char {
    val c = sortKeyIgnoringArticle().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c in 'A'..'Z') c else '#'
}
