package com.ibroadcast.firetv.data

import android.os.Build
import com.ibroadcast.firetv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class IBroadcastApi(
    private val tokenStore: TokenStore,
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    // --- OAuth 2.0 Device Code Flow ---

    suspend fun requestDeviceCode(clientId: String): DeviceCodeResponse = withContext(Dispatchers.IO) {
        val url = "$OAUTH_BASE/device/code".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId.trim())
            .addQueryParameter("scope", SCOPES)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Device code request failed (${resp.code}): $body")
            }
            val json = JSONObject(body)
            DeviceCodeResponse(
                deviceCode = json.getString("device_code"),
                userCode = json.getString("user_code"),
                verificationUri = json.optString("verification_uri", "$OAUTH_BASE/device"),
                verificationUriComplete = json.optString("verification_uri_complete").takeIf { it.isNotBlank() },
                intervalSeconds = json.optInt("interval", 5).coerceAtLeast(1),
                expiresInSeconds = json.optInt("expires_in", 600),
            )
        }
    }

    suspend fun pollForDeviceToken(
        clientId: String,
        deviceCode: DeviceCodeResponse,
    ): TokenSet = withContext(Dispatchers.IO) {
        var intervalSec = deviceCode.intervalSeconds
        val deadline = System.currentTimeMillis() + deviceCode.expiresInSeconds * 1000L

        while (System.currentTimeMillis() < deadline) {
            delay(intervalSec * 1000L)

            val form = FormBody.Builder()
                .add("grant_type", "device_code")
                .add("client_id", clientId.trim())
                .add("device_code", deviceCode.deviceCode)
                .build()

            val request = Request.Builder()
                .url("$OAUTH_BASE/token")
                .header("User-Agent", USER_AGENT)
                .post(form)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (resp.isSuccessful && json != null && json.has("access_token")) {
                    val tokenSet = parseTokenResponse(json, fallbackRefresh = "")
                    tokenStore.saveTokens(tokenSet)
                    return@withContext tokenSet
                }

                when (val err = json?.optString("error").orEmpty()) {
                    "authorization_pending" -> Unit
                    "slow_down" -> intervalSec = (intervalSec + 2).coerceAtLeast(deviceCode.intervalSeconds + 2)
                    else -> {
                        val desc = json?.optString("error_description").orEmpty()
                        val msg = if (desc.isNotBlank()) "$err: $desc" else err.ifBlank { "HTTP ${resp.code}" }
                        throw IOException(msg)
                    }
                }
            }
        }
        throw IOException("Activation code timed out. Please try again.")
    }

    suspend fun ensureValidAccessToken(): String = withContext(Dispatchers.IO) {
        val current = tokenStore.loadTokens()
            ?: throw IOException("Not signed in")
        if (!current.isExpired) {
            return@withContext current.accessToken
        }
        refreshTokens(current).accessToken
    }

    private fun refreshTokens(current: TokenSet): TokenSet {
        val clientId = tokenStore.clientId
        if (current.refreshToken.isBlank() || clientId.isBlank()) {
            throw IOException("Session expired. Please sign in again.")
        }
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("client_id", clientId)
            .add("refresh_token", current.refreshToken)
            .build()

        val request = Request.Builder()
            .url("$OAUTH_BASE/token")
            .header("User-Agent", USER_AGENT)
            .post(form)
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("Token refresh failed (${resp.code}): $body")
            }
            val tokenSet = parseTokenResponse(JSONObject(body), fallbackRefresh = current.refreshToken)
            tokenStore.saveTokens(tokenSet)
            return tokenSet
        }
    }

    private fun parseTokenResponse(json: JSONObject, fallbackRefresh: String): TokenSet {
        val expiresIn = json.optLong("expires_in", 3600L)
        return TokenSet(
            accessToken = json.getString("access_token"),
            refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() } ?: fallbackRefresh,
            expiresAtMillis = System.currentTimeMillis() + expiresIn * 1000L,
        )
    }

    suspend fun revokeCurrentToken() = withContext(Dispatchers.IO) {
        val refreshToken = tokenStore.loadTokens()?.refreshToken.orEmpty()
        val clientId = tokenStore.clientId
        if (refreshToken.isBlank() || clientId.isBlank()) return@withContext

        val form = FormBody.Builder()
            .add("refresh_token", refreshToken)
            .add("client_id", clientId)
            .build()

        val request = Request.Builder()
            .url("$OAUTH_BASE/revoke")
            .header("User-Agent", USER_AGENT)
            .post(form)
            .build()

        runCatching { httpClient.newCall(request).execute().close() }
    }

    // --- Status, Bitrate, History & Library ---

    suspend fun fetchAccountStatus(): AccountStatus = withContext(Dispatchers.IO) {
        val raw = postJsonApi("https://api.ibroadcast.com/status", "status")
        val json = JSONObject(raw)
        val user = json.optJSONObject("user")
        val settings = json.optJSONObject("settings")
        val statusObj = json.optJSONObject("status")

        val status = AccountStatus(
            userId = user?.optString("id").orEmpty(),
            userToken = user?.optString("token").orEmpty(),
            streamingServer = settings?.optString("streaming_server")
                ?.takeIf { it.isNotBlank() }
                ?.trimEnd('/')
                ?: TokenStore.DEFAULT_STREAMING_SERVER,
            artworkServer = settings?.optString("artwork_server")
                ?.takeIf { it.isNotBlank() }
                ?.trimEnd('/')
                ?: TokenStore.DEFAULT_ARTWORK_SERVER,
            lastModified = statusObj?.optString("lastmodified").orEmpty(),
        )
        tokenStore.saveAccountStatus(status)
        status
    }

    suspend fun fetchBitratePreference(): BitrateOption? = withContext(Dispatchers.IO) {
        val raw = postJsonApi("https://api.ibroadcast.com/getbitratepref", "getbitratepref")
        val json = JSONObject(raw)
        val br = json.optInt("bitrate", -1)
        BitrateOption.entries.firstOrNull { it.numericPref == br }
    }

    suspend fun setBitratePreference(option: BitrateOption) = withContext(Dispatchers.IO) {
        val num = option.numericPref ?: return@withContext
        postJsonApi(
            url = "https://api.ibroadcast.com/setbitratepref",
            mode = "setbitratepref",
            extraFields = mapOf("bitrate" to num),
        )
    }

    // --- Official iBroadcast Server-Side Radio / Similarity / Random Tracks ---

    suspend fun fetchRandomTrackIds(): List<String> = withContext(Dispatchers.IO) {
        val raw = postJsonApi("https://api.ibroadcast.com/random_tracks", "random_tracks")
        JSONObject(raw).optIdList("tracks")
    }

    suspend fun generateServerMoodTrackIds(moodKey: String): List<String> = withContext(Dispatchers.IO) {
        generateEphemeralPlaylistTracks(mapOf("mood" to moodKey))
    }

    suspend fun generateServerSeedTrackIds(seedTrackId: String): List<String> = withContext(Dispatchers.IO) {
        val seedNum = seedTrackId.toLongOrNull() ?: return@withContext emptyList()
        generateEphemeralPlaylistTracks(mapOf("seed" to seedNum))
    }

    /**
     * Uses iBroadcast's official server-side createplaylist similarity/mood generator,
     * immediately deletes the temporary playlist so the user's playlists stay clean,
     * and returns the server-curated track IDs.
     */
    private suspend fun generateEphemeralPlaylistTracks(seedParam: Map<String, Any>): List<String> {
        val fields = LinkedHashMap<String, Any>().apply {
            put("name", "_tv_radio_${System.currentTimeMillis()}")
            put("description", "Temporary TV radio queue")
            put("make_public", false)
            putAll(seedParam)
        }
        val raw = postJsonApi("https://api.ibroadcast.com/createplaylist", "createplaylist", fields)
        val json = JSONObject(raw)
        val tracks = json.optIdList("tracks")
        val playlistId = json.optLong("playlist_id", -1L)
        if (playlistId > 0L) {
            runCatching {
                postJsonApi(
                    url = "https://api.ibroadcast.com/deleteplaylist",
                    mode = "deleteplaylist",
                    extraFields = mapOf("playlist" to playlistId),
                )
            }
        }
        return tracks
    }

    suspend fun saveTracksAsPlaylist(
        name: String,
        description: String,
        trackIds: List<String>,
    ): Boolean = withContext(Dispatchers.IO) {
        val idArray = JSONArray()
        trackIds.mapNotNull { it.toLongOrNull() }.forEach { idArray.put(it) }
        val fields = mapOf<String, Any>(
            "name" to name,
            "description" to description,
            "make_public" to false,
            "tracks" to idArray,
        )
        val raw = postJsonApi("https://api.ibroadcast.com/createplaylist", "createplaylist", fields)
        JSONObject(raw).optBoolean("result", false)
    }

    suspend fun reportHistoryEvent(trackId: String, event: String) = withContext(Dispatchers.IO) {
        if (trackId.isBlank()) return@withContext
        val now = Date()
        val utc = TimeZone.getTimeZone("UTC")
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }
        val tsFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = utc }
        val day = dayFmt.format(now)
        val ts = tsFmt.format(now)

        val eventObj = JSONObject().apply {
            put("event", event)
            put("ts", ts)
        }
        val detailObj = JSONObject().apply {
            put(trackId, JSONArray().put(eventObj))
        }
        val dayEntry = JSONObject().apply {
            put("day", day)
            if (event == "play") {
                put("plays", JSONObject().put(trackId, 1))
            } else {
                put("plays", JSONObject())
            }
            put("detail", detailObj)
        }
        val historyArray = JSONArray().put(dayEntry)

        runCatching {
            postJsonApi(
                url = "https://api.ibroadcast.com/status",
                mode = "status",
                extraFields = mapOf("history" to historyArray),
            )
        }
    }

    suspend fun fetchLibrary(forceNetwork: Boolean = false): LibraryData = withContext(Dispatchers.IO) {
        if (!forceNetwork) {
            val cached = tokenStore.loadLibraryJson()
            if (!cached.isNullOrBlank()) {
                runCatching { return@withContext parseLibraryJson(cached) }
            }
        }
        val raw = postJsonApi("https://library.ibroadcast.com", "library")
        tokenStore.saveLibraryJson(raw)
        val parsed = parseLibraryJson(raw)
        if (parsed.lastModified.isNotBlank()) {
            tokenStore.libraryLastModified = parsed.lastModified
        }
        parsed
    }

    private suspend fun postJsonApi(
        url: String,
        mode: String,
        extraFields: Map<String, Any> = emptyMap(),
    ): String {
        val payload = JSONObject().apply {
            put("client", CLIENT_NAME)
            put("version", BuildConfig.VERSION_NAME)
            put("device_name", DEVICE_NAME)
            put("user_agent", USER_AGENT)
            put("mode", mode)
            extraFields.forEach { (k, v) -> put(k, v) }
        }.toString()

        var accessToken = ensureValidAccessToken()
        var responseText = executeJsonPost(url, payload, accessToken)
        val parsed = JSONObject(responseText)
        if (parsed.has("authenticated") && !parsed.optBoolean("authenticated", true)) {
            val current = tokenStore.loadTokens()
            if (current != null && current.refreshToken.isNotBlank()) {
                accessToken = refreshTokens(current).accessToken
                responseText = executeJsonPost(url, payload, accessToken)
            }
        }
        val finalJson = JSONObject(responseText)
        if (finalJson.has("result") && !finalJson.optBoolean("result", true)) {
            val msg = finalJson.optString("message", "iBroadcast API request failed")
            throw IOException(msg)
        }
        return responseText
    }

    private fun executeJsonPost(url: String, payload: String, accessToken: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IOException("HTTP ${resp.code} from $url: ${body.take(200)}")
            }
            return body
        }
    }

    // --- URL Builders ---

    fun buildArtworkUrl(artworkId: String?, size: Int = 300): String? {
        if (artworkId.isNullOrBlank() || artworkId == "0" || artworkId == "null") return null
        // Official Artwork Server only supports sizes: 150, 300, or 1000 px square
        val validSize = when {
            size <= 150 -> 150
            size <= 300 -> 300
            else -> 1000
        }
        val server = tokenStore.loadAccountStatus()?.artworkServer ?: TokenStore.DEFAULT_ARTWORK_SERVER
        return "$server/artwork/$artworkId-$validSize"
    }

    fun buildStreamUrl(track: Track, bitrate: BitrateOption): String {
        val status = tokenStore.loadAccountStatus()
        val tokens = tokenStore.loadTokens()
        val server = status?.streamingServer ?: TokenStore.DEFAULT_STREAMING_SERVER

        val normalizedPath = normalizeTrackPath(track.filePath, bitrate.segment)
        val signature = tokens?.accessToken?.takeIf { it.isNotBlank() }
            ?: status?.userToken.orEmpty()
        val userId = status?.userId.orEmpty()
        val now = System.currentTimeMillis()
        val encPlatform = URLEncoder.encode(CLIENT_NAME, "UTF-8")
        val encVersion = URLEncoder.encode(BuildConfig.VERSION_NAME, "UTF-8")

        return "$server$normalizedPath?Expires=$now&Signature=$signature&file_id=${track.id}&user_id=$userId&platform=$encPlatform&version=$encVersion"
    }

    private fun normalizeTrackPath(rawPath: String, bitrateSegment: String): String {
        val clean = if (rawPath.startsWith("/")) rawPath else "/$rawPath"
        val parts = clean.split("/").filter { it.isNotEmpty() }
        if (parts.isEmpty()) return clean
        val first = parts.first()
        val isBitrateSegment = first == "orig" || first.all { it.isDigit() }
        return if (isBitrateSegment) {
            "/" + bitrateSegment + "/" + parts.drop(1).joinToString("/")
        } else {
            "/" + bitrateSegment + clean
        }
    }

    // --- iBroadcast Map-Array Library Parser ---

    fun parseLibraryJson(rawJson: String): LibraryData {
        val root = JSONObject(rawJson)
        val lib = root.optJSONObject("library") ?: root

        root.optJSONObject("settings")?.let { settings ->
            val existing = tokenStore.loadAccountStatus()
            val user = root.optJSONObject("user")
            tokenStore.saveAccountStatus(
                AccountStatus(
                    userId = user?.optString("id")?.takeIf { it.isNotBlank() } ?: existing?.userId.orEmpty(),
                    userToken = user?.optString("token")?.takeIf { it.isNotBlank() } ?: existing?.userToken.orEmpty(),
                    streamingServer = settings.optString("streaming_server")
                        .takeIf { it.isNotBlank() }?.trimEnd('/')
                        ?: existing?.streamingServer ?: TokenStore.DEFAULT_STREAMING_SERVER,
                    artworkServer = settings.optString("artwork_server")
                        .takeIf { it.isNotBlank() }?.trimEnd('/')
                        ?: existing?.artworkServer ?: TokenStore.DEFAULT_ARTWORK_SERVER,
                )
            )
        }

        val rawArtists = decodeMapSection(lib.optJSONObject("artists"))
        val rawAlbums = decodeMapSection(lib.optJSONObject("albums"))
        val rawTracks = decodeMapSection(lib.optJSONObject("tracks"))
        val rawPlaylists = decodeMapSection(lib.optJSONObject("playlists"))

        val artistNames = rawArtists.mapValues { (_, obj) ->
            obj.optString("name", "Unknown Artist").ifBlank { "Unknown Artist" }
        }
        val albumNames = rawAlbums.mapValues { (_, obj) ->
            obj.optString("name", "Unknown Album").ifBlank { "Unknown Album" }
        }

        val tracksMap = LinkedHashMap<String, Track>(rawTracks.size)
        for ((id, obj) in rawTracks) {
            if (obj.optBoolean("trashed", false)) continue
            val artistId = obj.optId("artist_id")
            val albumId = obj.optId("album_id")
            val filePath = obj.optString("file", "")
            if (filePath.isBlank()) continue

            val mainGenre = obj.optString("genre", "").trim()
            val extraGenres = obj.optStringList("genres_additional")
            val allGenres = buildList {
                if (mainGenre.isNotBlank()) add(mainGenre)
                extraGenres.forEach { g ->
                    if (g.isNotBlank() && none { it.equals(g, ignoreCase = true) }) add(g)
                }
            }
            val uploadedDate = obj.optString("uploaded_on", "")
            val uploadedTime = obj.optString("uploaded_time", "")
            val uploadedStamp = "$uploadedDate $uploadedTime".trim()

            tracksMap[id] = Track(
                id = id,
                title = obj.optString("title", "Untitled").ifBlank { "Untitled" },
                artistId = artistId,
                artistName = artistId?.let { artistNames[it] } ?: "Unknown Artist",
                albumId = albumId,
                albumName = albumId?.let { albumNames[it] } ?: "Unknown Album",
                trackNumber = obj.optInt("track", 0),
                lengthSeconds = obj.optInt("length", 0),
                filePath = filePath,
                artworkId = obj.optId("artwork_id"),
                year = obj.optInt("year", 0),
                genre = mainGenre,
                genres = allGenres,
                uploadedOn = uploadedStamp,
                plays = obj.optInt("plays", 0),
                rating = obj.optInt("rating", 0),
            )
        }

        val albumsByArtistId = HashMap<String, MutableList<Album>>()
        val variousAlbums = ArrayList<Album>()

        val albums = rawAlbums.mapNotNull { (id, obj) ->
            if (obj.optBoolean("trashed", false)) return@mapNotNull null
            val trackIds = obj.optIdList("tracks").filter { tracksMap.containsKey(it) }
            if (trackIds.isEmpty()) return@mapNotNull null

            val sortedTrackIds = trackIds.sortedBy { tracksMap[it]?.trackNumber ?: 0 }
            val albumTracks = sortedTrackIds.mapNotNull { tracksMap[it] }
            val firstTrack = albumTracks.firstOrNull()

            // In iBroadcast, artist_id == 0 (optId returns null) on an album represents a Various Artists compilation
            val explicitAlbumArtistId = obj.optId("artist_id")
            val distinctTrackArtists = albumTracks.mapNotNull { it.artistId }.distinct()
            val isVarious = explicitAlbumArtistId == null && distinctTrackArtists.size > 1
            val resolvedArtistId = explicitAlbumArtistId ?: distinctTrackArtists.singleOrNull()
            val resolvedArtistName = when {
                isVarious -> VARIOUS_ARTISTS_NAME
                resolvedArtistId != null -> artistNames[resolvedArtistId] ?: firstTrack?.artistName ?: "Unknown Artist"
                else -> firstTrack?.artistName ?: VARIOUS_ARTISTS_NAME
            }

            val latestUpload = albumTracks.maxOfOrNull { it.uploadedOn }.orEmpty()
            val totalDur = albumTracks.sumOf { it.lengthSeconds }
            val totalPlays = albumTracks.sumOf { it.plays }
            val topGenre = albumTracks.firstOrNull { it.genre.isNotBlank() }?.genre.orEmpty()
            val albumRating = obj.optInt("rating", 0).takeIf { it > 0 }
                ?: albumTracks.maxOfOrNull { it.rating } ?: 0

            val album = Album(
                id = id,
                name = obj.optString("name", "Unknown Album").ifBlank { "Unknown Album" },
                artistId = if (isVarious) VARIOUS_ARTISTS_ID else resolvedArtistId,
                artistName = resolvedArtistName,
                trackIds = sortedTrackIds,
                year = obj.optInt("year", firstTrack?.year ?: 0),
                disc = obj.optInt("disc", 1).coerceAtLeast(1),
                rating = albumRating,
                artworkId = obj.optId("artwork_id") ?: albumTracks.firstNotNullOfOrNull { it.artworkId },
                latestUploadedOn = latestUpload,
                totalDurationSeconds = totalDur,
                totalPlays = totalPlays,
                genre = topGenre,
                isVariousArtists = isVarious,
            )

            if (isVarious) {
                variousAlbums.add(album)
            } else if (resolvedArtistId != null) {
                albumsByArtistId.getOrPut(resolvedArtistId) { ArrayList() }.add(album)
            }
            album
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })

        val allArtists = rawArtists.mapNotNull { (id, obj) ->
            if (obj.optBoolean("trashed", false)) return@mapNotNull null
            val trackIds = obj.optIdList("tracks").filter { tracksMap.containsKey(it) }
            val ownedAlbums = albumsByArtistId[id].orEmpty()
            if (trackIds.isEmpty() && ownedAlbums.isEmpty()) return@mapNotNull null

            val artistTracks = trackIds.mapNotNull { tracksMap[it] }
            val fallbackArt = ownedAlbums.firstNotNullOfOrNull { it.artworkId }
                ?: artistTracks.firstNotNullOfOrNull { it.artworkId }
            val latestUpload = (artistTracks.map { it.uploadedOn } + ownedAlbums.map { it.latestUploadedOn })
                .maxOrNull().orEmpty()
            val plays = artistTracks.sumOf { it.plays }

            Artist(
                id = id,
                name = obj.optString("name", "Unknown Artist").ifBlank { "Unknown Artist" },
                trackIds = trackIds,
                albumIds = ownedAlbums.map { it.id },
                artworkId = obj.optId("artwork_id") ?: fallbackArt,
                isAlbumArtist = ownedAlbums.isNotEmpty(),
                latestUploadedOn = latestUpload,
                totalPlays = plays,
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })

        val albumArtists = buildList {
            addAll(allArtists.filter { it.isAlbumArtist })
            if (variousAlbums.isNotEmpty()) {
                val allVariousTrackIds = variousAlbums.flatMap { it.trackIds }.distinct()
                add(
                    Artist(
                        id = VARIOUS_ARTISTS_ID,
                        name = VARIOUS_ARTISTS_NAME,
                        trackIds = allVariousTrackIds,
                        albumIds = variousAlbums.map { it.id },
                        artworkId = variousAlbums.firstNotNullOfOrNull { it.artworkId },
                        isAlbumArtist = true,
                        latestUploadedOn = variousAlbums.maxOfOrNull { it.latestUploadedOn }.orEmpty(),
                        totalPlays = variousAlbums.sumOf { it.totalPlays },
                    )
                )
            }
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })

        val playlists = rawPlaylists.mapNotNull { (id, obj) ->
            if (obj.optBoolean("trashed", false)) return@mapNotNull null
            val trackIds = obj.optIdList("tracks").filter { tracksMap.containsKey(it) }
            val fallbackArt = trackIds.firstNotNullOfOrNull { tracksMap[it]?.artworkId }
            Playlist(
                id = id,
                name = obj.optString("name", "Untitled Playlist").ifBlank { "Untitled Playlist" },
                description = obj.optString("description", "").takeIf { it != "null" }.orEmpty(),
                trackIds = trackIds,
                artworkId = obj.optId("artwork_id") ?: fallbackArt,
                isSystem = obj.optBoolean("system_created", false),
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        // Aggregate Genres across tracks & albums
        val genreTrackIds = LinkedHashMap<String, MutableList<String>>()
        val genreAlbumIds = LinkedHashMap<String, MutableSet<String>>()
        val genreArtwork = HashMap<String, String>()
        val genreCanonical = HashMap<String, String>()

        for (track in tracksMap.values) {
            for (g in track.genres) {
                val key = g.lowercase()
                val canonical = genreCanonical.getOrPut(key) { g }
                genreTrackIds.getOrPut(canonical) { ArrayList() }.add(track.id)
                track.albumId?.let { aId ->
                    genreAlbumIds.getOrPut(canonical) { LinkedHashSet() }.add(aId)
                }
                if (!genreArtwork.containsKey(canonical) && !track.artworkId.isNullOrBlank()) {
                    genreArtwork[canonical] = track.artworkId
                }
            }
        }
        val genres = genreTrackIds.map { (name, tIds) ->
            GenreGroup(
                name = name,
                trackIds = tIds,
                albumIds = genreAlbumIds[name]?.toList().orEmpty(),
                artworkId = genreArtwork[name],
            )
        }.sortedByDescending { it.trackIds.size }

        // Parse flat dictionary of tags (per official Library docs, tags do not use a map array)
        val rawTags = lib.optJSONObject("tags")
        val tags = ArrayList<TagGroup>()
        if (rawTags != null) {
            val iter = rawTags.keys()
            while (iter.hasNext()) {
                val tagId = iter.next()
                val tagObj = rawTags.optJSONObject(tagId) ?: continue
                if (tagObj.optBoolean("archived", false)) continue
                val tIds = tagObj.optIdList("tracks").filter { tracksMap.containsKey(it) }
                val art = tIds.firstNotNullOfOrNull { tracksMap[it]?.artworkId }
                tags.add(
                    TagGroup(
                        id = tagId,
                        name = tagObj.optString("name", "Tag").ifBlank { "Tag" },
                        trackIds = tIds,
                        artworkId = art,
                    )
                )
            }
            tags.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }

        val lastMod = root.optJSONObject("status")?.optString("lastmodified")
            ?.takeIf { it.isNotBlank() }
            ?: lib.optJSONObject("status")?.optString("lastmodified").orEmpty()

        return LibraryData(
            tracks = tracksMap,
            albums = albums,
            albumArtists = albumArtists,
            allArtists = allArtists,
            playlists = playlists,
            genres = genres,
            tags = tags,
            lastModified = lastMod,
        )
    }

    private fun decodeMapSection(section: JSONObject?): Map<String, JSONObject> {
        if (section == null) return emptyMap()
        val mapObj = section.optJSONObject("map")
        val indexToKey = HashMap<Int, String>()
        if (mapObj != null) {
            val keys = mapObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = mapObj.opt(k)
                if (v is Number) {
                    indexToKey[v.toInt()] = k
                }
            }
        }

        val result = LinkedHashMap<String, JSONObject>()
        val iter = section.keys()
        while (iter.hasNext()) {
            val id = iter.next()
            if (id == "map") continue
            val value = section.opt(id)
            if (value is JSONArray && indexToKey.isNotEmpty()) {
                val decoded = JSONObject()
                for (i in 0 until value.length()) {
                    val key = indexToKey[i] ?: continue
                    decoded.put(key, value.opt(i))
                }
                result[id] = decoded
            } else if (value is JSONObject) {
                result[id] = value
            }
        }
        return result
    }

    private fun JSONObject.optId(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val v = opt(key) ?: return null
        val s = v.toString()
        return if (s.isBlank() || s == "0" || s == "null") null else s
    }

    private fun JSONObject.optIdList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.opt(i) ?: continue
            val s = v.toString()
            if (s.isNotBlank() && s != "null") out.add(s)
        }
        return out
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "").trim()
            if (s.isNotBlank() && s != "null") out.add(s)
        }
        return out
    }

    companion object {
        const val VARIOUS_ARTISTS_ID = "__various_artists__"
        const val VARIOUS_ARTISTS_NAME = "Various Artists"

        private const val OAUTH_BASE = "https://oauth.ibroadcast.com"
        private const val SCOPES = "user.library:read user.library:write"
        private const val CLIENT_NAME = "ibroadcastfiretv"
        private val DEVICE_NAME = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Fire TV Stick"
        private val USER_AGENT = "$CLIENT_NAME ${BuildConfig.VERSION_NAME} android ${Build.VERSION.SDK_INT}"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
