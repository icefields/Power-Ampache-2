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

class CreateNewPlaylistAddSongsUseCaseTest {

    @Test
    fun invokeDelegatesTheCreationAndSongsToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val songs = listOf(mockk<Song>(), mockk<Song>())
        val playlist = mockk<Playlist>(relaxed = true)
        coEvery {
            repository.createNewPlaylistAddSongs("Mixtape", PlaylistType.private, songs)
        } returns flowOf(Resource.Success(playlist))
        val useCase = CreateNewPlaylistAddSongsUseCase(repository)

        val results = useCase("Mixtape", PlaylistType.private, songs).toList()

        coVerify(exactly = 1) { repository.createNewPlaylistAddSongs("Mixtape", PlaylistType.private, songs) }
        assertEquals(1, results.size)
    }
}
