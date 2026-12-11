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
package luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Constants.SEARCH_TIMEOUT
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.startCastPluginActivity
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.PluginRepository
import luci.sixsixsix.powerampache2.domain.PodcastRepository
import luci.sixsixsix.powerampache2.domain.SettingsRepository
import luci.sixsixsix.powerampache2.domain.SongsRepository
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.common.WeakContext
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.models.ErrorLogMessageState
import luci.sixsixsix.powerampache2.domain.errors.models.LogMessageState
import luci.sixsixsix.powerampache2.domain.models.EpisodePosition
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Podcast
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import luci.sixsixsix.powerampache2.domain.models.ServerInfo
import luci.sixsixsix.powerampache2.domain.usecase.DownloadSongUseCase
import luci.sixsixsix.powerampache2.domain.usecase.SessionFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.plugin.IsChromecastPluginInstalled
import luci.sixsixsix.powerampache2.domain.usecase.plugin.SendQueueToChromecastUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.GetLocalSettingsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.IsOfflineModeEnabledUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.OfflineModeFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.ToggleOfflineModeUseCase
import luci.sixsixsix.powerampache2.domain.usecase.songs.IsSongAvailableOfflineUseCase
import luci.sixsixsix.powerampache2.domain.utils.ShareManager
import luci.sixsixsix.powerampache2.player.EpisodeResumeTracker
import luci.sixsixsix.powerampache2.player.MusicController
import luci.sixsixsix.powerampache2.player.MusicPlaylistManager
import luci.sixsixsix.powerampache2.player.PlayableUriResolver
import luci.sixsixsix.powerampache2.player.PlayerEvent
import luci.sixsixsix.powerampache2.player.RepeatMode
import luci.sixsixsix.powerampache2.player.SimpleMediaServiceHandler
import luci.sixsixsix.powerampache2.player.SimpleMediaState
import luci.sixsixsix.powerampache2.presentation.models.PodcastEpisodeUI
import luci.sixsixsix.powerampache2.presentation.models.SongUI
import luci.sixsixsix.powerampache2.presentation.models.toSong
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** records every message instead of showing it: the view model only needs the interface */
class RecordingErrorHandler : ErrorHandler {
    val userMessages = mutableListOf<String?>()
    val errorLogMessages = mutableListOf<String?>()
    private val _logMessageUserReadableState = MutableStateFlow(LogMessageState())
    private val _errorLogMessageState = MutableStateFlow(ErrorLogMessageState())

    override val logMessageUserReadableState: StateFlow<LogMessageState> = _logMessageUserReadableState
    override var notificationsListStateFlow = MutableStateFlow(listOf<LogMessageState>())
    override val errorLogMessageState: StateFlow<ErrorLogMessageState> = _errorLogMessageState
    override var serverInfo = ServerInfo()

    override fun updateUserMessage(logMessage: String?) { userMessages += logMessage }
    override fun updateErrorLogMessage(logMessage: String?) { errorLogMessages += logMessage }

    override suspend fun <T> invoke(
        label: String,
        e: Throwable,
        fc: FlowCollector<Resource<T>>?,
        onError: (message: String, e: Throwable) -> Unit
    ) { /* not exercised by these tests */ }

    override suspend fun logError(e: Throwable, message: String) = Unit
    override suspend fun logError(message: String) = Unit
    override fun resetMessages() = Unit
}

/** podcast repository that records the actions and can fail them on demand */
class FakePodcastRepository : PodcastRepository {
    val downloadedEpisodes = mutableListOf<PodcastEpisode>()
    val deletedEpisodes = mutableListOf<PodcastEpisode>()
    var downloadError: Exception? = null
    var deleteError: Exception? = null
    val positions = mutableMapOf<String, EpisodePosition>()

