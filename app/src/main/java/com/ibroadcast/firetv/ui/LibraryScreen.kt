package com.ibroadcast.firetv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ibroadcast.firetv.R
import com.ibroadcast.firetv.data.Album
import com.ibroadcast.firetv.data.AlbumSortOrder
import com.ibroadcast.firetv.data.Artist
import com.ibroadcast.firetv.data.ArtistSortOrder
import com.ibroadcast.firetv.data.AutoVisualizerDelay
import com.ibroadcast.firetv.data.BitrateOption
import com.ibroadcast.firetv.data.GenreGroup
import com.ibroadcast.firetv.data.LibraryData
import com.ibroadcast.firetv.data.Playlist
import com.ibroadcast.firetv.data.RadioSeed
import com.ibroadcast.firetv.data.RadioStationPreset
import com.ibroadcast.firetv.data.Track
import com.ibroadcast.firetv.data.TrackSortOrder
import com.ibroadcast.firetv.data.alphaBucket
import com.ibroadcast.firetv.data.sortKeyIgnoringArticle
import com.ibroadcast.firetv.playback.PlaybackUiState
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    uiState: MainUiState,
    playbackState: PlaybackUiState,
    artworkUrlFor: (String?, Int) -> String?,
    onSelectTab: (NavTab) -> Unit,
    onOpenDetail: (DetailDestination) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onSaveRadioPlaylist: () -> Unit,
    onPlayNext: (List<Track>, String?) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    onSelectBitrate: (BitrateOption) -> Unit,
    onSelectAutoVisualizerDelay: (AutoVisualizerDelay) -> Unit,
    onSelectAlbumSort: (AlbumSortOrder) -> Unit,
    onSelectArtistSort: (ArtistSortOrder) -> Unit,
    onSelectTrackSort: (TrackSortOrder) -> Unit,
    onToggleAllTrackArtists: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onFastForward: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    // Hoist scroll states & last-opened item IDs above detail/NowPlaying switches
    // so pressing Back returns to the exact scroll spot and D-pad focused card.
    val albumsGridState = rememberLazyGridState()
    val artistsGridState = rememberLazyGridState()
    val genresGridState = rememberLazyGridState()
    val playlistsGridState = rememberLazyGridState()
    val tracksListState = rememberLazyListState()

    var pendingRestoreAlbumId by remember { mutableStateOf<String?>(null) }
    var pendingRestoreArtistId by remember { mutableStateOf<String?>(null) }
    var pendingRestoreGenreName by remember { mutableStateOf<String?>(null) }
    var pendingRestorePlaylistId by remember { mutableStateOf<String?>(null) }

    val handleSelectTab: (NavTab) -> Unit = { tab ->
        pendingRestoreAlbumId = null
        pendingRestoreArtistId = null
        pendingRestoreGenreName = null
        pendingRestorePlaylistId = null
        onSelectTab(tab)
    }

    if (uiState.activeDetail is DetailDestination.NowPlayingFull) {
        NowPlayingFullScreen(
            playback = playbackState,
            activeRadioTitle = uiState.activeRadio?.title,
            bitrate = uiState.bitrate,
            autoVisualizerDelay = uiState.autoVisualizerDelay,
            artworkUrl = artworkUrlFor(playbackState.currentTrack?.artworkId, 1000),
            onTogglePlayPause = onTogglePlayPause,
            onPrev = onPrev,
            onNext = onNext,
            onRewind = onRewind,
            onFastForward = onFastForward,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
            onStartTrackRadio = {
                playbackState.currentTrack?.let { onStartRadio(RadioSeed.TrackSeed(it)) }
            },
            onOpenQueue = { handleSelectTab(NavTab.QUEUE) },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f)) {
                // Left TV Navigation Rail with Official iBroadcast Logo
                NavRail(
                    selectedTab = uiState.selectedTab,
                    queueCount = playbackState.queueSize,
                    onSelectTab = handleSelectTab,
                )

                // Main Content Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 28.dp, vertical = 18.dp),
                ) {
                    when {
                        uiState.isLoadingLibrary && uiState.library == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = BrandPrimary)
                                    Spacer(Modifier.height(14.dp))
                                    Text("Syncing iBroadcast library…", color = TextSecondary, fontSize = 16.sp)
                                }
                            }
                        }

                        uiState.libraryError != null && uiState.library == null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(uiState.libraryError, color = AccentRed, fontSize = 16.sp)
                                    Spacer(Modifier.height(16.dp))
                                    Button(
                                        onClick = onRefreshLibrary,
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }

                        uiState.activeDetail != null && uiState.library != null -> {
                            when (val detail = uiState.activeDetail) {
                                is DetailDestination.AlbumDetail -> AlbumDetailView(
                                    album = detail.album,
                                    library = uiState.library,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onPlayNext = onPlayNext,
                                    onAddToQueue = onAddToQueue,
                                )

                                is DetailDestination.ArtistDetail -> ArtistDetailView(
                                    artist = detail.artist,
                                    library = uiState.library,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onOpenAlbum = { onOpenDetail(DetailDestination.AlbumDetail(it)) },
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onPlayNext = onPlayNext,
                                    onAddToQueue = onAddToQueue,
                                )

                                is DetailDestination.PlaylistDetail -> PlaylistDetailView(
                                    playlist = detail.playlist,
                                    library = uiState.library,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onPlayNext = onPlayNext,
                                    onAddToQueue = onAddToQueue,
                                )

                                is DetailDestination.GenreDetail -> GenreDetailView(
                                    genre = detail.genre,
                                    library = uiState.library,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onOpenAlbum = { onOpenDetail(DetailDestination.AlbumDetail(it)) },
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onPlayNext = onPlayNext,
                                    onAddToQueue = onAddToQueue,
                                )

                                is DetailDestination.NowPlayingFull, null -> Unit
                            }
                        }

                        uiState.selectedTab == NavTab.SETTINGS -> {
                            SettingsView(
                                library = uiState.library,
                                bitrate = uiState.bitrate,
                                autoVisualizerDelay = uiState.autoVisualizerDelay,
                                isLoading = uiState.isLoadingLibrary,
                                onSelectBitrate = onSelectBitrate,
                                onSelectAutoVisualizerDelay = onSelectAutoVisualizerDelay,
                                onRefreshLibrary = onRefreshLibrary,
                                onSignOut = onSignOut,
                            )
                        }

                        uiState.selectedTab == NavTab.QUEUE -> {
                            QueueView(
                                playbackState = playbackState,
                                artworkUrlFor = artworkUrlFor,
                                onJumpToIndex = onJumpToQueueIndex,
                                onClearQueue = onClearQueue,
                            )
                        }

                        uiState.library != null -> {
                            when (uiState.selectedTab) {
                                NavTab.HOME -> HomeDashboardView(
                                    library = uiState.library,
                                    radioPresets = uiState.radioPresets,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onOpenAlbum = { onOpenDetail(DetailDestination.AlbumDetail(it)) },
                                    onOpenPlaylist = { onOpenDetail(DetailDestination.PlaylistDetail(it)) },
                                    onOpenGenre = { onOpenDetail(DetailDestination.GenreDetail(it)) },
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onAddToQueue = onAddToQueue,
                                    onRefreshLibrary = onRefreshLibrary,
                                )

                                NavTab.RADIO -> RadioHubView(
                                    presets = uiState.radioPresets,
                                    activeRadio = uiState.activeRadio,
                                    currentTrack = playbackState.currentTrack,
                                    artworkUrlFor = artworkUrlFor,
                                    onStartRadio = onStartRadio,
                                    onSaveRadioPlaylist = onSaveRadioPlaylist,
                                )

                                NavTab.ALBUMS -> AlbumsGridView(
                                    albums = uiState.library.albums,
                                    sortOrder = uiState.albumSort,
                                    gridState = albumsGridState,
                                    restoreFocusId = pendingRestoreAlbumId,
                                    onFocusRestored = { pendingRestoreAlbumId = null },
                                    artworkUrlFor = artworkUrlFor,
                                    onSortChange = onSelectAlbumSort,
                                    onAlbumClick = { album ->
                                        pendingRestoreAlbumId = album.id
                                        onOpenDetail(DetailDestination.AlbumDetail(album))
                                    },
                                )

                                NavTab.ALBUM_ARTISTS -> ArtistsGridView(
                                    albumArtists = uiState.library.albumArtists,
                                    allArtists = uiState.library.allArtists,
                                    showAllTrackArtists = uiState.showAllTrackArtists,
                                    sortOrder = uiState.artistSort,
                                    gridState = artistsGridState,
                                    restoreFocusId = pendingRestoreArtistId,
                                    onFocusRestored = { pendingRestoreArtistId = null },
                                    artworkUrlFor = artworkUrlFor,
                                    onToggleAllArtists = onToggleAllTrackArtists,
                                    onSortChange = onSelectArtistSort,
                                    onArtistClick = { artist ->
                                        pendingRestoreArtistId = artist.id
                                        onOpenDetail(DetailDestination.ArtistDetail(artist))
                                    },
                                )

                                NavTab.GENRES -> GenresGridView(
                                    genres = uiState.library.genres,
                                    gridState = genresGridState,
                                    restoreFocusId = pendingRestoreGenreName,
                                    onFocusRestored = { pendingRestoreGenreName = null },
                                    artworkUrlFor = artworkUrlFor,
                                    onGenreClick = { genre ->
                                        pendingRestoreGenreName = genre.name
                                        onOpenDetail(DetailDestination.GenreDetail(genre))
                                    },
                                )

                                NavTab.PLAYLISTS -> PlaylistsGrid(
                                    playlists = uiState.library.playlists,
                                    gridState = playlistsGridState,
                                    restoreFocusId = pendingRestorePlaylistId,
                                    onFocusRestored = { pendingRestorePlaylistId = null },
                                    artworkUrlFor = artworkUrlFor,
                                    onPlaylistClick = { playlist ->
                                        pendingRestorePlaylistId = playlist.id
                                        onOpenDetail(DetailDestination.PlaylistDetail(playlist))
                                    },
                                )

                                NavTab.TRACKS -> TracksListView(
                                    tracks = uiState.library.allTracksSorted,
                                    sortOrder = uiState.trackSort,
                                    listState = tracksListState,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onSortChange = onSelectTrackSort,
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onAddToQueue = onAddToQueue,
                                )

                                NavTab.SEARCH -> SearchView(
                                    query = uiState.searchQuery,
                                    library = uiState.library,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    artworkUrlFor = artworkUrlFor,
                                    onQueryChange = onSearchQueryChange,
                                    onOpenAlbum = { onOpenDetail(DetailDestination.AlbumDetail(it)) },
                                    onOpenArtist = { onOpenDetail(DetailDestination.ArtistDetail(it)) },
                                    onOpenGenre = { onOpenDetail(DetailDestination.GenreDetail(it)) },
                                    onPlayTracks = onPlayTracks,
                                    onStartRadio = onStartRadio,
                                    onAddToQueue = onAddToQueue,
                                )

                                NavTab.QUEUE, NavTab.SETTINGS -> Unit
                            }
                        }
                    }
                }
            }

            // Persistent Bottom Now Playing Bar
            NowPlayingBar(
                playback = playbackState,
                activeRadioTitle = uiState.activeRadio?.title,
                artworkUrl = artworkUrlFor(playbackState.currentTrack?.artworkId, 150),
                onTogglePlayPause = onTogglePlayPause,
                onPrev = onPrev,
                onNext = onNext,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onOpenFull = { onOpenDetail(DetailDestination.NowPlayingFull) },
            )
        }

        // Non-intrusive Toast Banner
        if (!uiState.toastMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 20.dp, end = 28.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceHighlight)
                    .border(1.dp, BrandPrimary, RoundedCornerShape(10.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = uiState.toastMessage,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun NavRail(
    selectedTab: NavTab,
    queueCount: Int,
    onSelectTab: (NavTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .fillMaxHeight()
            .background(SurfaceDark)
            .padding(vertical = 18.dp, horizontal = 12.dp),
    ) {
        // Official iBroadcast Branding Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.ib_logo_badge),
                contentDescription = "iBroadcast",
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "TV Player",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "for iBroadcast",
                    color = TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(NavTab.entries) { tab ->
                val icon = when (tab) {
                    NavTab.HOME -> Icons.Default.Home
                    NavTab.RADIO -> Icons.Default.Radio
                    NavTab.ALBUMS -> Icons.Default.Album
                    NavTab.ALBUM_ARTISTS -> Icons.Default.Person
                    NavTab.GENRES -> Icons.Default.Category
                    NavTab.PLAYLISTS -> Icons.Default.LibraryMusic
                    NavTab.TRACKS -> Icons.Default.MusicNote
                    NavTab.QUEUE -> Icons.AutoMirrored.Filled.QueueMusic
                    NavTab.SEARCH -> Icons.Default.Search
                    NavTab.SETTINGS -> Icons.Default.Settings
                }
                val label = if (tab == NavTab.QUEUE && queueCount > 0) "Queue ($queueCount)" else tab.label
                NavRailItem(
                    label = label,
                    icon = icon,
                    selected = tab == selectedTab,
                    onClick = { onSelectTab(tab) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        // Unmodified official Powered by iBroadcast logo (required by developer branding guide)
        Image(
            painter = painterResource(id = R.drawable.ic_powered_by_ibroadcast),
            contentDescription = "Powered by iBroadcast",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .aspectRatio(338.7f / 79.5f),
        )
    }
}

@Composable
private fun NavRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val bg = when {
        focused -> SurfaceHighlight
        selected -> BrandPrimary.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when {
                focused -> Color.White
                selected -> BrandAccent
                else -> TextSecondary
            },
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = if (selected || focused) Color.White else TextSecondary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeDashboardView(
    library: LibraryData,
    radioPresets: List<RadioStationPreset>,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onOpenAlbum: (Album) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenGenre: (GenreGroup) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
    onRefreshLibrary: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    SectionHeader("Your Library")
                    Text(
                        text = "${library.albums.size} albums • ${library.albumArtists.size} album artists • ${library.tracks.size} tracks",
                        color = TextSecondary,
                        fontSize = 14.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton("My Radio Mix", Icons.Default.Radio, primary = true) {
                        val mix = radioPresets.firstOrNull()?.seed ?: RadioSeed.LibraryMixSeed(null)
                        onStartRadio(mix)
                    }
                    TvActionButton("Shuffle Library", Icons.Default.Shuffle) {
                        val sample = library.tracks.values.shuffled().take(500)
                        onPlayTracks(sample, 0, false)
                    }
                    TvActionButton("Sync", Icons.Default.Refresh) {
                        onRefreshLibrary()
                    }
                }
            }
        }

        if (radioPresets.isNotEmpty()) {
            item {
                SubSectionHeader("Quick Radio Stations")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(radioPresets.take(10), key = { it.id }) { preset ->
                        MediaCard(
                            title = preset.seed.title,
                            subtitle = preset.seed.subtitle,
                            artworkUrl = artworkUrlFor(preset.seed.artworkId, 300),
                            badge = if (preset.seed is RadioSeed.MoodSeed) "MOOD" else "RADIO",
                            onClick = { onStartRadio(preset.seed) },
                            modifier = Modifier.width(176.dp),
                        )
                    }
                }
            }
        }

        if (library.recentlyAddedAlbums.isNotEmpty()) {
            item {
                SubSectionHeader("Recently Added Albums")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(library.recentlyAddedAlbums, key = { it.id }) { album ->
                        MediaCard(
                            title = album.name,
                            subtitle = buildAlbumSubtitle(album),
                            artworkUrl = artworkUrlFor(album.artworkId, 300),
                            onClick = { onOpenAlbum(album) },
                            modifier = Modifier.width(176.dp),
                        )
                    }
                }
            }
        }

        if (library.playlists.isNotEmpty()) {
            item {
                SubSectionHeader("Playlists")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(library.playlists, key = { it.id }) { playlist ->
                        MediaCard(
                            title = playlist.name,
                            subtitle = "${playlist.trackIds.size} tracks",
                            artworkUrl = artworkUrlFor(playlist.artworkId, 300),
                            onClick = { onOpenPlaylist(playlist) },
                            modifier = Modifier.width(176.dp),
                        )
                    }
                }
            }
        }

        if (library.genres.isNotEmpty()) {
            item {
                SubSectionHeader("Top Genres")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(library.genres.take(15), key = { it.name }) { genre ->
                        MediaCard(
                            title = genre.name,
                            subtitle = "${genre.albumIds.size} albums • ${genre.trackIds.size} tracks",
                            artworkUrl = artworkUrlFor(genre.artworkId, 300),
                            onClick = { onOpenGenre(genre) },
                            modifier = Modifier.width(164.dp),
                        )
                    }
                }
            }
        }

        if (library.topPlayedTracks.isNotEmpty()) {
            item {
                SubSectionHeader("Most Played")
            }
            itemsIndexed(library.topPlayedTracks.take(12), key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    index = index + 1,
                    isPlaying = track.id == currentTrackId,
                    artworkUrl = artworkUrlFor(track.artworkId, 150),
                    extraMeta = "${track.plays} plays",
                    onClick = { onPlayTracks(library.topPlayedTracks, index, false) },
                    onStartRadio = { onStartRadio(RadioSeed.TrackSeed(track)) },
                    onAddToQueue = { onAddToQueue(listOf(track), "Queued \"${track.title}\"") },
                )
            }
        }
    }
}

