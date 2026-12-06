package com.ibroadcast.firetv.data

import kotlin.math.abs
import kotlin.random.Random

/**
 * Official iBroadcast server-side mood keys (from help.ibroadcast.com/developer/components/playlists).
 */
enum class RadioMood(
    val apiKey: String,
    val title: String,
    val tagline: String,
) {
    HAPPY("happy", "Happy", "Upbeat & feel-good tracks"),
    PARTY("party", "Party", "Anthems & party energy"),
    DANCE("dance", "Dance", "Club, grooves & dance beats"),
    RELAXED("relaxed", "Relaxed", "Calm, smooth & easygoing"),
    WORKOUT("workout", "Workout", "High-energy driving tracks"),
    CHILL("chill", "Chill", "Laid-back, mellow & ambient"),
}

sealed interface RadioSeed {
    val title: String
    val subtitle: String
    val artworkId: String?

    data class TrackSeed(val track: Track) : RadioSeed {
        override val title: String = "${track.title} Radio"
        override val subtitle: String = buildString {
            append(track.artistName)
            if (track.genre.isNotBlank()) append(" • ${track.genre}")
            if (track.year > 0) append(" • ${track.year}")
        }
        override val artworkId: String? = track.artworkId
    }

    data class ArtistSeed(val artist: Artist) : RadioSeed {
        override val title: String = "${artist.name} Radio"
        override val subtitle: String = "iBroadcast similar tracks"
        override val artworkId: String? = artist.artworkId
    }

    data class AlbumSeed(val album: Album) : RadioSeed {
        override val title: String = "${album.name} Radio"
        override val subtitle: String = buildString {
            append(album.artistName)
            if (album.year > 0) append(" • ${album.year}")
        }
        override val artworkId: String? = album.artworkId
    }

    data class GenreSeed(val genre: GenreGroup) : RadioSeed {
        override val title: String = "${genre.name} Radio"
        override val subtitle: String = "${genre.trackIds.size} tracks in genre"
        override val artworkId: String? = genre.artworkId
    }

    data class DecadeSeed(val decade: Int, val trackCount: Int, override val artworkId: String?) : RadioSeed {
        override val title: String = "${decade}s Radio"
        override val subtitle: String = "$trackCount tracks from the ${decade}s"
    }

    data class MoodSeed(val mood: RadioMood, override val artworkId: String?) : RadioSeed {
        override val title: String = "${mood.title} Radio"
        override val subtitle: String = mood.tagline
    }

    data class LibraryMixSeed(override val artworkId: String?) : RadioSeed {
        override val title: String = "Random Library Radio"
        override val subtitle: String = "Server-shuffled tracks across your library"
    }
}

data class RadioStationPreset(
    val id: String,
    val seed: RadioSeed,
    val category: String,
)

object RadioEngine {