    override val downloadedEpisodesFlow: Flow<List<PodcastEpisode>> = MutableStateFlow(listOf())
    override val episodePositionsFlow: Flow<Map<String, EpisodePosition>> = MutableStateFlow(mapOf())
    override suspend fun getPodcasts(fetchRemote: Boolean): Flow<Resource<List<Podcast>>> = flowOf()
    override suspend fun getPodcast(podcastId: String): Podcast? = null
    override suspend fun getPodcastEpisodes(podcastId: String, offset: Int, fetchRemote: Boolean): Flow<Resource<List<PodcastEpisode>>> = flowOf()
    override suspend fun getEpisodeUri(episode: PodcastEpisode): String = "episode://$episode.id"
    override suspend fun isEpisodeDownloaded(episodeId: String): Boolean = false
    override suspend fun downloadEpisode(episode: PodcastEpisode) {
        downloadError?.let { throw it }
        downloadedEpisodes += episode
    }
    override suspend fun downloadEpisodeAndAddToDb(episodeId: String, multiUserId: String?, podcastId: String?, podcastName: String?): PodcastEpisode? = null
    override suspend fun deleteDownloadedEpisode(episode: PodcastEpisode) {
        deleteError?.let { throw it }
        deletedEpisodes += episode
    }
    override suspend fun getEpisodePosition(episodeId: String) = positions[episodeId]
    override suspend fun saveEpisodePosition(position: EpisodePosition) { positions[position.episodeId] = position }
    override suspend fun clearEpisodePosition(episodeId: String) { positions.remove(episodeId) }
}

/**
 * Every [MainEvent] branch of [MainViewModel.handleEvent], on the real view model built from
 * real collaborators wherever they are pure Kotlin (queue manager, uri resolver, resume tracker,
 * use cases over fake repositories) and mocks for the Android-bound ones (service handler,
 * music controller, application, work manager).
 */
class MainEventHandlerExtTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val trackerScope = CoroutineScope(testDispatcher + SupervisorJob())

    private val errorHandler = RecordingErrorHandler()
    private val podcastRepository = FakePodcastRepository()
    private val playlistManager = MusicPlaylistManager()
    private val songsRepository = mockk<SongsRepository>(relaxed = true)
    private val musicRepository = mockk<MusicRepository>(relaxed = true)
    private val settingsRepository = mockk<SettingsRepository>(relaxed = true)
    private val pluginRepository = mockk<PluginRepository>(relaxed = true)
    private val shareManager = mockk<ShareManager>(relaxed = true)
    private val mediaServiceHandler = mockk<SimpleMediaServiceHandler>(relaxed = true)
    private val musicController = mockk<MusicController>(relaxed = true)
    private val application = mockk<Application>(relaxed = true)
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val episodeResumeTracker = EpisodeResumeTracker(podcastRepository, trackerScope)

    private lateinit var viewModel: MainViewModel

    @Before
    @Suppress("DEPRECATION") // the app still sets Constants.config this way
    fun setUp() {
        Constants.config = Pa2Config(
            queueResetOnNewSession = false, dogmazicDemoUser = "", forceLoginDialogsOnAllVersions = false,
            enableTokenLogin = false, dogmazicDemoToken = "", dogmazicDemoUrl = "",
            playlistsUserFetch = false, smartlistsUserFetch = false, playlistsAdminFetch = false,
            smartlistsAdminFetch = false, playlistsServerAllFetch = false, useIncrementalLimitForAlbums = false
        )
        Dispatchers.setMain(testDispatcher)
        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns workManager
        every { mediaServiceHandler.isPlaying() } returns false
        every { mediaServiceHandler.simpleMediaState } returns MutableStateFlow<SimpleMediaState>(SimpleMediaState.Initial)
        every { musicRepository.sessionFlow } returns MutableStateFlow(null)
        // the message the user sees when an action fails; tests can override it
        every { application.getString(any<Int>(), any<Any>()) } answers {
            "ERROR episode action: " + secondArg<Array<out Any?>>().joinToString { it.toString() }
        }

        viewModel = MainViewModel(
            application = application,
            weakContext = WeakContext(application),
            playlistManager = playlistManager,
            downloadSongUseCase = DownloadSongUseCase(songsRepository),
            localSettingsUseCase = GetLocalSettingsUseCase(settingsRepository, musicRepository),
            isOfflineModeEnabledUseCase = IsOfflineModeEnabledUseCase(settingsRepository),
            toggleOfflineMode = ToggleOfflineModeUseCase(settingsRepository),
            offlineModeFlowUseCase = OfflineModeFlowUseCase(settingsRepository),
            sessionFlowUseCase = SessionFlowUseCase(musicRepository),
            isSongAvailableOfflineUseCase = IsSongAvailableOfflineUseCase(songsRepository),
            isChromecastPluginInstalled = IsChromecastPluginInstalled(pluginRepository),
            sendQueueToChromecastUseCase = SendQueueToChromecastUseCase(pluginRepository),
            musicRepository = musicRepository,
            songsRepository = songsRepository,
            podcastRepository = podcastRepository,
            playableUriResolver = PlayableUriResolver(songsRepository, podcastRepository),
            episodeResumeTracker = episodeResumeTracker,
            simpleMediaServiceHandler = mediaServiceHandler,
            shareManager = shareManager,
            errorHandler = errorHandler,
            musicController = musicController,
            savedStateHandle = SavedStateHandle(),
        )
    }

    @After
    fun tearDown() {
        // cancel the view model's scope BEFORE resetting Main: a pending
        // search/delay job would otherwise resume after resetMain and crash
        // the NEXT test with "uncaught exceptions before test started"
        if (::viewModel.isInitialized) {
            viewModel.viewModelScope.cancel()
        }
        testDispatcher.scheduler.advanceUntilIdle()
        trackerScope.cancel()
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun handleEvent(event: MainEvent) = viewModel.handleEvent(event, application)

    private fun song(id: String) = SongUI.mockSongUI.copy(mediaId = id, title = "Song $id")
    private fun episode(id: String) = PodcastEpisodeUI(
        PodcastEpisode(id = id, title = "Episode $id", podcast = MusicAttribute("42", "Podcast"))
    )
    private fun queueKeys() = playlistManager.currentQueueState.value.map { it.key }

    // ------------------------------------------------------------------ search

    @Test
    fun searchQueryChangeUpdatesTheStateAndSearchesAfterTheTimeout() = runTest(testDispatcher.scheduler) {
        handleEvent(MainEvent.OnSearchQueryChange("nep"))

        assertEquals("nep", viewModel.state.searchQuery)
        assertEquals("", playlistManager.currentSearchQuery.value)

        testDispatcher.scheduler.advanceTimeBy(SEARCH_TIMEOUT + 1)
        testDispatcher.scheduler.runCurrent()

        assertEquals("nep", playlistManager.currentSearchQuery.value)
    }

    @Test
    fun aNewSearchQueryCancelsThePreviousSearch() = runTest(testDispatcher.scheduler) {
        handleEvent(MainEvent.OnSearchQueryChange("nep"))
        handleEvent(MainEvent.OnSearchQueryChange("obituary"))
        testDispatcher.scheduler.advanceTimeBy(SEARCH_TIMEOUT + 1)
        testDispatcher.scheduler.runCurrent()

        assertEquals("obituary", playlistManager.currentSearchQuery.value)
    }

    // ------------------------------------------------------------------ play

    @Test
    fun playPauseCurrentPlaysDirectlyWhenNoJobIsLoading() {
        playlistManager.updateCurrentSong(song("1"))
        handleEvent(MainEvent.PlayPauseCurrent)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.PlayPause) }
    }

    @Test
    fun playPauseCurrentWaitsForTheActiveJobThenPlays() = runTest(testDispatcher.scheduler) {
        playlistManager.updateCurrentSong(song("1"))
        viewModel.loadSongDataJob = launch(testDispatcher) { delay(5) }
        handleEvent(MainEvent.PlayPauseCurrent)
        verify(exactly = 0) { mediaServiceHandler.onPlayerEvent(PlayerEvent.PlayPause) }

        testDispatcher.scheduler.advanceUntilIdle()

        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.PlayPause) }
    }

    @Test
    fun addSongsToQueueAndPlayStartsTheQueue() {
        handleEvent(MainEvent.AddSongsToQueueAndPlay(song("9"), listOf(song("1"), song("2"))))
        // the current song plays without being part of the queue, the queue gets the list
        assertEquals(listOf(song("1").key, song("2").key), queueKeys())
        assertEquals(song("9").key, playlistManager.currentItemState.value?.key)
        verify { mediaServiceHandler.onPlayerEvent(match { it is PlayerEvent.ForcePlay }) }
    }

    @Test
    fun playSongReplacePlaylistReplacesTheQueue() {
        playlistManager.addToCurrentQueue(listOf(song("1"), song("2")))
        handleEvent(MainEvent.PlaySongReplacePlaylist(song("9"), listOf(song("3"), song("4"))))
        assertEquals(listOf(song("3").key, song("4").key), queueKeys())
        assertEquals(song("9").key, playlistManager.currentItemState.value?.key)
        verify { mediaServiceHandler.onPlayerEvent(match { it is PlayerEvent.ForcePlay }) }
    }

    @Test
    fun playSongAddToQueueTopKeepsTheQueueAndPlaysTheSong() {
        playlistManager.addToCurrentQueue(listOf(song("1"), song("2")))
        handleEvent(MainEvent.PlaySongAddToQueueTop(song("9"), listOf()))
        assertEquals(listOf(song("1").key, song("9").key, song("2").key), queueKeys())
        assertEquals(song("9").key, playlistManager.currentItemState.value?.key)
        verify { mediaServiceHandler.onPlayerEvent(match { it is PlayerEvent.ForcePlay }) }
    }

    @Test
    fun playSongSelectsTheSong() {
        playlistManager.addToCurrentQueue(listOf(song("1"), song("2")))
        handleEvent(MainEvent.PlaySong(song("2")))
        assertEquals(song("2").key, playlistManager.currentItemState.value?.key)
        verify { mediaServiceHandler.onPlayerEvent(match { it is PlayerEvent.ForcePlay }) }
    }

    @Test
    fun addSongsToQueueAndPlayShuffledKeepsEveryItemOnce() {
        handleEvent(MainEvent.AddSongsToQueueAndPlayShuffled(listOf(song("1"), song("2"), song("3"))))
        assertEquals(setOf(song("1").key, song("2").key, song("3").key), queueKeys().toSet())
        assertEquals(3, queueKeys().size)
        // not playing: the current item starts playing
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.PlayPause) }
    }

    @Test
    fun playEpisodeStartsFromTheSavedPosition() {
        podcastRepository.positions["1"] = EpisodePosition("1", 600_000L, 3_600_000L)
        handleEvent(MainEvent.PlaySong(episode("1")))
        verify {
            mediaServiceHandler.onPlayerEvent(match {
                it is PlayerEvent.ForcePlay && it.startPositionMs == 600_000L
            })
        }
    }

    // ------------------------------------------------------------------ misc actions

    @Test
    fun onDismissUserMessageClearsTheMessage() {
        handleEvent(MainEvent.OnDismissUserMessage)
        assertEquals(listOf(""), errorHandler.userMessages)
    }

    @Test
    fun onLogoutInOfflineModeOnlyWarns() {
        coEvery { settingsRepository.isOfflineModeEnabled() } returns true
        playlistManager.addToCurrentQueue(listOf(song("1")))
        handleEvent(MainEvent.OnLogout)
        assertEquals(1, errorHandler.userMessages.size)
        assertEquals(listOf(song("1").key), queueKeys())
        verify(exactly = 0) { mediaServiceHandler.onPlayerEvent(PlayerEvent.Stop) }
    }

    @Test
    fun onLogoutResetsQueueAndStopsTheService() {
        coEvery { settingsRepository.isOfflineModeEnabled() } returns false
        coEvery { musicRepository.logout() } returns flowOf(Resource.Success(true))
        playlistManager.addToCurrentQueue(listOf(song("1")))
        handleEvent(MainEvent.OnLogout)
        assertTrue(queueKeys().isEmpty())
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.Stop) }
        verify { musicController.stopMusicService(any()) }
        coVerify { musicRepository.logout() }
    }

    @Test
    fun onAddSongToQueueNextInsertsAfterTheCurrentSong() {
        playlistManager.addToCurrentQueue(listOf(song("1"), song("2")))
        handleEvent(MainEvent.OnAddSongToQueueNext(song("9")))
        assertEquals(listOf(song("1").key, song("9").key, song("2").key), queueKeys())
    }

    @Test
    fun onAddSongToQueueAppendsAndDeduplicates() {
        playlistManager.addToCurrentQueue(listOf(song("1")))
        handleEvent(MainEvent.OnAddSongToQueue(song("2")))
        handleEvent(MainEvent.OnAddSongToQueue(song("1")))
        assertEquals(listOf(song("1").key, song("2").key), queueKeys())
    }

    @Test
    fun onAddSongToPlaylistDoesNothing() {
        val before = queueKeys()
        handleEvent(MainEvent.OnAddSongToPlaylist(song("1")))
        assertEquals(before, queueKeys())
        assertTrue(errorHandler.userMessages.isEmpty())
    }

    @Test
    fun onDownloadSongMirrorsTheRepositoryLoadingState() {
        coEvery { songsRepository.downloadSong(any()) } returns flowOf(Resource.Loading(true))
        handleEvent(MainEvent.OnDownloadSong(song("1")))
        assertTrue(viewModel.state.isDownloading)
    }

    // ------------------------------------------------------------------ episode download/delete (issue 2.5)

    @Test
    fun onDownloadEpisodeStartsTheRepositoryDownloadSilently() {
        val ep = episode("1")
        handleEvent(MainEvent.OnDownloadEpisode(ep))
        assertEquals(listOf(ep.episode), podcastRepository.downloadedEpisodes)
        assertTrue("a successful download must not show an error", errorHandler.userMessages.isEmpty())
    }

    @Test
    fun onDownloadEpisodeFailureReachesTheUserInsteadOfCrashing() {
        val ep = episode("1")
        podcastRepository.downloadError = IllegalStateException("WorkManager is not initialized")
        handleEvent(MainEvent.OnDownloadEpisode(ep))
        assertEquals(0, podcastRepository.downloadedEpisodes.size)
        assertEquals(listOf("ERROR episode action: Episode 1"), errorHandler.userMessages)
        assertTrue(
            "the stack trace belongs in the error log",
            errorHandler.errorLogMessages.last()!!.contains("IllegalStateException")
        )
    }

    @Test
    fun onDownloadEpisodeCancellationIsNotReportedAsAnError() {
        podcastRepository.downloadError = CancellationException("scope cancelled")
        handleEvent(MainEvent.OnDownloadEpisode(episode("1")))
        assertTrue(errorHandler.userMessages.isEmpty())
    }

    @Test
    fun onDeleteDownloadedEpisodeDeletesFromTheRepositorySilently() {
        val ep = episode("1")
        handleEvent(MainEvent.OnDeleteDownloadedEpisode(ep))
        assertEquals(listOf(ep.episode), podcastRepository.deletedEpisodes)
        assertTrue("a successful delete must not show an error", errorHandler.userMessages.isEmpty())
    }

    @Test
    fun onDeleteDownloadedEpisodeFailureReachesTheUserInsteadOfCrashing() {
        podcastRepository.deleteError = RuntimeException("database is closed")
        handleEvent(MainEvent.OnDeleteDownloadedEpisode(episode("1")))
        assertEquals(0, podcastRepository.deletedEpisodes.size)
        assertEquals(listOf("ERROR episode action: Episode 1"), errorHandler.userMessages)
        assertTrue(errorHandler.errorLogMessages.last()!!.contains("RuntimeException"))
    }

    // ------------------------------------------------------------------ share, transport

    @Test
    fun onShareSongDelegatesToTheShareManager() {
        val s = song("1")
        handleEvent(MainEvent.OnShareSong(s))
        coVerify { shareManager.shareSongDeepLink(application, s.toSong()) }
    }

    @Test
    fun onShareSongWebUrlDelegatesToTheShareManager() {
        val s = song("1")
        handleEvent(MainEvent.OnShareSongWebUrl(s))
        coVerify { shareManager.shareSongWeb(application, s.toSong()) }
    }

    @Test
    fun repeatCyclesOffOneAll() {
        handleEvent(MainEvent.Repeat)
        assertEquals(RepeatMode.ONE, viewModel.repeatMode)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.RepeatToggle(RepeatMode.ONE)) }
        handleEvent(MainEvent.Repeat)
        assertEquals(RepeatMode.ALL, viewModel.repeatMode)
        handleEvent(MainEvent.Repeat)
        assertEquals(RepeatMode.OFF, viewModel.repeatMode)
    }

    @Test
    fun shuffleTogglesTheStateAndForwardsToTheHandler() {
        handleEvent(MainEvent.Shuffle(true))
        assertTrue(viewModel.shuffleOn)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.ShuffleToggle(true)) }
    }

    @Test
    fun transportEventsForwardToTheHandler() {
        handleEvent(MainEvent.SkipNext)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.SkipForward) }
        handleEvent(MainEvent.SkipPrevious)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.SkipBack) }
        handleEvent(MainEvent.Forward)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.Forward) }
        handleEvent(MainEvent.Backwards)
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.Backward) }
        handleEvent(MainEvent.UpdateProgress(0.5f))
        verify { mediaServiceHandler.onPlayerEvent(PlayerEvent.Progress(0.5f)) }
        assertEquals(0.5f, viewModel.progress)
    }

    // ------------------------------------------------------------------ songs: like, rate, deletes

    @Test
    fun favouriteSongRefreshesTheCurrentSong() {
        val s = song("1")
        playlistManager.updateCurrentSong(s)
        coEvery { songsRepository.likeSong(any(), any()) } returns flowOf(Resource.Success(Any()))
        handleEvent(MainEvent.FavouriteSong)
        val current = playlistManager.currentItemState.value as SongUI
        assertEquals(1, current.flag)
    }

    @Test
    fun onRateSongRefreshesTheCurrentSongRating() {
        playlistManager.updateCurrentSong(song("1"))
        coEvery { songsRepository.rateSong(any(), any()) } returns flowOf(Resource.Success(Any()))
        handleEvent(MainEvent.OnRateSong(song("1"), 5))
        val current = playlistManager.currentItemState.value as SongUI
        assertEquals(5f, current.rating)
    }

    @Test
    fun onDownloadedSongDeleteShowsTheDeletionMessage() {
        every { application.getString(any<Int>(), any<Any>()) } returns "deleted"
        coEvery { songsRepository.deleteDownloadedSong(any()) } returns flowOf(Resource.Success(Any()))
        handleEvent(MainEvent.OnDownloadedSongDelete(song("1")))
        assertEquals(listOf("deleted"), errorHandler.userMessages)
    }

    @Test
    fun onDownloadedSongDeleteShowsTheErrorOnFailure() {
        every { application.getString(any<Int>(), any<Any>()) } returns "delete error"
        coEvery { songsRepository.deleteDownloadedSong(any()) } returns flowOf(
            Resource.Error(exception = RuntimeException("no file"))
        )
        handleEvent(MainEvent.OnDownloadedSongDelete(song("1")))
        assertEquals(listOf("delete error"), errorHandler.userMessages)
    }

    @Test
    fun onDownloadedSongListDeleteReportsTheCountOnce() {
        every { application.getString(any<Int>(), any<Any>()) } returns "deleted count"
        coEvery { songsRepository.deleteDownloadedSong(any()) } returns flowOf(Resource.Success(Any()))
        handleEvent(MainEvent.OnDownloadedSongListDelete(listOf(song("1"), song("2"))))
        assertEquals(listOf("deleted count"), errorHandler.userMessages)
    }

    @Test
    fun onDownloadSongsForwardsTheListToTheRepository() {
        handleEvent(MainEvent.OnDownloadSongs(listOf(song("1"), song("2"))))
        coVerify { songsRepository.downloadSongs(any()) }
    }

    @Test
    fun onStopDownloadSongsCancelsTheDownloadQueue() {
        handleEvent(MainEvent.OnStopDownloadSongs)
        verify { workManager.cancelUniqueWork(any()) }
        assertFalse(viewModel.state.isDownloading)
    }

    // ------------------------------------------------------------------ quick play, reset, export, offline, cast

    @Test
    fun onFabPressPlaysASongFromQuickPlay() {
        coEvery { songsRepository.getSongsForQuickPlay() } returns flowOf(
            Resource.Success(listOf(song("1").toSong()))
        )
        handleEvent(MainEvent.OnFabPress)
        assertEquals(listOf(song("1").key), queueKeys())
        verify { mediaServiceHandler.onPlayerEvent(match { it is PlayerEvent.ForcePlay }) }
    }

    @Test
    fun resetStopsTheMusic() {
        handleEvent(MainEvent.Reset)
        verify { musicController.resetStopMusic() }
    }

    @Test
    fun onExportDownloadedSongFailureIsLoggedNotCrashed() {
        coEvery { songsRepository.getSongUri(any()) } throws RuntimeException("storage failure")
        handleEvent(MainEvent.OnExportDownloadedSong(song("1")))
        assertTrue(errorHandler.errorLogMessages.any { it!!.contains("storage failure") })
    }

    @Test
    fun onEnableOfflineModeTogglesTheSetting() {
        handleEvent(MainEvent.OnEnableOfflineMode)
        coVerify { settingsRepository.toggleOfflineMode() }
    }

    /**
     * The JVM harness declares its own inert android.widget.Toast stub, and Kotlin companion
     * statics need mockkObject there, while the real android.jar Toast needs mockkStatic.
     * Skip the static mock under the harness; the stub already swallows the call.
     */
    private val isHarness = System.getProperty("pa2.harness") != null

    @Test
    fun onCastPressWithAnEmptyQueueOnlyWarns() {
        if (!isHarness) {
            mockkStatic(Toast::class)
            every { Toast.makeText(any(), any<CharSequence>(), any()) } returns mockk(relaxed = true)
        }
        handleEvent(MainEvent.OnCastPress)
        if (!isHarness) {
            verify { Toast.makeText(any(), any<CharSequence>(), any()) }
        }
        coVerify(exactly = 0) { pluginRepository.sendQueueToChromecast(any()) }
    }

    @Test
    fun onCastPressWithSongsSendsTheQueueToThePlugin() {
        every { pluginRepository.isChromecastPluginInstalled() } returns true
        // the plugin activity start is an Android Intent hop, not part of this test
        mockkStatic(Class.forName("luci.sixsixsix.powerampache2.common.ExtensionsKt").kotlin)
        every { any<Context>().startCastPluginActivity() } returns Unit
        playlistManager.updateTopSong(song("1"))
        handleEvent(MainEvent.OnCastPress)
        coVerify { pluginRepository.sendQueueToChromecast(any()) }
    }

    // ------------------------------------------------------------------ view model methods

    @Test
    fun loadSongDataSendsTheQueueToThePlayer() = runTest(testDispatcher.scheduler) {
        playlistManager.replaceQueuePlaySong(listOf(song("1"), song("2")), song("1"))
        viewModel.loadSongData()
        testDispatcher.scheduler.advanceUntilIdle()
        verify { mediaServiceHandler.addMediaItemList(any()) }
        assertFalse(viewModel.state.isFabLoading)
    }

    @Test
    fun onClearedCancelsTheJobsAndClearsTheLoadingState() {
        // onCleared is protected: reach it the way the ViewModelStore does
        val onCleared = MainViewModel::class.java.getDeclaredMethod("onCleared")
        onCleared.isAccessible = true
        onCleared.invoke(viewModel)
        assertFalse(viewModel.state.isPlayLoading)
        assertFalse(viewModel.state.isFabLoading)
        assertFalse(viewModel.state.isDownloading)
        assertFalse(viewModel.state.isLikeLoading)
    }
}
