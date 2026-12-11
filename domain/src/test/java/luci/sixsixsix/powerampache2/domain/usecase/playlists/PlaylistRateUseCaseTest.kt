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

class PlaylistRateUseCaseTest {

    @Test
    fun invokeDelegatesTheRatingToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val flow = flowOf<Resource<Any>>(Resource.Success(Any()))
        coEvery { repository.ratePlaylist("p1", 5) } returns flow
        val useCase = PlaylistRateUseCase(repository)

        val results = useCase("p1", 5).toList()

        coVerify(exactly = 1) { repository.ratePlaylist("p1", 5) }
        assertEquals(1, results.size)
    }
}
