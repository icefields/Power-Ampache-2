package luci.sixsixsix.powerampache2.domain.usecase.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistEditUseCaseTest {

    @Test
    fun invokeMapsThePlaylistToTheRepositoryEditCall() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val playlist = Playlist(id = "p1", name = "Roadburn setlist", owner = "admin", type = PlaylistType.public)
        val songs = listOf(mockk<Song>(), mockk<Song>())
        coEvery {
            repository.editPlaylist(
                playlistId = "p1",
                playlistName = "Roadburn setlist",
                items = songs,
                owner = "admin",
                playlistType = PlaylistType.public
            )
        } returns flowOf(Resource.Success(Any()))
        val useCase = PlaylistEditUseCase(repository)

        val results = useCase(playlist, songs).toList()

        coVerify(exactly = 1) {
            repository.editPlaylist(
                playlistId = "p1",
                playlistName = "Roadburn setlist",
                items = songs,
                owner = "admin",
                playlistType = PlaylistType.public
            )
        }
        assertEquals(1, results.size)
    }

    @Test
    fun aPlaylistWithoutTypeFallsBackToPrivate() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val playlist = Playlist(id = "p1", name = "Local mixtape", owner = "admin", type = null)
        coEvery {
            repository.editPlaylist(
                playlistId = "p1",
                playlistName = "Local mixtape",
                items = emptyList(),
                owner = "admin",
                playlistType = PlaylistType.private
            )
        } returns flowOf(Resource.Success(Any()))
        val useCase = PlaylistEditUseCase(repository)

        useCase(playlist, emptyList()).toList()

        coVerify(exactly = 1) {
            repository.editPlaylist(
                playlistId = "p1",
                playlistName = "Local mixtape",
                items = emptyList(),
                owner = "admin",
                playlistType = PlaylistType.private
            )
        }
    }
}
