/**
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.player

import android.content.Context
import android.media.session.PlaybackState
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
import androidx.media3.common.PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.common.ResumePolicy
import luci.sixsixsix.powerampache2.domain.errors.AmpPlaybackError
import luci.sixsixsix.powerampache2.domain.errors.AmpPlaybackException
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.PlaybackError
import luci.sixsixsix.powerampache2.domain.errors.UserNotEnabledException
import luci.sixsixsix.powerampache2.domain.models.MediaKey
import luci.sixsixsix.powerampache2.presentation.models.PodcastEpisodeUI
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

// TODO: there's a bunch of unused stuff in here, worth investigation and cleaning

@Singleton
class SimpleMediaServiceHandler @Inject constructor(
    private val playerManager: PlayerManager,
    private val playlistManager: MusicPlaylistManager,
    private val episodeResumeTracker: EpisodeResumeTracker,
    private val errorHandler: ErrorHandler,
    @ApplicationContext private val context: Context
): Player.Listener {
    private val _simpleMediaState = MutableStateFlow<SimpleMediaState>(SimpleMediaState.Initial)
    val simpleMediaState = _simpleMediaState.asStateFlow()
    private var job: Job? = null
    private var errorCounter = 0
    // the pending resume-position lookup, cancellable at teardown (review issue 2.2)
    private var pendingResumeJob: Job? = null

    // todo: this is available to inject from data layer
    private var applicationCoroutineScope: CoroutineScope? = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var applicationPermanentCoroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var mainCoroutineScope: CoroutineScope? = CoroutineScope(Dispatchers.Main + SupervisorJob())

    init {
        L("SERVICE- SimpleMediaServiceHandler init")
        applicationPermanentCoroutineScope.launch {
            playerManager.playerState.collectLatest { pl ->
                if (pl == null) {
                    // the player was released (service teardown): a pending resume lookup
                    // must not come back to life on a new player (review issue 2.2)
                    pendingResumeJob?.cancel()
                    pendingResumeJob = null
                    episodeResumeTracker.onItemStarted(null)
                } else {
                    errorHandler.updateErrorLogMessage("SimpleMediaServiceHandler.init: (SERVICE-) new player received, adding listener")
                    withContext(Dispatchers.Main) {
                        pl.removeListener(this@SimpleMediaServiceHandler) // this shouldn't be necessary
                        pl.addListener(this@SimpleMediaServiceHandler)
                    }
                }
            }
        }
        //player().addListener(this)
    }

    private fun player() = playerManager.player

    fun isPlaying() = player().isPlaying

    fun addMediaItem(mediaItem: MediaItem) {
        player().setMediaItem(mediaItem)
        player().prepare()
    }

    fun addMediaItem(index: Int, mediaItem: MediaItem) {
        player().addMediaItem(index, mediaItem)
        player().prepare()
    }

    fun getMediaItemCount() = player().mediaItemCount

    fun addMediaItemList(mediaItems: List<MediaItem>) {
        if(mediaItems.isEmpty() && player().mediaItemCount == 0) return
        if (player().mediaItemCount > 0 &&
            playlistManager.currentItemState.value?.key?.playerId == player().currentMediaItem?.mediaId) {
            // if the current song of the playlist (if playlist is not empty) corresponds to the current
            // player song, ie. there is a song playing or paused and that song is inside both lists:
            // find current item in the list
            // split current list in 2, before and after current element
            // remove everything from mediaItems except the current
            player().removeMediaItems(0, player().currentMediaItemIndex)
            player().removeMediaItems(player().currentMediaItemIndex + 1, player().mediaItemCount)

            val indexInQueue = mediaItems.map { mediaItem ->  mediaItem.mediaId }.indexOf(player().currentMediaItem?.mediaId)
            if (!isPlaying() && indexInQueue > -1) {
                player().addMediaItem(indexInQueue, mediaItems[indexInQueue])
            }
            if (indexInQueue >= 0 && indexInQueue < mediaItems.size) {
                player().addMediaItems(0, mediaItems.subList(0, indexInQueue))
                player().addMediaItems(
                    player().currentMediaItemIndex + 1,
                    mediaItems.subList(indexInQueue + 1, mediaItems.size)
                )
            } else {
                player().setMediaItems(mediaItems)
            }
        } else {
            player().setMediaItems(mediaItems)
        }
        player().prepare()
    }

    private fun indexOfSong(mediaId: String): Int {
        var indexToSeekTo = -1
        var i = 0
        while(indexToSeekTo == -1 && i < player().mediaItemCount) {
            if (player().getMediaItemAt(i).mediaId == mediaId) {
                indexToSeekTo = i
            }
            ++i
        }
        return indexToSeekTo
    }

    private fun play() {
        // TODO check if there is actually songs in the queue before playing
        //  do the same with forceplay?
        if (simpleMediaState.value == SimpleMediaState.Idle ||
            simpleMediaState.value == SimpleMediaState.Ended ||
            player().playbackState == PlaybackState.STATE_STOPPED ||
            player().playbackState == PlaybackState.STATE_ERROR ||
            player().playbackState == PlaybackState.STATE_NONE) {
            player().prepare()
        }
        player().play()
        _simpleMediaState.value = SimpleMediaState.Playing(isPlaying = player().isPlaying)
        startProgressUpdate()
    }

    fun onPlayerEvent(playerEvent: PlayerEvent) {
        L(playerEvent, player().mediaItemCount, player().currentMediaItem?.mediaId, player().currentMediaItem?.mediaMetadata?.title)
        when (playerEvent) {
            PlayerEvent.Backward -> player().seekBack()
            PlayerEvent.Forward -> player().seekForward()
            PlayerEvent.PlayPause -> {
                if (player().isPlaying) {
                    player().pause()
                    stopProgressUpdate()
                } else {
                    play()
                }
            }
            is PlayerEvent.Stop -> stopProgressUpdate()
            is PlayerEvent.Progress -> player().seekTo((player().duration * playerEvent.newProgress).toLong())
            PlayerEvent.SkipBack -> player().seekToPreviousMediaItem()
            PlayerEvent.SkipForward -> player().seekToNextMediaItem()
            is PlayerEvent.ForcePlay -> {
                val indexToSeekTo = indexOfSong(playerEvent.mediaItem.mediaId)
                if (indexToSeekTo >= 0) {
                    // check if the url is the same
                    val media = player().getMediaItemAt(indexToSeekTo)
                    if (media.localConfiguration?.uri != playerEvent.mediaItem.localConfiguration?.uri) {
                        L("not equals!! ${media.localConfiguration?.uri} ${playerEvent.mediaItem.localConfiguration?.uri}")
                        player().replaceMediaItem(indexToSeekTo, playerEvent.mediaItem)
                        // if testing breaks behaviour, replace with following line
                        // player().replaceMediaItem(indexToSeekTo, media)
                    }

                    player().seekTo(indexToSeekTo, playerEvent.startPositionMs)
                } else {
                    addMediaItem(0, playerEvent.mediaItem)
                    player().seekTo(0, playerEvent.startPositionMs)
                }

                play()
            }
            is PlayerEvent.RepeatToggle -> player().repeatMode =
                when(playerEvent.repeatMode) {
                    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                }
            is PlayerEvent.ShuffleToggle -> player().shuffleModeEnabled = playerEvent.shuffleOn
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        super.onMediaItemTransition(mediaItem, reason)
        seekToSavedEpisodePosition(mediaItem)
        // if the media player is handling a playlist, when changing song update UI accordingly
        try {
            playlistManager.currentQueueState.value.firstOrNull { it.key.playerId == mediaItem?.mediaId }?.let { item ->
                L("onMediaItemTransition - updateCurrentSong(it)")
                playlistManager.updateCurrentSong(newSong = item)

                // update media item if url is invalid
                // TODO generate url from repository and compare here, replace if necessary
//                if (mediaItem?.localConfiguration?.uri != song.songUrl) {
//                    L("equals!! ${media.localConfiguration?.uri} ${playerEvent.mediaItem.localConfiguration?.uri}")
//                    player.replaceMediaItem(indexToSeekTo, media)
//                }
            }
        } catch (e: Exception) {
            L.e("onMediaItemTransition", e)
            _simpleMediaState.value = SimpleMediaState.Error(
                playbackException = AmpPlaybackException(
                    error = PlaybackError(
                        errorCode = AmpPlaybackError.ERROR_MEDIA_TRANSITION,
                        exception = e
                    )
                )
            )
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            ExoPlayer.STATE_IDLE -> {
                L("STATE_IDLE")
                _simpleMediaState.value = SimpleMediaState.Idle
                retryPlay()
            }
            ExoPlayer.STATE_BUFFERING -> {
                L("STATE_BUFFERING")
                _simpleMediaState.value = SimpleMediaState.Buffering(player().currentPosition, player().isPlaying)
            }
            ExoPlayer.STATE_READY -> {
                _simpleMediaState.value = SimpleMediaState.Ready(player().duration)
                L("STATE_READY")
            }
            ExoPlayer.STATE_ENDED -> {
                _simpleMediaState.value = SimpleMediaState.Ended
                L("STATE_ENDED")
                stopCoroutines()
            }
        }
    }

    private fun stopCoroutines() {
        // playback ended: a pending resume lookup is void, but the ended item stays the
        // current one - rewinding or replaying it must keep saving its position
        pendingResumeJob?.cancel()
        pendingResumeJob = null
        episodeResumeTracker.onPlaybackEnded()
        dataSourceErrorCountJob?.cancel()
        dataSourceErrorCountJob = null
        mainCoroutineScope?.cancel()
        mainCoroutineScope = null
        applicationCoroutineScope?.cancel()
        applicationCoroutineScope = null
    }

    override fun onIsLoadingChanged(isLoading: Boolean) {
        L("STATE_isLoading", isLoading)
        _simpleMediaState.value = SimpleMediaState.Loading(isLoading)
    }

    /**
     * A queue transition (auto, skip, repeat) starts the next item at 0. Episodes resume instead.
     * ForcePlay already seeks to the saved position, the tolerance avoids a second seek.
     */
    private fun seekToSavedEpisodePosition(mediaItem: MediaItem?) {
        val playerId = mediaItem?.mediaId
        val generation = episodeResumeTracker.onItemStarted(playerId)
        if (playerId == null || !episodeResumeTracker.isResumePending(generation)) return
        pendingResumeJob?.cancel()
        pendingResumeJob = applicationPermanentCoroutineScope.launch {
            val startPositionMs = episodeResumeTracker.startPositionMs(MediaKey.fromPlayerId(playerId).id)
            withContext(Dispatchers.Main) {
                // the service may have died while the position was being read: use the
                // live player, never the recreating player() getter, so a late lookup
                // cannot conjure a player nobody owns (review issue 2.2)
                val pl = playerManager.playerState.value ?: return@withContext
                // a user seek or a newer item makes this lookup stale
                if (!episodeResumeTracker.isResumePending(generation) ||
                    pl.currentMediaItem?.mediaId != playerId) return@withContext
                episodeResumeTracker.onResumeApplied(generation, startPositionMs)
                if (abs(pl.currentPosition - startPositionMs) > ResumePolicy.SEEK_TOLERANCE_MS) {
                    pl.seekTo(startPositionMs)
                }
            }
        }
    }

    /**
     * Saves the live position of the item the player leaves, and of seeks inside an episode.
     * Called before onMediaItemTransition, when the player position already belongs to the new item.
     */
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        super.onPositionDiscontinuity(oldPosition, newPosition, reason)
        val oldId = oldPosition.mediaItem?.mediaId
        val newId = newPosition.mediaItem?.mediaId
        if (oldId != newId || reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
            episodeResumeTracker.onItemLeft(oldId, oldPosition.positionMs)
        } else if (reason == Player.DISCONTINUITY_REASON_SEEK ||
            reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
            episodeResumeTracker.onSeek(newId, newPosition.positionMs, progressDurationMs())
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        _simpleMediaState.value = SimpleMediaState.Playing(isPlaying = isPlaying)
        if (isPlaying) {
            startProgressUpdate()
        } else {
            episodeResumeTracker.onPause(
                playerId = player().currentMediaItem?.mediaId,
                positionMs = player().currentPosition,
                durationMs = progressDurationMs()
            )
            stopProgressUpdate()
        }
    }

    private fun startProgressUpdate() {
        job?.cancel()
        job = (mainCoroutineScope ?: CoroutineScope(Dispatchers.Main + SupervisorJob()).also {
            mainCoroutineScope = it
        }).launch{
            while (true) {
                delay(500)
                episodeResumeTracker.onProgress(
                    playerId = player().currentMediaItem?.mediaId,
                    positionMs = player().currentPosition,
                    durationMs = progressDurationMs()
                )
                _simpleMediaState.value =
                    SimpleMediaState.Progress(player().currentPosition, player().isPlaying)
            }
        }
    }

    /**
     * the player duration can be unknown (C.TIME_UNSET) for some streams: for an episode use the
     * duration from the server, so a finished episode does not resume at its end
     */
    private fun progressDurationMs(): Long {
        val playerDuration = player().duration
        if (playerDuration > 0) return playerDuration
        val episode = (playlistManager.currentItemState.value as? PodcastEpisodeUI)
            ?.takeIf { it.key.playerId == player().currentMediaItem?.mediaId }
        return if (episode != null && episode.durationSec > 0) episode.durationSec * 1000L else playerDuration
    }

    private fun stopProgressUpdate() {
        job?.cancel()
        job = null
        _simpleMediaState.value = SimpleMediaState.Playing(isPlaying = false)
    }

    @OptIn(UnstableApi::class)
    override fun onPlayerError(error: PlaybackException) {
        val isUserNotEnabledException =
                (error.cause is InvalidResponseCodeException) &&
                        (error.cause as InvalidResponseCodeException).responseCode == 403

        applicationCoroutineScope ?: CoroutineScope(Dispatchers.IO + SupervisorJob()).also {
            applicationCoroutineScope = it
        }.launch {
            when (val cause = error.cause) {
                is HttpDataSourceException -> {
                    // An HTTP error occurred.
                    // It's possible to find out more about the error both by casting and by
                    // querying the cause.
                    if (cause is InvalidResponseCodeException) {
                        //(cause as InvalidResponseCodeException).headerFields
                        if (isUserNotEnabledException) {
                            errorHandler<UserNotEnabledException>(label = "onPlayerError Invalid response code ${cause.responseCode} - ${cause.responseMessage}", UserNotEnabledException(cause.responseMessage ?: "Invalid response code",error, cause.responseCode))
                        } else
                            errorHandler<InvalidResponseCodeException>(label = "onPlayerError Invalid response code ${cause.responseCode} - ${cause.responseMessage}", cause)
                    } else {
                        // Try calling httpError.getCause() to retrieve the underlying cause,
                        // although note that it may be null.
                        errorHandler<HttpDataSourceException>(label = "onPlayerError HttpDataSourceException cause: ${error.cause ?: "null"}", error)
                    }
                }
                else -> {
                    errorHandler<PlaybackException>(label = "onPlayerError PlaybackException", error)
                    updateErrorStateOnPlaybackError(error)
                }
            }
        }
        checkErrorsStop()

        // on datasource not available force skip
        retryPlay(forceSkip = Constants.config.forceSkipOnNetworkError && isHttpConnectionError(error.errorCode))
    }

    private fun isHttpConnectionError(errorCode: Int) =
        (errorCode == ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                errorCode == ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)

    private fun updateErrorStateOnPlaybackError(error: PlaybackException) {
        _simpleMediaState.value = SimpleMediaState.Error(playbackException = AmpPlaybackException(
            error = PlaybackError(
                errorCode = when(error.errorCode) {
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> AmpPlaybackError.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
                    else -> AmpPlaybackError.OTHER
                },
                exception = error
            )
        ))
    }

    private var dataSourceErrorCountJob: Job? = null

    /**
     * if getting 10 errors in 10 seconds, stop playback
     */
    @OptIn(UnstableApi::class)
    private fun checkErrorsStop() {
        if (dataSourceErrorCountJob?.isActive == true) return

        dataSourceErrorCountJob?.cancel()
        dataSourceErrorCountJob = applicationCoroutineScope?.launch {
            val count = errorCounter
            L("SERVICE- errorCounter: $errorCounter")
            delay(5666)
            L("SERVICE- errorCounter after 5s: $errorCounter")

            withContext(Dispatchers.Main) {
                if (errorCounter - count > 30 && !player().isPlaying) {
                    L("SERVICE- stopping player, errors in 5 secs: ${errorCounter - count}")
                    player().stop()
                    playlistManager.reset()
                    errorHandler.resetMessages()
                    //player().release()
                    //context.stopService(Intent(context, SimpleMediaService::class.java))
                }
            }
        }
    }

    private fun retryPlay(forceSkip: Boolean = false) {
        if (!player().isPlaying &&
            player().playbackState == ExoPlayer.STATE_IDLE
            /*&& !player().isLoading  && !isUserNotEnabledException*/) {
            L("retryPlay STATE")
            player().prepare()
            if ((errorCounter++ % Constants.config.playbackErrorRetries == 0) || forceSkip) {
                if (player().hasNextMediaItem())
                    player().seekToNextMediaItem()
            }
        }
    }
}


