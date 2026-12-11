package luci.sixsixsix.powerampache2.domain.usecase.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import org.junit.Assert.assertEquals
import org.junit.Test

class CreateNewPlaylistUseCaseTest {

    @Test
    fun invokeDelegatesTheCreationToTheRepository() = runTest {
        val repository = mockk<PlaylistsRepository>()
        val playlist = mockk<luci.sixsixsix.powerampache2.domain.models.Playlist>(relaxed = true)
        coEvery { repository.createNewPlaylist("Mixtape", PlaylistType.private) } returns flowOf(Resource.Success(playlist))
        val useCase = CreateNewPlaylistUseCase(repository)

        val results = useCase("Mixtape", PlaylistType.private).toList()

        coVerify(exactly = 1) { repository.createNewPlaylist("Mixtape", PlaylistType.private) }
        assertEquals(1, results.size)
    }
}
