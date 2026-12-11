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

class AddSongToPlaylistUseCaseTest {

    @Test
    fun invokeDelegatesTheSongToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        coEvery { repository.addSongToPlaylist("p1", "s9") } returns flowOf(Resource.Success(Any()))
        val useCase = AddSongToPlaylistUseCase(repository)

        val results = useCase("p1", "s9").toList()

        coVerify(exactly = 1) { repository.addSongToPlaylist("p1", "s9") }
        assertEquals(1, results.size)
    }
}