@Composable
private fun RadioHubView(
    presets: List<RadioStationPreset>,
    activeRadio: RadioSeed?,
    currentTrack: Track?,
    artworkUrlFor: (String?, Int) -> String?,
    onStartRadio: (RadioSeed) -> Unit,
    onSaveRadioPlaylist: () -> Unit,
) {
    val grouped = remember(presets) { presets.groupBy { it.category } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    SectionHeader("Radio")
                    Text(
                        text = "Powered by iBroadcast's server-side mood & track-similarity engine",
                        color = TextSecondary,
                        fontSize = 14.sp,
                    )
                }
                if (currentTrack != null) {
                    TvActionButton(
                        label = "Radio from \"${currentTrack.title.take(20)}\"",
                        icon = Icons.Default.Radio,
                        primary = true,
                    ) {
                        onStartRadio(RadioSeed.TrackSeed(currentTrack))
                    }
                }
            }
        }

        if (activeRadio != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrandPrimary.copy(alpha = 0.2f))
                        .border(1.dp, BrandAccent, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        ArtworkBox(artworkUrl = artworkUrlFor(activeRadio.artworkId, 150), sizeDp = 56)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text("NOW PLAYING RADIO", color = BrandAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(activeRadio.title, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text(activeRadio.subtitle, color = TextSecondary, fontSize = 13.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton("Save Playlist", Icons.AutoMirrored.Filled.PlaylistAdd) {
                            onSaveRadioPlaylist()
                        }
                        TvActionButton("Refresh Mix", Icons.Default.Refresh, primary = true) {
                            onStartRadio(activeRadio)
                        }
                    }
                }
            }
        }

        grouped.forEach { (category, stations) ->
            item(key = "cat_$category") {
                SubSectionHeader(category)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(stations, key = { it.id }) { preset ->
                        MediaCard(
                            title = preset.seed.title,
                            subtitle = preset.seed.subtitle,
                            artworkUrl = artworkUrlFor(preset.seed.artworkId, 300),
                            badge = if (preset.seed is RadioSeed.MoodSeed) "MOOD" else "RADIO",
                            onClick = { onStartRadio(preset.seed) },
                            modifier = Modifier.width(180.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoreGridItemFocusEffect(
    restoreFocusId: String?,
    gridState: LazyGridState,
    focusRequester: FocusRequester,
    indexOfId: (String) -> Int,
    onFocusRestored: () -> Unit,
) {
    LaunchedEffect(restoreFocusId) {
        if (restoreFocusId != null) {
            val idx = indexOfId(restoreFocusId)
            if (idx >= 0) {
                // Let the first layout pass apply the preserved LazyGridState before checking visibility
                withFrameNanos { }
                val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == idx }
                if (!isVisible) {
                    gridState.scrollToItem(idx)
                    withFrameNanos { }
                }
                runCatching { focusRequester.requestFocus() }
            }
            onFocusRestored()
        }
    }
}

@Composable
private fun AlbumsGridView(
    albums: List<Album>,
    sortOrder: AlbumSortOrder,
    gridState: LazyGridState,
    restoreFocusId: String?,
    onFocusRestored: () -> Unit,
    artworkUrlFor: (String?, Int) -> String?,
    onSortChange: (AlbumSortOrder) -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    val sortedAlbums = remember(albums, sortOrder) {
        when (sortOrder) {
            AlbumSortOrder.TITLE_ASC ->
                albums.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })
            AlbumSortOrder.TITLE_DESC ->
                albums.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })
            AlbumSortOrder.ARTIST_ASC ->
                albums.sortedWith(
                    compareBy<Album, String>(String.CASE_INSENSITIVE_ORDER) { it.artistName.sortKeyIgnoringArticle() }
                        .thenByDescending { it.year }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
            AlbumSortOrder.YEAR_DESC ->
                albums.sortedWith(
                    compareByDescending<Album> { it.year }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
            AlbumSortOrder.YEAR_ASC ->
                albums.sortedWith(
                    compareBy<Album> { if (it.year <= 0) Int.MAX_VALUE else it.year }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
            AlbumSortOrder.RECENTLY_ADDED ->
                albums.sortedByDescending { it.latestUploadedOn }
            AlbumSortOrder.MOST_PLAYED ->
                albums.sortedWith(
                    compareByDescending<Album> { it.totalPlays }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
            AlbumSortOrder.RATING_DESC ->
                albums.sortedWith(
                    compareByDescending<Album> { it.rating }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
        }
    }

    val scope = rememberCoroutineScope()
    val restoreFocusRequester = remember { FocusRequester() }

    RestoreGridItemFocusEffect(
        restoreFocusId = restoreFocusId,
        gridState = gridState,
        focusRequester = restoreFocusRequester,
        indexOfId = { id -> sortedAlbums.indexOfFirst { it.id == id } },
        onFocusRestored = onFocusRestored,
    )

    val alphaIndexMap = remember(sortedAlbums, sortOrder) {
        if (!sortOrder.supportsAlphaJump) emptyMap()
        else buildMap {
            sortedAlbums.forEachIndexed { idx, album ->
                val key = if (sortOrder == AlbumSortOrder.ARTIST_ASC) album.artistName else album.name
                val bucket = key.alphaBucket()
                putIfAbsent(bucket, idx)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        SectionHeader("Albums (${sortedAlbums.size})")
        Spacer(Modifier.height(8.dp))

        // Sort Chips Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(AlbumSortOrder.entries) { opt ->
                FilterChipButton(
                    label = opt.label,
                    selected = opt == sortOrder,
                    onClick = {
                        onSortChange(opt)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
            }
        }

        if (alphaIndexMap.isNotEmpty()) {
            AlphaJumpBar(available = alphaIndexMap.keys) { letter ->
                alphaIndexMap[letter]?.let { idx ->
                    scope.launch { gridState.scrollToItem(idx) }
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(sortedAlbums, key = { it.id }) { album ->
                MediaCard(
                    title = album.name,
                    subtitle = buildAlbumSubtitle(album),
                    artworkUrl = artworkUrlFor(album.artworkId, 300),
                    onClick = { onAlbumClick(album) },
                    modifier = if (album.id == restoreFocusId) {
                        Modifier.focusRequester(restoreFocusRequester)
                    } else Modifier,
                )
            }
        }
    }
}

@Composable
private fun ArtistsGridView(
    albumArtists: List<Artist>,
    allArtists: List<Artist>,
    showAllTrackArtists: Boolean,
    sortOrder: ArtistSortOrder,
    gridState: LazyGridState,
    restoreFocusId: String?,
    onFocusRestored: () -> Unit,
    artworkUrlFor: (String?, Int) -> String?,
    onToggleAllArtists: (Boolean) -> Unit,
    onSortChange: (ArtistSortOrder) -> Unit,
    onArtistClick: (Artist) -> Unit,
) {
    val source = if (showAllTrackArtists) allArtists else albumArtists
    val sortedArtists = remember(source, sortOrder) {
        when (sortOrder) {
            ArtistSortOrder.NAME_ASC ->
                source.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })
            ArtistSortOrder.NAME_DESC ->
                source.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() })
            ArtistSortOrder.MOST_ALBUMS ->
                source.sortedWith(
                    compareByDescending<Artist> { it.albumIds.size }
                        .thenByDescending { it.trackIds.size }
                )
            ArtistSortOrder.MOST_TRACKS ->
                source.sortedWith(
                    compareByDescending<Artist> { it.trackIds.size }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.sortKeyIgnoringArticle() }
                )
            ArtistSortOrder.RECENTLY_ADDED ->
                source.sortedByDescending { it.latestUploadedOn }
        }
    }

    val scope = rememberCoroutineScope()
    val restoreFocusRequester = remember { FocusRequester() }

    RestoreGridItemFocusEffect(
        restoreFocusId = restoreFocusId,
        gridState = gridState,
        focusRequester = restoreFocusRequester,
        indexOfId = { id -> sortedArtists.indexOfFirst { it.id == id } },
        onFocusRestored = onFocusRestored,
    )

    val alphaIndexMap = remember(sortedArtists, sortOrder) {
        if (!sortOrder.supportsAlphaJump) emptyMap()
        else buildMap {
            sortedArtists.forEachIndexed { idx, artist ->
                putIfAbsent(artist.name.alphaBucket(), idx)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeader(
                if (showAllTrackArtists) "All Artists (${sortedArtists.size})"
                else "Album Artists (${sortedArtists.size})"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipButton(
                    label = "Album Artists (${albumArtists.size})",
                    selected = !showAllTrackArtists,
                    onClick = {
                        onToggleAllArtists(false)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
                FilterChipButton(
                    label = "All Track Artists (${allArtists.size})",
                    selected = showAllTrackArtists,
                    onClick = {
                        onToggleAllArtists(true)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(ArtistSortOrder.entries) { opt ->
                FilterChipButton(
                    label = opt.label,
                    selected = opt == sortOrder,
                    onClick = {
                        onSortChange(opt)
                        scope.launch { gridState.scrollToItem(0) }
                    },
                )
            }
        }

        if (alphaIndexMap.isNotEmpty()) {
            AlphaJumpBar(available = alphaIndexMap.keys) { letter ->
                alphaIndexMap[letter]?.let { idx ->
                    scope.launch { gridState.scrollToItem(idx) }
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(sortedArtists, key = { it.id }) { artist ->
                val sub = if (artist.albumIds.isNotEmpty()) {
                    "${artist.albumIds.size} album${if (artist.albumIds.size == 1) "" else "s"} • ${artist.trackIds.size} tracks"
                } else {
                    "${artist.trackIds.size} tracks"
                }
                MediaCard(
                    title = artist.name,
                    subtitle = sub,
                    artworkUrl = artworkUrlFor(artist.artworkId, 300),
                    onClick = { onArtistClick(artist) },
                    modifier = if (artist.id == restoreFocusId) {
                        Modifier.focusRequester(restoreFocusRequester)
                    } else Modifier,
                )
            }
        }
    }
}

@Composable
private fun GenresGridView(
    genres: List<GenreGroup>,
    gridState: LazyGridState,
    restoreFocusId: String?,
    onFocusRestored: () -> Unit,
    artworkUrlFor: (String?, Int) -> String?,
    onGenreClick: (GenreGroup) -> Unit,
) {
    val restoreFocusRequester = remember { FocusRequester() }
    RestoreGridItemFocusEffect(
        restoreFocusId = restoreFocusId,
        gridState = gridState,
        focusRequester = restoreFocusRequester,
        indexOfId = { name -> genres.indexOfFirst { it.name == name } },
        onFocusRestored = onFocusRestored,
    )

    Column(Modifier.fillMaxSize()) {
        SectionHeader("Genres (${genres.size})")
        if (genres.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No genres tagged in your library.", color = TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(genres, key = { it.name }) { genre ->
                    MediaCard(
                        title = genre.name,
                        subtitle = "${genre.albumIds.size} albums • ${genre.trackIds.size} tracks",
                        artworkUrl = artworkUrlFor(genre.artworkId, 300),
                        onClick = { onGenreClick(genre) },
                        modifier = if (genre.name == restoreFocusId) {
                            Modifier.focusRequester(restoreFocusRequester)
                        } else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsGrid(
    playlists: List<Playlist>,
    gridState: LazyGridState,
    restoreFocusId: String?,
    onFocusRestored: () -> Unit,
    artworkUrlFor: (String?, Int) -> String?,
    onPlaylistClick: (Playlist) -> Unit,
) {
    val restoreFocusRequester = remember { FocusRequester() }
    RestoreGridItemFocusEffect(
        restoreFocusId = restoreFocusId,
        gridState = gridState,
        focusRequester = restoreFocusRequester,
        indexOfId = { id -> playlists.indexOfFirst { it.id == id } },
        onFocusRestored = onFocusRestored,
    )

    Column(Modifier.fillMaxSize()) {
        SectionHeader("Playlists (${playlists.size})")
        if (playlists.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No playlists found in your library.", color = TextSecondary)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(playlists, key = { it.id }) { playlist ->
                    MediaCard(
                        title = playlist.name,
                        subtitle = "${playlist.trackIds.size} tracks",
                        artworkUrl = artworkUrlFor(playlist.artworkId, 300),
                        onClick = { onPlaylistClick(playlist) },
                        modifier = if (playlist.id == restoreFocusId) {
                            Modifier.focusRequester(restoreFocusRequester)
                        } else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun TracksListView(
    tracks: List<Track>,
    sortOrder: TrackSortOrder,
    listState: LazyListState,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onSortChange: (TrackSortOrder) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val sortedTracks = remember(tracks, sortOrder) {
        when (sortOrder) {
            TrackSortOrder.TITLE_ASC ->
                tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.sortKeyIgnoringArticle() })
            TrackSortOrder.ARTIST_ASC ->
                tracks.sortedWith(
                    compareBy<Track, String>(String.CASE_INSENSITIVE_ORDER) { it.artistName.sortKeyIgnoringArticle() }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.albumName.sortKeyIgnoringArticle() }
                        .thenBy { it.trackNumber }
                )
            TrackSortOrder.RECENTLY_ADDED ->
                tracks.sortedByDescending { it.uploadedOn }
            TrackSortOrder.MOST_PLAYED ->
                tracks.sortedByDescending { it.plays }
            TrackSortOrder.RATING_DESC ->
                tracks.sortedByDescending { it.rating }
        }
    }

    val scope = rememberCoroutineScope()

    val alphaIndexMap = remember(sortedTracks, sortOrder) {
        if (!sortOrder.supportsAlphaJump) emptyMap()
        else buildMap {
            sortedTracks.forEachIndexed { idx, track ->
                val key = if (sortOrder == TrackSortOrder.ARTIST_ASC) track.artistName else track.title
                putIfAbsent(key.alphaBucket(), idx)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeader("Tracks (${sortedTracks.size})")
            TvActionButton("Shuffle Tracks", Icons.Default.Shuffle, primary = true) {
                onPlayTracks(sortedTracks.shuffled().take(500), 0, false)
            }
        }
        Spacer(Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(TrackSortOrder.entries) { opt ->
                FilterChipButton(
                    label = opt.label,
                    selected = opt == sortOrder,
                    onClick = {
                        onSortChange(opt)
                        scope.launch { listState.scrollToItem(0) }
                    },
                )
            }
        }

        if (alphaIndexMap.isNotEmpty()) {
            AlphaJumpBar(available = alphaIndexMap.keys) { letter ->
                alphaIndexMap[letter]?.let { idx ->
                    scope.launch { listState.scrollToItem(idx) }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(sortedTracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    index = index + 1,
                    isPlaying = track.id == currentTrackId,
                    artworkUrl = artworkUrlFor(track.artworkId, 150),
                    extraMeta = if (sortOrder == TrackSortOrder.MOST_PLAYED && track.plays > 0) "${track.plays} plays" else null,
                    onClick = {
                        // Cap large-library queue window around clicked track so ExoPlayer loads instantaneously
                        val start = (index - 20).coerceAtLeast(0)
                        val end = (index + 200).coerceAtMost(sortedTracks.size)
                        val window = sortedTracks.subList(start, end)
                        onPlayTracks(window, index - start, false)
                    },
                    onStartRadio = { onStartRadio(RadioSeed.TrackSeed(track)) },
                    onAddToQueue = { onAddToQueue(listOf(track), "Queued \"${track.title}\"") },
                )
            }
        }
    }
}

@Composable
private fun QueueView(
    playbackState: PlaybackUiState,
    artworkUrlFor: (String?, Int) -> String?,
    onJumpToIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionHeader("Up Next Queue (${playbackState.queue.size})")
            if (playbackState.queue.isNotEmpty()) {
                TvActionButton("Clear Queue", Icons.Default.DeleteSweep) {
                    onClearQueue()
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (playbackState.queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Queue is empty. Play an album, playlist, or track to start listening.", color = TextSecondary)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                itemsIndexed(playbackState.queue, key = { idx, t -> "${idx}_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        index = idx + 1,
                        isPlaying = idx == playbackState.queueIndex,
                        artworkUrl = artworkUrlFor(track.artworkId, 150),
                        extraMeta = if (idx == playbackState.queueIndex) "Now Playing" else null,
                        onClick = { onJumpToIndex(idx) },
                        onAddToQueue = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumDetailView(
    album: Album,
    library: LibraryData,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onPlayNext: (List<Track>, String?) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val tracks = remember(album, library) {
        album.trackIds.mapNotNull { library.tracks[it] }
    }
    DetailHeaderAndTracks(
        title = album.name,
        subtitle = buildString {
            append(album.artistName)
            if (album.year > 0) append(" • ${album.year}")
            if (album.genre.isNotBlank()) append(" • ${album.genre}")
            append(" • ${tracks.size} tracks")
            if (album.totalDurationSeconds > 0) append(" • ${formatDuration(album.totalDurationSeconds * 1000L)}")
        },
        artworkUrl = artworkUrlFor(album.artworkId, 300),
        tracks = tracks,
        currentTrackId = currentTrackId,
        artworkUrlFor = artworkUrlFor,
        onPlayTracks = onPlayTracks,
        onStartHeaderRadio = { onStartRadio(RadioSeed.AlbumSeed(album)) },
        onStartTrackRadio = { t -> onStartRadio(RadioSeed.TrackSeed(t)) },
        onPlayNext = { onPlayNext(tracks, "Playing \"${album.name}\" next") },
        onAddToQueue = { onAddToQueue(tracks, "Added \"${album.name}\" to queue") },
        onQueueSingleTrack = { t -> onAddToQueue(listOf(t), "Queued \"${t.title}\"") },
    )
}

@Composable
private fun PlaylistDetailView(
    playlist: Playlist,
    library: LibraryData,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onPlayNext: (List<Track>, String?) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val tracks = remember(playlist, library) {
        playlist.trackIds.mapNotNull { library.tracks[it] }
    }
    val totalDur = remember(tracks) { tracks.sumOf { it.lengthSeconds } }
    DetailHeaderAndTracks(
        title = playlist.name,
        subtitle = buildString {
            append("${tracks.size} tracks")
            if (totalDur > 0) append(" • ${formatDuration(totalDur * 1000L)}")
            if (playlist.description.isNotBlank()) append(" • ${playlist.description}")
        },
        artworkUrl = artworkUrlFor(playlist.artworkId, 300),
        tracks = tracks,
        currentTrackId = currentTrackId,
        artworkUrlFor = artworkUrlFor,
        onPlayTracks = onPlayTracks,
        onStartHeaderRadio = tracks.firstOrNull()?.let { first -> { onStartRadio(RadioSeed.TrackSeed(first)) } },
        onStartTrackRadio = { t -> onStartRadio(RadioSeed.TrackSeed(t)) },
        onPlayNext = { onPlayNext(tracks, "Playing \"${playlist.name}\" next") },
        onAddToQueue = { onAddToQueue(tracks, "Added \"${playlist.name}\" to queue") },
        onQueueSingleTrack = { t -> onAddToQueue(listOf(t), "Queued \"${t.title}\"") },
    )
}

@Composable
private fun ArtistDetailView(
    artist: Artist,
    library: LibraryData,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onOpenAlbum: (Album) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onPlayNext: (List<Track>, String?) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val artistAlbums = remember(artist, library) {
        val albumIdSet = artist.albumIds.toSet()
        library.albums
            .filter { it.id in albumIdSet || it.artistId == artist.id }
            .sortedWith(compareByDescending<Album> { it.year }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    val tracks = remember(artist, library) {
        artist.trackIds.mapNotNull { library.tracks[it] }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                ArtworkBox(artworkUrl = artworkUrlFor(artist.artworkId, 300), sizeDp = 128)
                Spacer(Modifier.width(24.dp))
                Column {
                    Text(artist.name, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${artistAlbums.size} album${if (artistAlbums.size == 1) "" else "s"} • ${tracks.size} tracks",
                        color = TextSecondary,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton("Play All", Icons.Default.PlayArrow, primary = true) {
                            onPlayTracks(tracks, 0, false)
                        }
                        TvActionButton("Start Radio", Icons.Default.Radio) {
                            onStartRadio(RadioSeed.ArtistSeed(artist))
                        }
                        TvActionButton("Shuffle", Icons.Default.Shuffle) {
                            onPlayTracks(tracks, 0, true)
                        }
                        TvActionButton("Play Next", Icons.Default.QueuePlayNext) {
                            onPlayNext(tracks.take(100), "Playing ${artist.name} next")
                        }
                        TvActionButton("Queue", Icons.AutoMirrored.Filled.PlaylistAdd) {
                            onAddToQueue(tracks.take(100), "Added ${artist.name} to queue")
                        }
                    }
                }
            }
        }

        if (artistAlbums.isNotEmpty()) {
            item {
                SubSectionHeader("Albums (${artistAlbums.size})")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(artistAlbums, key = { it.id }) { album ->
                        MediaCard(
                            title = album.name,
                            subtitle = buildString {
                                if (album.year > 0) append("${album.year} • ")
                                append("${album.trackIds.size} tracks")
                            },
                            artworkUrl = artworkUrlFor(album.artworkId, 300),
                            onClick = { onOpenAlbum(album) },
                            modifier = Modifier.width(174.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                SubSectionHeader("Tracks (${tracks.size})")
            }
        }

        itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
            TrackRow(
                track = track,
                index = index + 1,
                isPlaying = track.id == currentTrackId,
                artworkUrl = artworkUrlFor(track.artworkId, 150),
                onClick = { onPlayTracks(tracks, index, false) },
                onStartRadio = { onStartRadio(RadioSeed.TrackSeed(track)) },
                onAddToQueue = { onAddToQueue(listOf(track), "Queued \"${track.title}\"") },
            )
        }
    }
}

@Composable
private fun GenreDetailView(
    genre: GenreGroup,
    library: LibraryData,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onOpenAlbum: (Album) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onPlayNext: (List<Track>, String?) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val genreAlbums = remember(genre, library) {
        val ids = genre.albumIds.toSet()
        library.albums.filter { it.id in ids }
    }
    val tracks = remember(genre, library) {
        genre.trackIds.mapNotNull { library.tracks[it] }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                ArtworkBox(artworkUrl = artworkUrlFor(genre.artworkId, 300), sizeDp = 128)
                Spacer(Modifier.width(24.dp))
                Column {
                    Text(genre.name, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("${genreAlbums.size} albums • ${tracks.size} tracks", color = TextSecondary, fontSize = 15.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionButton("Start Radio", Icons.Default.Radio, primary = true) {
                            onStartRadio(RadioSeed.GenreSeed(genre))
                        }
                        TvActionButton("Play All", Icons.Default.PlayArrow) {
                            onPlayTracks(tracks.take(300), 0, false)
                        }
                        TvActionButton("Shuffle", Icons.Default.Shuffle) {
                            onPlayTracks(tracks.shuffled().take(300), 0, false)
                        }
                        TvActionButton("Queue", Icons.AutoMirrored.Filled.PlaylistAdd) {
                            onAddToQueue(tracks.take(100), "Added ${genre.name} to queue")
                        }
                    }
                }
            }
        }

        if (genreAlbums.isNotEmpty()) {
            item {
                SubSectionHeader("Albums (${genreAlbums.size})")
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(genreAlbums.take(40), key = { it.id }) { album ->
                        MediaCard(
                            title = album.name,
                            subtitle = buildAlbumSubtitle(album),
                            artworkUrl = artworkUrlFor(album.artworkId, 300),
                            onClick = { onOpenAlbum(album) },
                            modifier = Modifier.width(174.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                SubSectionHeader("Tracks (${tracks.size})")
            }
        }

        itemsIndexed(tracks.take(300), key = { _, t -> t.id }) { index, track ->
            TrackRow(
                track = track,
                index = index + 1,
                isPlaying = track.id == currentTrackId,
                artworkUrl = artworkUrlFor(track.artworkId, 150),
                onClick = { onPlayTracks(tracks.take(300), index, false) },
                onStartRadio = { onStartRadio(RadioSeed.TrackSeed(track)) },
                onAddToQueue = { onAddToQueue(listOf(track), "Queued \"${track.title}\"") },
            )
        }
    }
}

@Composable
private fun DetailHeaderAndTracks(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    tracks: List<Track>,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartHeaderRadio: (() -> Unit)?,
    onStartTrackRadio: (Track) -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onQueueSingleTrack: (Track) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp),
        ) {
            ArtworkBox(artworkUrl = artworkUrl, sizeDp = 136)
            Spacer(Modifier.width(24.dp))
            Column {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(text = subtitle, color = TextSecondary, fontSize = 15.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton("Play All", Icons.Default.PlayArrow, primary = true) {
                        onPlayTracks(tracks, 0, false)
                    }
                    if (onStartHeaderRadio != null) {
                        TvActionButton("Start Radio", Icons.Default.Radio, onClick = onStartHeaderRadio)
                    }
                    TvActionButton("Shuffle", Icons.Default.Shuffle) {
                        onPlayTracks(tracks, 0, true)
                    }
                    TvActionButton("Play Next", Icons.Default.QueuePlayNext, onClick = onPlayNext)
                    TvActionButton("Queue", Icons.AutoMirrored.Filled.PlaylistAdd, onClick = onAddToQueue)
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                TrackRow(
                    track = track,
                    index = if (track.trackNumber > 0) track.trackNumber else index + 1,
                    isPlaying = track.id == currentTrackId,
                    artworkUrl = artworkUrlFor(track.artworkId, 150),
                    onClick = { onPlayTracks(tracks, index, false) },
                    onStartRadio = { onStartTrackRadio(track) },
                    onAddToQueue = { onQueueSingleTrack(track) },
                )
            }
        }
    }
}

@Composable
private fun MediaCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (focused) SurfaceHighlight else SurfaceDark)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(BgDark),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ib_placeholder_art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(BrandPrimary.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badge,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            color = TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrackRow(
    track: Track,
    index: Int,
    isPlaying: Boolean,
    artworkUrl: String?,
    extraMeta: String? = null,
    onClick: () -> Unit,
    onStartRadio: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        focused -> SurfaceHighlight
                        isPlaying -> BrandPrimary.copy(alpha = 0.25f)
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (focused) 2.dp else 0.dp,
                    color = if (focused) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(8.dp),
                )
                .clickable(interactionSource = interactionSource, indication = null) { onClick() }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$index",
                color = if (isPlaying) BrandAccent else TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.width(34.dp),
            )
            ArtworkBox(artworkUrl = artworkUrl, sizeDp = 40)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isPlaying) BrandAccent else TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${track.artistName} • ${track.albumName}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!extraMeta.isNullOrBlank()) {
                Spacer(Modifier.width(10.dp))
                Text(text = extraMeta, color = BrandAccent, fontSize = 12.sp)
            }
            if (track.rating > 0) {
                Spacer(Modifier.width(10.dp))
                Text(text = "★".repeat(track.rating.coerceAtMost(5)), color = BrandSilver, fontSize = 11.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = formatDuration(track.lengthSeconds * 1000L),
                color = TextSecondary,
                fontSize = 13.sp,
            )
        }

        if (onStartRadio != null) {
            Spacer(Modifier.width(6.dp))
            TvIconButton(
                icon = Icons.Default.Radio,
                contentDesc = "Start Song Radio",
                sizeDp = 36,
                onClick = onStartRadio,
            )
        }

        if (onAddToQueue != null) {
            Spacer(Modifier.width(4.dp))
            TvIconButton(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDesc = "Add to Queue",
                sizeDp = 36,
                onClick = onAddToQueue,
            )
        }
    }
}

@Composable
private fun SearchView(
    query: String,
    library: LibraryData,
    currentTrackId: String?,
    artworkUrlFor: (String?, Int) -> String?,
    onQueryChange: (String) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenGenre: (GenreGroup) -> Unit,
    onPlayTracks: (List<Track>, Int, Boolean) -> Unit,
    onStartRadio: (RadioSeed) -> Unit,
    onAddToQueue: (List<Track>, String?) -> Unit,
) {
    val q = query.trim()
    val matchedAlbumArtists = remember(q, library) {
        if (q.length < 2) emptyList()
        else library.albumArtists.filter { it.name.contains(q, ignoreCase = true) }.take(12)
    }
    val matchedAlbums = remember(q, library) {
        if (q.length < 2) emptyList()
        else library.albums.filter {
            it.name.contains(q, ignoreCase = true) || it.artistName.contains(q, ignoreCase = true)
        }.take(16)
    }
    val matchedGenres = remember(q, library) {
        if (q.length < 2) emptyList()
        else library.genres.filter { it.name.contains(q, ignoreCase = true) }.take(8)
    }
    val matchedTracks = remember(q, library) {
        if (q.length < 2) emptyList()
        else library.allTracksSorted.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artistName.contains(q, ignoreCase = true) ||
                it.albumName.contains(q, ignoreCase = true)
        }.take(60)
    }

    Column(Modifier.fillMaxSize()) {
        SectionHeader("Search Library")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            label = { Text("Search artists, albums, genres, or tracks…") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandAccent,
                unfocusedBorderColor = TextSecondary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))

        if (q.length < 2) {
            Text("Type at least 2 characters to search your library.", color = TextSecondary)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (matchedAlbumArtists.isNotEmpty()) {
                    item {
                        SubSectionHeader("Album Artists")
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(matchedAlbumArtists, key = { it.id }) { artist ->
                                MediaCard(
                                    title = artist.name,
                                    subtitle = "${artist.albumIds.size} albums • ${artist.trackIds.size} tracks",
                                    artworkUrl = artworkUrlFor(artist.artworkId, 300),
                                    onClick = { onOpenArtist(artist) },
                                    modifier = Modifier.width(164.dp),
                                )
                            }
                        }
                    }
                }
                if (matchedAlbums.isNotEmpty()) {
                    item {
                        SubSectionHeader("Albums")
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(matchedAlbums, key = { it.id }) { album ->
                                MediaCard(
                                    title = album.name,
                                    subtitle = buildAlbumSubtitle(album),
                                    artworkUrl = artworkUrlFor(album.artworkId, 300),
                                    onClick = { onOpenAlbum(album) },
                                    modifier = Modifier.width(164.dp),
                                )
                            }
                        }
                    }
                }
                if (matchedGenres.isNotEmpty()) {
                    item {
                        SubSectionHeader("Genres")
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(matchedGenres, key = { it.name }) { genre ->
                                FilterChipButton(
                                    label = "${genre.name} (${genre.trackIds.size})",
                                    selected = false,
                                    onClick = { onOpenGenre(genre) },
                                )
                            }
                        }
                    }
                }
                if (matchedTracks.isNotEmpty()) {
                    item {
                        SubSectionHeader("Tracks (${matchedTracks.size})")
                    }
                    itemsIndexed(matchedTracks, key = { _, t -> t.id }) { index, track ->
                        TrackRow(
                            track = track,
                            index = index + 1,
                            isPlaying = track.id == currentTrackId,
                            artworkUrl = artworkUrlFor(track.artworkId, 150),
                            onClick = { onPlayTracks(matchedTracks, index, false) },
                            onStartRadio = { onStartRadio(RadioSeed.TrackSeed(track)) },
                            onAddToQueue = { onAddToQueue(listOf(track), "Queued \"${track.title}\"") },
                        )
                    }
                }
                if (matchedAlbumArtists.isEmpty() && matchedAlbums.isEmpty() && matchedGenres.isEmpty() && matchedTracks.isEmpty()) {
                    item {
                        Text("No matches for \"$q\".", color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsView(
    library: LibraryData?,
    bitrate: BitrateOption,
    autoVisualizerDelay: AutoVisualizerDelay,
    isLoading: Boolean,
    onSelectBitrate: (BitrateOption) -> Unit,
    onSelectAutoVisualizerDelay: (AutoVisualizerDelay) -> Unit,
    onRefreshLibrary: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        SectionHeader("Settings")

        if (library != null) {
            Text(
                text = "Cached Library: ${library.albumArtists.size} album artists • ${library.allArtists.size} track artists • ${library.albums.size} albums • ${library.tracks.size} tracks • ${library.genres.size} genres • ${library.playlists.size} playlists",
                color = TextSecondary,
                fontSize = 15.sp,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SubSectionHeader("Streaming Quality")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(BitrateOption.entries) { opt ->
                    TvActionButton(
                        label = opt.label,
                        icon = null,
                        primary = opt == bitrate,
                        onClick = { onSelectBitrate(opt) },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SubSectionHeader("Auto-Fade into MilkDrop")
            Text(
                text = "Automatically fade from Full-Screen Now Playing into MilkDrop when idle while playing.",
                color = TextSecondary,
                fontSize = 13.sp,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AutoVisualizerDelay.entries) { opt ->
                    TvActionButton(
                        label = opt.label,
                        icon = null,
                        primary = opt == autoVisualizerDelay,
                        onClick = { onSelectAutoVisualizerDelay(opt) },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TvActionButton(
                label = if (isLoading) "Refreshing…" else "Refresh Library",
                icon = Icons.Default.Refresh,
                primary = true,
                onClick = onRefreshLibrary,
            )
            OutlinedButton(onClick = onSignOut) {
                Text("Sign Out", color = AccentRed, fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(id = R.drawable.ic_powered_by_ibroadcast),
                contentDescription = "Powered by iBroadcast",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(190.dp)
                    .aspectRatio(338.7f / 79.5f),
            )
            Text(
                text = "Independent third-party Fire TV player using the official iBroadcast Developer API (OAuth 2.0). Not an official iBroadcast app.",
                color = TextSecondary,
                fontSize = 13.sp,
            )
            Text(
                text = "MilkDrop visualizer powered by projectM (LGPL-2.1) & ProjectM-Android by John Neerdael, featuring the Cream of the Crop preset pack. Original MilkDrop created by Ryan Geiss.",
                color = TextSecondary.copy(alpha = 0.85f),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AlphaJumpBar(
    available: Set<Char>,
    onLetterClick: (Char) -> Unit,
) {
    val letters = remember { listOf('#') + ('A'..'Z').toList() }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(letters) { ch ->
            val enabled = ch in available
            val interactionSource = remember { MutableInteractionSource() }
            val focused by interactionSource.collectIsFocusedAsState()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            focused -> Color.White
                            enabled -> SurfaceDark
                            else -> Color.Transparent
                        }
                    )
                    .border(
                        width = if (focused) 1.5.dp else 0.dp,
                        color = if (focused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(6.dp),
                    )
                    .then(
                        if (enabled) {
                            Modifier.clickable(interactionSource = interactionSource, indication = null) {
                                onLetterClick(ch)
                            }
                        } else Modifier
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch.toString(),
                    color = when {
                        focused -> BgDark
                        enabled -> BrandSilver
                        else -> TextSecondary.copy(alpha = 0.25f)
                    },
                    fontSize = 12.sp,
                    fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                when {
                    focused -> Color.White
                    selected -> BrandPrimary
                    else -> SurfaceDark
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> BrandAccent
                    else -> SurfaceElevated
                },
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = when {
                focused -> BgDark
                selected -> Color.White
                else -> TextSecondary
            },
            fontSize = 13.sp,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        color = TextPrimary,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun SubSectionHeader(text: String) {
    Text(
        text = text,
        color = TextPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun TvActionButton(
    label: String,
    icon: ImageVector?,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> Color.White
                    primary -> BrandPrimary
                    else -> SurfaceDark
                }
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else SurfaceElevated,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) BgDark else Color.White,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = label,
            color = if (focused) BgDark else Color.White,
            fontSize = 14.sp,
            fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

private fun buildAlbumSubtitle(album: Album): String = buildString {
    append(album.artistName)
    if (album.year > 0) append(" • ${album.year}")
}
