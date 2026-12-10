package luci.sixsixsix.powerampache2.domain.usecase.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.SongsRepository
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class HighestSongsUseCaseTest {

    @Test
    fun invokeDelegatesToTheRepositoryHighestSongs() = runTest {
        val repository = mockk<SongsRepository>()
        val songs = listOf(mockk<Song>())
        coEvery { repository.getHighestSongs() } returns flowOf(Resource.Success(songs))
        val useCase = HighestSongsUseCase(repository)

        val results = useCase().toList()

        coVerify(exactly = 1) { repository.getHighestSongs() }
        assertEquals(songs, (results.single() as Resource.Success).data)
    }
}
