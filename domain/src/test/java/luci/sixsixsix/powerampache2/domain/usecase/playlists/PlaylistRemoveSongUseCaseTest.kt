package luci.sixsixsix.powerampache2.domain.usecase.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistRemoveSongUseCaseTest {

    @Test
    fun invokeDelegatesTheRemovalToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        coEvery {
            repository.removeSongFromPlaylist(playlistId = "p1", songId = "s42")
        } returns flowOf(Resource.Success(Any()))
        val useCase = PlaylistRemoveSongUseCase(repository)

        val results = useCase(playlistId = "p1", songId = "s42").toList()

        coVerify(exactly = 1) { repository.removeSongFromPlaylist(playlistId = "p1", songId = "s42") }
        assertEquals(1, results.size)
    }
}
