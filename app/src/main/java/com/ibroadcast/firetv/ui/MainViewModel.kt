package com.ibroadcast.firetv.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ibroadcast.firetv.data.Album
import com.ibroadcast.firetv.data.AlbumSortOrder
import com.ibroadcast.firetv.data.Artist
import com.ibroadcast.firetv.data.ArtistSortOrder
import com.ibroadcast.firetv.data.AutoVisualizerDelay
import com.ibroadcast.firetv.data.BitrateOption
import com.ibroadcast.firetv.data.DeviceCodeResponse
import com.ibroadcast.firetv.data.GenreGroup
import com.ibroadcast.firetv.data.IBroadcastApi
import com.ibroadcast.firetv.data.LibraryData
import com.ibroadcast.firetv.data.Playlist
import com.ibroadcast.firetv.data.RadioEngine
import com.ibroadcast.firetv.data.RadioSeed
import com.ibroadcast.firetv.data.RadioStationPreset
import com.ibroadcast.firetv.data.TokenStore
import com.ibroadcast.firetv.data.Track
import com.ibroadcast.firetv.data.TrackSortOrder
import com.ibroadcast.firetv.playback.PlaybackUiState
import com.ibroadcast.firetv.playback.PlayerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NavTab(val label: String) {
    HOME("Home"),
    RADIO("Radio"),
    ALBUMS("Albums"),
    ALBUM_ARTISTS("Album Artists"),
    GENRES("Genres"),
    PLAYLISTS("Playlists"),
    TRACKS("Tracks"),
    QUEUE("Queue"),
    SEARCH("Search"),
    SETTINGS("Settings"),
}

sealed interface DetailDestination {
    data class AlbumDetail(val album: Album) : DetailDestination
    data class ArtistDetail(val artist: Artist) : DetailDestination
    data class PlaylistDetail(val playlist: Playlist) : DetailDestination
    data class GenreDetail(val genre: GenreGroup) : DetailDestination
    data object NowPlayingFull : DetailDestination
}

sealed interface AuthState {
    data class SignedOut(val clientId: String, val error: String? = null) : AuthState
    data object RequestingCode : AuthState
    data class WaitingForApproval(val deviceCode: DeviceCodeResponse) : AuthState
    data object Authenticated : AuthState
}

