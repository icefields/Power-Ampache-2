package luci.sixsixsix.powerampache2.presentation.dialogs

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.AddSongToPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.AddSongsToPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.CreateNewPlaylistAddSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.CreateNewPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsFlow
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsUseCase
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.presentation.models.SongUI
import luci.sixsixsix.powerampache2.presentation.models.toSongUI
import luci.sixsixsix.powerampache2.player.MusicPlaylistManager
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Pins the repositories-out-of-presentation migration of
 * [AddToPlaylistOrQueueDialogViewModel]: the dialog's playlist actions go
 * through their use cases, no repository involved.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddToPlaylistOrQueueDialogViewModelTest {

    private lateinit var vm: AddToPlaylistOrQueueDialogViewModel

    private val addSongToPlaylistUseCase = mockk<AddSongToPlaylistUseCase>()
    private val addSongsToPlaylistUseCase = mockk<AddSongsToPlaylistUseCase>()
    private val createNewPlaylistUseCase = mockk<CreateNewPlaylistUseCase>()
    private val createNewPlaylistAddSongsUseCase = mockk<CreateNewPlaylistAddSongsUseCase>()
    private val playlistsUseCase = mockk<PlaylistsUseCase>()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { playlistsUseCase(any(), any(), any()) } returns emptyFlow()
        vm = AddToPlaylistOrQueueDialogViewModel(
            createNewPlaylistUseCase = createNewPlaylistUseCase,
            createNewPlaylistAddSongsUseCase = createNewPlaylistAddSongsUseCase,
            addSongToPlaylistUseCase = addSongToPlaylistUseCase,
            addSongsToPlaylistUseCase = addSongsToPlaylistUseCase,
            userFlowUseCase = mockk<UserFlowUseCase>(relaxed = true),
            playlistsFlow = mockk<PlaylistsFlow>(relaxed = true),
            playlistsUseCase = playlistsUseCase,
            playlistManager = mockk<MusicPlaylistManager>(relaxed = true),
            errorHandler = mockk<ErrorHandler>(relaxed = true)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** a real SongUI (final data class property stubbing is unreliable here) */
    private suspend fun songUI(id: String) = listOf(
        Song(mediaId = id, title = id, averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f)
    ).toSongUI { false }.first()

    @Test
    fun addSongEventDelegatesToTheAddSongUseCase() = runTest {
        val song = songUI("s9")
        coEvery { addSongToPlaylistUseCase("p1", "s9") } returns flowOf(Resource.Success(Any()))

        vm.onEvent(AddToPlaylistOrQueueDialogEvent.AddSongToPlaylist(playlistId = "p1", song = song))
        advanceUntilIdle()

        coVerify(exactly = 1) { addSongToPlaylistUseCase("p1", "s9") }
    }

    @Test
    fun addSongsEventDelegatesToTheAddSongsUseCase() = runTest {
        val song = songUI("s9")
        val playlist = Playlist(id = "p1", name = "Mixtape")
        coEvery { addSongsToPlaylistUseCase(playlist, any()) } returns flowOf(Resource.Success(playlist))

        vm.onEvent(AddToPlaylistOrQueueDialogEvent.AddSongsToPlaylist(songs = listOf(song), playlist = playlist))
        advanceUntilIdle()

        coVerify(exactly = 1) { addSongsToPlaylistUseCase(playlist, any()) }
    }

    @Test
    fun createPlaylistAndAddSongEventCreatesThePlaylistThenAddsTheSong() = runTest {
        val song = songUI("s9")
        val created = Playlist(id = "np1", name = "Mixtape")
        coEvery { createNewPlaylistUseCase("Mixtape", luci.sixsixsix.powerampache2.domain.models.PlaylistType.private) } returns
            flowOf(Resource.Success(created))
        coEvery { addSongToPlaylistUseCase("np1", "s9") } returns flowOf(Resource.Success(Any()))

        vm.onEvent(
            AddToPlaylistOrQueueDialogEvent.CreatePlaylistAndAddSong(
                playlistName = "Mixtape",
                playlistType = luci.sixsixsix.powerampache2.domain.models.PlaylistType.private,
                song = song
            )
        )
        advanceUntilIdle()

        coVerify(exactly = 1) { createNewPlaylistUseCase("Mixtape", luci.sixsixsix.powerampache2.domain.models.PlaylistType.private) }
        // the created playlist's id feeds the add-song step
        coVerify(exactly = 1) { addSongToPlaylistUseCase("np1", "s9") }
    }

    @Test
    fun createPlaylistAndAddSongsEventDelegatesToTheCreateAndAddUseCase() = runTest {
        val song = songUI("s9")
        val created = Playlist(id = "np1", name = "Mixtape")
        coEvery {
            createNewPlaylistAddSongsUseCase("Mixtape", luci.sixsixsix.powerampache2.domain.models.PlaylistType.private, any())
        } returns flowOf(Resource.Success(created))

        vm.onEvent(
            AddToPlaylistOrQueueDialogEvent.CreatePlaylistAndAddSongs(
                playlistName = "Mixtape",
                playlistType = luci.sixsixsix.powerampache2.domain.models.PlaylistType.private,
                songs = listOf(song)
            )
        )
        advanceUntilIdle()

        coVerify(exactly = 1) {
            createNewPlaylistAddSongsUseCase("Mixtape", luci.sixsixsix.powerampache2.domain.models.PlaylistType.private, any())
        }
    }
}
