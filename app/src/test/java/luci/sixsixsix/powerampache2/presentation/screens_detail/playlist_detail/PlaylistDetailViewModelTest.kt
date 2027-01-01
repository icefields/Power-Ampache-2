package luci.sixsixsix.powerampache2.presentation.screens_detail.playlist_detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.Runs
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.shareLink
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.FlaggedPlaylist
import luci.sixsixsix.powerampache2.domain.models.FrequentPlaylist
import luci.sixsixsix.powerampache2.domain.models.HighestPlaylist
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.RecentPlaylist
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.LocalSettingsFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.ToggleGlobalShuffleUseCase
import luci.sixsixsix.powerampache2.domain.usecase.songs.IsSongAvailableOfflineUseCase
import luci.sixsixsix.powerampache2.domain.usecase.songs.OfflineSongsFlow
import kotlinx.coroutines.launch
import luci.sixsixsix.powerampache2.domain.usecase.playlists.FlaggedSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.FrequentSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.HighestSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistEditUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistFlow
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistGetShareLinkUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistLikeUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistRateUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistRemoveSongUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.RecentSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.SongsFromPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.ChangeSortModeUseCase
import luci.sixsixsix.powerampache2.presentation.models.SongUI
import luci.sixsixsix.powerampache2.presentation.models.toSongUI
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pins the repositories-out-of-presentation migration: every playlist and
 * smart-playlist action of [PlaylistDetailViewModel] goes through its use
 * case, with the arguments derived from the playlist state. The use cases
 * are the only doubles here, so a verification passing means the ViewModel
 * no longer touches any repository for these actions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistDetailViewModelTest {

    private val testPlaylist = Playlist(id = "p1", name = "Roadburn setlist")

    private lateinit var vm: PlaylistDetailViewModel

    private val application = mockk<Context>(relaxed = true)
    private val toggleGlobalShuffle = mockk<ToggleGlobalShuffleUseCase>(relaxed = true)
    private val isSongAvailableOffline = mockk<IsSongAvailableOfflineUseCase>(relaxed = true)
    private val playlistFlow = mockk<PlaylistFlow>()
    private val localSettingsFlowUseCase = mockk<LocalSettingsFlowUseCase>()
    private val offlineSongsFlow = mockk<OfflineSongsFlow>()
    private val userFlowUseCase = mockk<UserFlowUseCase>()
    private val songsFromPlaylistUseCase = mockk<SongsFromPlaylistUseCase>()
    private val changeSortModeUseCase = mockk<ChangeSortModeUseCase>(relaxed = true)
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val playlistGetShareLinkUseCase = mockk<PlaylistGetShareLinkUseCase>()
    private val playlistEditUseCase = mockk<PlaylistEditUseCase>()
    private val playlistRemoveSongUseCase = mockk<PlaylistRemoveSongUseCase>()
    private val playlistRateUseCase = mockk<PlaylistRateUseCase>()
    private val playlistLikeUseCase = mockk<PlaylistLikeUseCase>()
    private val recentSongsUseCase = mockk<RecentSongsUseCase>()
    private val flaggedSongsUseCase = mockk<FlaggedSongsUseCase>()
    private val frequentSongsUseCase = mockk<FrequentSongsUseCase>()
    private val highestSongsUseCase = mockk<HighestSongsUseCase>()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * Builds the view model and activates playlistStateFlow, so that
     * playlistStateFlow.value is the test playlist: the like, share, edit and
     * remove paths read the playlist from the state flow.
     */
    private fun TestScope.makeViewModelWithPlaylist() {
        every { localSettingsFlowUseCase() } returns emptyFlow()
        every { offlineSongsFlow() } returns MutableStateFlow(emptyList<Song>())
        every { userFlowUseCase() } returns flowOf(mockk<User>(relaxed = true))
        every { playlistFlow(any()) } returns flowOf(testPlaylist)
        coEvery { songsFromPlaylistUseCase(any(), any()) } returns emptyFlow()

        vm = PlaylistDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(mapOf("playlist" to testPlaylist)),
            toggleGlobalShuffle = toggleGlobalShuffle,
            localSettingsFlowUseCase = localSettingsFlowUseCase,
            playlistFlow = playlistFlow,
            isSongAvailableOfflineUseCase = isSongAvailableOffline,
            playlistGetShareLinkUseCase = playlistGetShareLinkUseCase,
            playlistEditUseCase = playlistEditUseCase,
            playlistRemoveSongUseCase = playlistRemoveSongUseCase,
            playlistRateUseCase = playlistRateUseCase,
            playlistLikeUseCase = playlistLikeUseCase,
            recentSongsUseCase = recentSongsUseCase,
            flaggedSongsUseCase = flaggedSongsUseCase,
            frequentSongsUseCase = frequentSongsUseCase,
            highestSongsUseCase = highestSongsUseCase,
            songsFromPlaylistUseCase = songsFromPlaylistUseCase,
            changeSortModeUseCase = changeSortModeUseCase,
            errorHandler = errorHandler,
            offlineSongsFlow = offlineSongsFlow,
            userFlowUseCase = userFlowUseCase
        )

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.playlistStateFlow.collect { }
        }
        advanceUntilIdle()
        assertEquals("p1", vm.playlistStateFlow.value.id)
    }

    @Test
    fun fetchingARecentPlaylistGoesThroughTheRecentSongsUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { recentSongsUseCase() } returns flowOf(Resource.Success(emptyList()))

        vm.onEvent(PlaylistDetailEvent.Fetch(RecentPlaylist()))
        advanceUntilIdle()

        coVerify(exactly = 1) { recentSongsUseCase() }
        coVerify(exactly = 0) { flaggedSongsUseCase(); frequentSongsUseCase(); highestSongsUseCase() }
    }

    @Test
    fun fetchingAFlaggedPlaylistGoesThroughTheFlaggedSongsUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { flaggedSongsUseCase() } returns flowOf(Resource.Success(emptyList()))

        vm.onEvent(PlaylistDetailEvent.Fetch(FlaggedPlaylist()))
        advanceUntilIdle()

        coVerify(exactly = 1) { flaggedSongsUseCase() }
        coVerify(exactly = 0) { recentSongsUseCase(); frequentSongsUseCase(); highestSongsUseCase() }
    }

    /** a song as the repository gives them */
    private fun song(id: String) = Song(
        mediaId = id, title = "song $id", artist = MusicAttribute("9", "Artist"),
        album = MusicAttribute.emptyInstance(), albumArtist = MusicAttribute.emptyInstance(),
        genre = listOf(), songUrl = "", imageUrl = "", time = 125,
        averageRating = 0f, preciseRating = 0f, rating = 0f
    )

    @Test
    fun aFlaggedListAlreadySavedIsShownBeforeTheAnswerOfTheServer() = runTest {
        makeViewModelWithPlaylist()
        // the list already saved, then the answer of the server that never comes in this test
        coEvery { flaggedSongsUseCase() } returns flow {
            emit(Resource.Loading(true))
            emit(Resource.Success(data = listOf(song("a"))))
        }

        vm.onEvent(PlaylistDetailEvent.Fetch(FlaggedPlaylist()))
        advanceUntilIdle()

        assertEquals(1, vm.state.songs.size)
        // the spinner does not wait for the server: there is already something to show
        assertFalse(vm.state.isLoading)
    }

    @Test
    fun anEmptySavedFlaggedListKeepsTheSpinnerUntilTheServerAnswers() = runTest {
        makeViewModelWithPlaylist()
        coEvery { flaggedSongsUseCase() } returns flow {
            emit(Resource.Loading(true))
            emit(Resource.Success(data = emptyList()))
        }

        vm.onEvent(PlaylistDetailEvent.Fetch(FlaggedPlaylist()))
        advanceUntilIdle()

        assertTrue(vm.state.songs.isEmpty())
        // nothing to show yet: the spinner stays until the answer of the server
        assertTrue(vm.state.isLoading)
    }

    @Test
    fun fetchingAFrequentPlaylistGoesThroughTheFrequentSongsUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { frequentSongsUseCase() } returns flowOf(Resource.Success(emptyList()))

        vm.onEvent(PlaylistDetailEvent.Fetch(FrequentPlaylist()))
        advanceUntilIdle()

        coVerify(exactly = 1) { frequentSongsUseCase() }
        coVerify(exactly = 0) { recentSongsUseCase(); flaggedSongsUseCase(); highestSongsUseCase() }
    }

    @Test
    fun fetchingAHighestPlaylistGoesThroughTheHighestSongsUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { highestSongsUseCase() } returns flowOf(Resource.Success(emptyList()))

        vm.onEvent(PlaylistDetailEvent.Fetch(HighestPlaylist()))
        advanceUntilIdle()

        coVerify(exactly = 1) { highestSongsUseCase() }
        coVerify(exactly = 0) { recentSongsUseCase(); flaggedSongsUseCase(); frequentSongsUseCase() }
    }

    @Test
    fun ratingAPlaylistDelegatesToTheRateUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { playlistRateUseCase(any(), any()) } returns flowOf(Resource.Success(Any()))

        vm.onEvent(PlaylistDetailEvent.OnRatePlaylist(testPlaylist, 5))
        advanceUntilIdle()

        coVerify(exactly = 1) { playlistRateUseCase("p1", 5) }
    }

    @Test
    fun likingAPlaylistDelegatesToTheLikeUseCaseWithTheInvertedFlag() = runTest {
        makeViewModelWithPlaylist()
        coEvery { playlistLikeUseCase(any(), any()) } returns flowOf(Resource.Success(Any()))

        vm.onEvent(PlaylistDetailEvent.OnLikePlaylist)
        advanceUntilIdle()

        // the playlist is not flagged (flag == 0), so the like is "true"
        coVerify(exactly = 1) { playlistLikeUseCase("p1", true) }
    }

    @Test
    fun sharingAPlaylistDelegatesToTheShareLinkUseCase() = runTest {
        makeViewModelWithPlaylist()
        coEvery { playlistGetShareLinkUseCase(any()) } returns flowOf(Resource.Success("https://ampache.example.com/share/abc123"))
        // Context.shareLink builds real android Intents, which are null stubs on
        // the JVM: mock the static extension instead of executing framework code
        mockkStatic("luci.sixsixsix.powerampache2.common.ExtensionsKt")
        every { application.shareLink(any()) } just Runs

        try {
            vm.onEvent(PlaylistDetailEvent.OnSharePlaylist)
            advanceUntilIdle()

            coVerify(exactly = 1) { playlistGetShareLinkUseCase("p1") }
            verify(exactly = 1) { application.shareLink("https://ampache.example.com/share/abc123") }
        } finally {
            unmockkStatic("luci.sixsixsix.powerampache2.common.ExtensionsKt")
        }
    }

    /** a real SongUI (final data class property stubbing is unreliable here) */
    private suspend fun songUI(id: String) = listOf(
        Song(mediaId = id, title = id, averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f)
    ).toSongUI { false }.first()

    @Test
    fun removingASongDelegatesToTheRemoveSongUseCase() = runTest {
        makeViewModelWithPlaylist()
        val song = songUI("s42")
        coEvery { playlistRemoveSongUseCase(any(), any()) } returns flowOf(Resource.Success(Any()))

        vm.onEditEvent(PlaylistDetailsEditEvent.OnRemoveSong(song))
        advanceUntilIdle()

        coVerify(exactly = 1) { playlistRemoveSongUseCase("p1", "s42") }
    }

    @Test
    fun deletingSelectedSongsEditsThePlaylistWithoutTheSelection() = runTest {
        makeViewModelWithPlaylist()
        val song = songUI("s42")
        vm.state = vm.state.copy(songs = listOf(song))
        vm.editState = vm.editState.copy(selectedSongs = listOf(song))
        coEvery { playlistEditUseCase(any(), any()) } returns flowOf(Resource.Success(Any()))

        vm.onEditEvent(PlaylistDetailsEditEvent.OnDeleteSelectedSongs)
        advanceUntilIdle()

        coVerify(exactly = 1) { playlistEditUseCase(testPlaylist, emptyList()) }
    }
}