sealed class SimpleMediaState {
    data object Initial: SimpleMediaState()
    data class Ready(val duration: Long): SimpleMediaState()
    data class Buffering(val progress: Long, val isPlaying: Boolean): SimpleMediaState()
    data class Progress(val progress: Long, val isPlaying: Boolean): SimpleMediaState()
    data class Playing(val isPlaying: Boolean): SimpleMediaState()
    data class Loading(val isLoading: Boolean): SimpleMediaState()
    data class Error(val playbackException: AmpPlaybackException): SimpleMediaState()
    data object Idle: SimpleMediaState()
    data object Ended: SimpleMediaState()
}

sealed class PlayerEvent {
    data object Backward: PlayerEvent()
    data object Forward: PlayerEvent()
    data object SkipBack: PlayerEvent()
    data object SkipForward: PlayerEvent()
    data object PlayPause: PlayerEvent()
    data class ForcePlay(val mediaItem: MediaItem, val startPositionMs: Long = 0L): PlayerEvent()
    data object Stop: PlayerEvent()
    data class Progress(val newProgress: Float): PlayerEvent()
    data class ShuffleToggle(val shuffleOn: Boolean): PlayerEvent()
    data class RepeatToggle(val repeatMode: RepeatMode): PlayerEvent()
}

enum class RepeatMode { OFF, ONE, ALL }