data class MainUiState(
    val authState: AuthState,
    val selectedTab: NavTab = NavTab.HOME,
    val detailStack: List<DetailDestination> = emptyList(),
    val library: LibraryData? = null,
    val isLoadingLibrary: Boolean = false,
    val libraryError: String? = null,
    val searchQuery: String = "",
    val bitrate: BitrateOption = BitrateOption.KBPS_320,
    val autoVisualizerDelay: AutoVisualizerDelay = AutoVisualizerDelay.OFF,
    val albumSort: AlbumSortOrder = AlbumSortOrder.TITLE_ASC,
    val artistSort: ArtistSortOrder = ArtistSortOrder.NAME_ASC,
    val trackSort: TrackSortOrder = TrackSortOrder.TITLE_ASC,
    val showAllTrackArtists: Boolean = false,
    val radioPresets: List<RadioStationPreset> = emptyList(),
    val activeRadio: RadioSeed? = null,
    val toastMessage: String? = null,
) {
    val activeDetail: DetailDestination? get() = detailStack.lastOrNull()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val tokenStore = TokenStore(application)
    val api = IBroadcastApi(tokenStore)
    val playerManager = PlayerManager(application, api, viewModelScope)

    val playbackState: StateFlow<PlaybackUiState> = playerManager.state

    private val _uiState = MutableStateFlow(
        MainUiState(
            authState = if (tokenStore.loadTokens() != null) {
                AuthState.Authenticated
            } else {
                AuthState.SignedOut(clientId = tokenStore.clientId)
            },
            bitrate = tokenStore.bitrate,
            autoVisualizerDelay = tokenStore.autoVisualizerDelay,
            albumSort = tokenStore.albumSortOrder,
            artistSort = tokenStore.artistSortOrder,
            trackSort = tokenStore.trackSortOrder,
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var authJob: Job? = null
    private var toastJob: Job? = null
    private var isReplenishingRadio = false

    init {
        if (_uiState.value.authState is AuthState.Authenticated) {
            loadLibrary(forceNetwork = false)
        }
        observeEndlessRadio()
    }

    private fun observeEndlessRadio() {
        viewModelScope.launch {
            playbackState.collect { pb ->
                val seed = _uiState.value.activeRadio ?: return@collect
                val lib = _uiState.value.library ?: return@collect
                val remaining = pb.queueSize - 1 - pb.queueIndex
                if (pb.queueSize > 0 && remaining in 0..8 && !isReplenishingRadio) {
                    isReplenishingRadio = true
                    try {
                        val existingIds = pb.queue.takeLast(120).map { it.id }.toSet()
                        val chainSeedId = pb.queue.lastOrNull()?.id
                        val more = fetchServerOrFallbackRadio(
                            lib = lib,
                            seed = seed,
                            excludeIds = existingIds,
                            chainTrackId = chainSeedId,
                        )
                        if (more.isNotEmpty()) {
                            runCatching { api.ensureValidAccessToken() }
                            playerManager.addToQueue(more, _uiState.value.bitrate)
                        }
                    } finally {
                        isReplenishingRadio = false
                    }
                }
            }
        }
    }

    private suspend fun fetchServerOrFallbackRadio(
        lib: LibraryData,
        seed: RadioSeed,
        excludeIds: Set<String> = emptySet(),
        chainTrackId: String? = null,
    ): List<Track> {
        val serverIds: List<String> = runCatching {
            when (seed) {
                is RadioSeed.MoodSeed -> api.generateServerMoodTrackIds(seed.mood.apiKey)
                is RadioSeed.TrackSeed -> api.generateServerSeedTrackIds(chainTrackId ?: seed.track.id)
                is RadioSeed.AlbumSeed -> {
                    val repId = chainTrackId
                        ?: seed.album.trackIds
                            .mapNotNull { lib.tracks[it] }
                            .maxByOrNull { it.plays }?.id
                        ?: seed.album.trackIds.firstOrNull()
                    if (repId != null) api.generateServerSeedTrackIds(repId) else emptyList()
                }
                is RadioSeed.ArtistSeed -> {
                    val repId = chainTrackId
                        ?: seed.artist.trackIds
                            .mapNotNull { lib.tracks[it] }
                            .shuffled()
                            .firstOrNull()?.id
                    if (repId != null) api.generateServerSeedTrackIds(repId) else emptyList()
                }
                is RadioSeed.LibraryMixSeed -> api.fetchRandomTrackIds().take(120)
                is RadioSeed.GenreSeed, is RadioSeed.DecadeSeed -> emptyList()
            }
        }.getOrDefault(emptyList())

        val resolved = serverIds
            .mapNotNull { lib.tracks[it] }
            .filter { it.id !in excludeIds }

        if (resolved.size >= 3) {
            return resolved
        }

        // Fallback for Genre/Decade radios or if server returned too few similar tracks
        return withContext(Dispatchers.Default) {
            RadioEngine.generateLocalFallback(
                library = lib,
                seed = seed,
                count = 80,
                excludeTrackIds = excludeIds,
            )
        }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            _uiState.update { it.copy(toastMessage = message) }
            delay(2_600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun startDeviceLogin(clientId: String) {
        val trimmed = clientId.trim()
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(authState = AuthState.SignedOut("", "Please enter your iBroadcast OAuth Client ID."))
            }
            return
        }
        tokenStore.clientId = trimmed
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _uiState.update { it.copy(authState = AuthState.RequestingCode) }
            try {
                val deviceCode = api.requestDeviceCode(trimmed)
                _uiState.update { it.copy(authState = AuthState.WaitingForApproval(deviceCode)) }
                api.pollForDeviceToken(trimmed, deviceCode)
                runCatching { api.fetchAccountStatus() }
                _uiState.update { it.copy(authState = AuthState.Authenticated) }
                loadLibrary(forceNetwork = true)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        authState = AuthState.SignedOut(
                            clientId = trimmed,
                            error = e.message ?: "Authentication failed",
                        )
                    )
                }
            }
        }
    }

    fun cancelDeviceLogin() {
        authJob?.cancel()
        _uiState.update {
            it.copy(authState = AuthState.SignedOut(clientId = tokenStore.clientId))
        }
    }

    fun loadLibrary(forceNetwork: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLibrary = true, libraryError = null) }
            try {
                // 1. Load cached library immediately if available and not forcing network
                if (!forceNetwork) {
                    val cached = runCatching { api.fetchLibrary(forceNetwork = false) }.getOrNull()
                    if (cached != null) {
                        val presets = withContext(Dispatchers.Default) {
                            RadioEngine.buildPresets(cached)
                        }
                        _uiState.update {
                            it.copy(
                                library = cached,
                                radioPresets = presets,
                                isLoadingLibrary = false,
                                libraryError = null,
                            )
                        }
                        // 2. Per official Library docs: check status.lastmodified to see if library changed
                        val status = runCatching { api.fetchAccountStatus() }.getOrNull()
                        val cachedMod = tokenStore.libraryLastModified.ifBlank { cached.lastModified }
                        if (status != null && status.lastModified.isNotBlank() && status.lastModified != cachedMod) {
                            val fresh = api.fetchLibrary(forceNetwork = true)
                            val freshPresets = withContext(Dispatchers.Default) {
                                RadioEngine.buildPresets(fresh)
                            }
                            _uiState.update {
                                it.copy(
                                    library = fresh,
                                    radioPresets = freshPresets,
                                )
                            }
                            showToast("Library updated (${fresh.albums.size} albums, ${fresh.tracks.size} tracks)")
                        }
                        syncAccountBitratePref()
                        return@launch
                    }
                }

                runCatching { api.fetchAccountStatus() }
                val lib = api.fetchLibrary(forceNetwork = true)
                val presets = withContext(Dispatchers.Default) {
                    RadioEngine.buildPresets(lib)
                }
                _uiState.update {
                    it.copy(
                        library = lib,
                        radioPresets = presets,
                        isLoadingLibrary = false,
                        libraryError = null,
                    )
                }
                syncAccountBitratePref()
                if (forceNetwork) {
                    showToast("Library synced (${lib.albums.size} albums, ${lib.tracks.size} tracks)")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingLibrary = false,
                        libraryError = e.message ?: "Failed to load iBroadcast library",
                    )
                }
            }
        }
    }

    private fun syncAccountBitratePref() {
        viewModelScope.launch {
            val serverPref = runCatching { api.fetchBitratePreference() }.getOrNull()
            // Free accounts always return 128; if server prefers 128 and user hasn't picked orig, sync cleanly
            if (serverPref != null && _uiState.value.bitrate != BitrateOption.ORIGINAL) {
                if (serverPref == BitrateOption.KBPS_128 && _uiState.value.bitrate != BitrateOption.KBPS_128) {
                    // Only clamp down if server reports 128 (non-premium or explicit 128 preference)
                    tokenStore.bitrate = serverPref
                    _uiState.update { it.copy(bitrate = serverPref) }
                }
            }
        }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(selectedTab = tab, detailStack = emptyList()) }
    }

    fun openDetail(dest: DetailDestination) {
        _uiState.update { it.copy(detailStack = it.detailStack + dest) }
    }

    fun popDetail(): Boolean {
        val current = _uiState.value.detailStack
        if (current.isEmpty()) return false
        _uiState.update { it.copy(detailStack = current.dropLast(1)) }
        return true
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setBitrate(option: BitrateOption) {
        tokenStore.bitrate = option
        _uiState.update { it.copy(bitrate = option) }
        showToast("Streaming quality set to ${option.label}")
        viewModelScope.launch {
            runCatching { api.setBitratePreference(option) }
        }
    }

    fun setAlbumSort(order: AlbumSortOrder) {
        tokenStore.albumSortOrder = order
        _uiState.update { it.copy(albumSort = order) }
    }

    fun setArtistSort(order: ArtistSortOrder) {
        tokenStore.artistSortOrder = order
        _uiState.update { it.copy(artistSort = order) }
    }

    fun setTrackSort(order: TrackSortOrder) {
        tokenStore.trackSortOrder = order
        _uiState.update { it.copy(trackSort = order) }
    }

    fun setShowAllTrackArtists(showAll: Boolean) {
        _uiState.update { it.copy(showAllTrackArtists = showAll) }
    }

    fun setAutoVisualizerDelay(delay: AutoVisualizerDelay) {
        tokenStore.autoVisualizerDelay = delay
        _uiState.update { it.copy(autoVisualizerDelay = delay) }
        val msg = if (delay == AutoVisualizerDelay.OFF) {
            "Auto-fade into MilkDrop turned off"
        } else {
            "Auto-fade into MilkDrop after ${delay.label}"
        }
        showToast(msg)
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        _uiState.update { it.copy(activeRadio = null) }
        viewModelScope.launch {
            runCatching { api.ensureValidAccessToken() }
            playerManager.playQueue(
                tracks = tracks,
                startIndex = startIndex,
                bitrate = _uiState.value.bitrate,
                shuffle = shuffle,
            )
        }
    }

    fun startRadio(seed: RadioSeed) {
        val lib = _uiState.value.library ?: return
        viewModelScope.launch {
            showToast("Loading ${seed.title} from iBroadcast…")
            runCatching { api.ensureValidAccessToken() }
            val tracks = fetchServerOrFallbackRadio(lib = lib, seed = seed)
            if (tracks.isEmpty()) {
                showToast("No matching tracks found for ${seed.title}")
                return@launch
            }
            _uiState.update { it.copy(activeRadio = seed) }
            playerManager.playQueue(
                tracks = tracks,
                startIndex = 0,
                bitrate = _uiState.value.bitrate,
                shuffle = false,
            )
            showToast("Playing ${seed.title} (${tracks.size} tracks)")
        }
    }

    fun saveCurrentRadioAsPlaylist() {
        val radio = _uiState.value.activeRadio ?: return
        val queueIds = playbackState.value.queue.map { it.id }.distinct()
        if (queueIds.isEmpty()) return
        viewModelScope.launch {
            showToast("Saving \"${radio.title}\" to iBroadcast playlists…")
            val ok = runCatching {
                api.saveTracksAsPlaylist(
                    name = radio.title,
                    description = "Saved from TV Player (${radio.subtitle})",
                    trackIds = queueIds,
                )
            }.getOrDefault(false)
            if (ok) {
                showToast("Saved \"${radio.title}\" to your Playlists!")
                loadLibrary(forceNetwork = true)
            } else {
                showToast("Could not save playlist (try signing out and back in to grant library write access)")
            }
        }
    }

    fun playNext(tracks: List<Track>, label: String? = null) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            runCatching { api.ensureValidAccessToken() }
            playerManager.playNext(tracks, _uiState.value.bitrate)
            showToast(label ?: "Playing next: ${tracks.size} track${if (tracks.size == 1) "" else "s"}")
        }
    }

    fun addToQueue(tracks: List<Track>, label: String? = null) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            runCatching { api.ensureValidAccessToken() }
            playerManager.addToQueue(tracks, _uiState.value.bitrate)
            showToast(label ?: "Added ${tracks.size} track${if (tracks.size == 1) "" else "s"} to queue")
        }
    }

    fun clearQueue() {
        playerManager.stopAndClear()
        _uiState.update { it.copy(activeRadio = null) }
    }

    fun signOut() {
        authJob?.cancel()
        playerManager.stopAndClear()
        // Per official OAuth docs: revoke refresh token with oauth.ibroadcast.com/revoke on logout
        viewModelScope.launch {
            api.revokeCurrentToken()
            tokenStore.clearSession()
            _uiState.value = MainUiState(
                authState = AuthState.SignedOut(clientId = tokenStore.clientId),
                bitrate = tokenStore.bitrate,
                albumSort = tokenStore.albumSortOrder,
                artistSort = tokenStore.artistSortOrder,
                trackSort = tokenStore.trackSortOrder,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