    fun buildPresets(library: LibraryData): List<RadioStationPreset> {
        val presets = ArrayList<RadioStationPreset>()
        val artPool = library.albums.mapNotNull { it.artworkId }.distinct()

        // 1. Official iBroadcast Server Moods (happy, party, dance, relaxed, workout, chill)
        RadioMood.entries.forEachIndexed { idx, mood ->
            val art = artPool.getOrNull(idx % artPool.size.coerceAtLeast(1))
            presets.add(
                RadioStationPreset(
                    id = "mood_${mood.apiKey}",
                    seed = RadioSeed.MoodSeed(mood, art),
                    category = "iBroadcast Moods",
                )
            )
        }

        // 2. Official Server Random Tracks + Decades
        presets.add(
            RadioStationPreset(
                id = "mix_random",
                seed = RadioSeed.LibraryMixSeed(artPool.firstOrNull()),
                category = "Mixes & Decades",
            )
        )

        val decadeGroups = library.tracks.values
            .filter { it.year in 1950..2035 }
            .groupBy { (it.year / 10) * 10 }
            .filter { it.value.size >= 20 }
            .entries
            .sortedByDescending { it.key }

        for ((decade, tracks) in decadeGroups) {
            val art = tracks.firstOrNull { it.artworkId != null }?.artworkId
            presets.add(
                RadioStationPreset(
                    id = "decade_$decade",
                    seed = RadioSeed.DecadeSeed(decade, tracks.size, art),
                    category = "Mixes & Decades",
                )
            )
        }

        // 3. Top Genre Radios
        for (genre in library.genres.take(14)) {
            presets.add(
                RadioStationPreset(
                    id = "genre_${genre.name.lowercase()}",
                    seed = RadioSeed.GenreSeed(genre),
                    category = "Genre Radios",
                )
            )
        }

        // 4. Top Album Artist Radios
        val topArtists = library.albumArtists
            .filter { it.id != IBroadcastApi.VARIOUS_ARTISTS_ID && it.trackIds.size >= 5 }
            .sortedWith(compareByDescending<Artist> { it.albumIds.size }.thenByDescending { it.trackIds.size })
            .take(14)

        for (artist in topArtists) {
            presets.add(
                RadioStationPreset(
                    id = "artist_${artist.id}",
                    seed = RadioSeed.ArtistSeed(artist),
                    category = "Artist Radios",
                )
            )
        }

        return presets
    }

    /**
     * Local fallback generator (used for Decade/Genre radios or if the server returns empty).
     */
    fun generateLocalFallback(
        library: LibraryData,
        seed: RadioSeed,
        count: Int = 80,
        excludeTrackIds: Set<String> = emptySet(),
    ): List<Track> {
        val candidates = library.tracks.values.filter { it.id !in excludeTrackIds }
        if (candidates.isEmpty()) return emptyList()
        val rng = Random(System.currentTimeMillis())

        val filtered = when (seed) {
            is RadioSeed.DecadeSeed -> candidates.filter { it.year in seed.decade..(seed.decade + 9) }
            is RadioSeed.GenreSeed -> candidates.filter { t ->
                t.genres.any { it.equals(seed.genre.name, ignoreCase = true) }
            }
            is RadioSeed.TrackSeed -> {
                val genres = seed.track.genres.map { it.lowercase() }.toSet()
                candidates.filter { t ->
                    t.id != seed.track.id && (
                        t.artistId == seed.track.artistId ||
                            t.genres.any { it.lowercase() in genres } ||
                            (seed.track.year > 1900 && t.year > 1900 && abs(t.year - seed.track.year) <= 5)
                        )
                }
            }
            is RadioSeed.ArtistSeed -> {
                val artistTracks = seed.artist.trackIds.mapNotNull { library.tracks[it] }
                val genres = artistTracks.flatMap { it.genres }.map { it.lowercase() }.toSet()
                candidates.filter { t ->
                    t.artistId == seed.artist.id || t.genres.any { it.lowercase() in genres }
                }
            }
            is RadioSeed.AlbumSeed -> {
                val albumTracks = seed.album.trackIds.mapNotNull { library.tracks[it] }
                val genres = albumTracks.flatMap { it.genres }.map { it.lowercase() }.toSet()
                candidates.filter { t -> t.genres.any { it.lowercase() in genres } }
            }
            else -> candidates
        }.ifEmpty { candidates }

        val result = ArrayList<Track>(count)
        if (seed is RadioSeed.TrackSeed && seed.track.id !in excludeTrackIds) {
            result.add(seed.track)
        }
        val recentArtists = ArrayDeque<String>()
        for (track in filtered.shuffled(rng)) {
            if (result.size >= count) break
            val aKey = track.artistId ?: track.artistName
            if (aKey in recentArtists && filtered.size > 15) continue
            result.add(track)
            recentArtists.addLast(aKey)
            if (recentArtists.size > 4) recentArtists.removeFirst()
        }
        return result
    }
}
