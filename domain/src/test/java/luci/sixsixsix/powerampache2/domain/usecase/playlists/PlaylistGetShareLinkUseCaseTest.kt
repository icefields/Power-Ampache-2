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

class PlaylistGetShareLinkUseCaseTest {

    @Test
    fun invokeDelegatesTheShareLinkRequestToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val link = "https://ampache.example.com/share/abc123"
        coEvery { repository.getPlaylistShareLink("p1") } returns flowOf(Resource.Success(link))
        val useCase = PlaylistGetShareLinkUseCase(repository)

        val results = useCase("p1").toList()

        coVerify(exactly = 1) { repository.getPlaylistShareLink("p1") }
        assertEquals(link, (results.single() as Resource.Success).data)
    }
}
