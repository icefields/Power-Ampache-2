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
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class AddSongsToPlaylistUseCaseTest {

    @Test
    fun invokeDelegatesTheSongsToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val playlist = mockk<Playlist>(relaxed = true)
        val songs = listOf(mockk<Song>(), mockk<Song>())
        coEvery { repository.addSongsToPlaylist(playlist, songs) } returns flowOf(Resource.Success(playlist))
        val useCase = AddSongsToPlaylistUseCase(repository)

        val results = useCase(playlist, songs).toList()

        coVerify(exactly = 1) { repository.addSongsToPlaylist(playlist, songs) }
        assertEquals(1, results.size)
    }
}
