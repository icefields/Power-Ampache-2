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

class PlaylistLikeUseCaseTest {

    @Test
    fun invokeDelegatesTheLikeStateToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val flow = flowOf<Resource<Any>>(Resource.Success(Any()))
        coEvery { repository.likePlaylist("p1", true) } returns flow
        val useCase = PlaylistLikeUseCase(repository)

        val results = useCase("p1", true).toList()

        coVerify(exactly = 1) { repository.likePlaylist("p1", true) }
        assertEquals(1, results.size)
    }
}
