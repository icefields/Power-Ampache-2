package luci.sixsixsix.powerampache2.domain.usecase.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class DeletePlaylistUseCaseTest {

    private val repository = mockk<PlaylistsRepository>()
    private val useCase = DeletePlaylistUseCase(repository)

    @Test
    fun `delegates the deletion to the repository`() = runTest {
        val expected = flowOf(Resource.Success(data = Any()))
        coEvery { repository.deletePlaylist("p1") } returns expected

        val result = useCase("p1")

        assertEquals(expected, result)
        coVerify(exactly = 1) { repository.deletePlaylist("p1") }
    }
}
