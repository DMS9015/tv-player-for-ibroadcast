package com.ibroadcast.firetv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ibroadcast.firetv.ui.AuthState
import com.ibroadcast.firetv.ui.IBroadcastTvTheme
import com.ibroadcast.firetv.ui.LibraryScreen
import com.ibroadcast.firetv.ui.LoginScreen
import com.ibroadcast.firetv.ui.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IBroadcastTvTheme {
                val uiState by viewModel.uiState.collectAsState()
                val playbackState by viewModel.playbackState.collectAsState()

                BackHandler(enabled = uiState.detailStack.isNotEmpty()) {
                    viewModel.popDetail()
                }

                when (val auth = uiState.authState) {
                    is AuthState.Authenticated -> {
                        LibraryScreen(
                            uiState = uiState,
                            playbackState = playbackState,
                            artworkUrlFor = { artId, size -> viewModel.api.buildArtworkUrl(artId, size) },
                            onSelectTab = viewModel::selectTab,
                            onOpenDetail = viewModel::openDetail,
                            onPlayTracks = viewModel::playTracks,
                            onStartRadio = viewModel::startRadio,
                            onSaveRadioPlaylist = viewModel::saveCurrentRadioAsPlaylist,
                            onPlayNext = viewModel::playNext,
                            onAddToQueue = viewModel::addToQueue,
                            onJumpToQueueIndex = viewModel.playerManager::jumpToQueueIndex,
                            onClearQueue = viewModel::clearQueue,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onRefreshLibrary = { viewModel.loadLibrary(forceNetwork = true) },
                            onSelectBitrate = viewModel::setBitrate,
                            onSelectAutoVisualizerDelay = viewModel::setAutoVisualizerDelay,
                            onSelectAlbumSort = viewModel::setAlbumSort,
                            onSelectArtistSort = viewModel::setArtistSort,
                            onSelectTrackSort = viewModel::setTrackSort,
                            onToggleAllTrackArtists = viewModel::setShowAllTrackArtists,
                            onSignOut = viewModel::signOut,
                            onTogglePlayPause = viewModel.playerManager::togglePlayPause,
                            onPrev = viewModel.playerManager::skipPrevious,
                            onNext = viewModel.playerManager::skipNext,
                            onRewind = { viewModel.playerManager.seekBy(-15_000L) },
                            onFastForward = { viewModel.playerManager.seekBy(15_000L) },
                            onToggleShuffle = viewModel.playerManager::toggleShuffle,
                            onCycleRepeat = viewModel.playerManager::cycleRepeatMode,
                        )
                    }

                    else -> {
                        LoginScreen(
                            authState = auth,
                            onStartLogin = viewModel::startDeviceLogin,
                            onCancel = viewModel::cancelDeviceLogin,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.playerManager.refreshState()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                viewModel.playerManager.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                viewModel.playerManager.skipNext()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                viewModel.playerManager.skipPrevious()
                true
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                viewModel.playerManager.seekBy(15_000L)
                true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                viewModel.playerManager.seekBy(-15_000L)
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}
