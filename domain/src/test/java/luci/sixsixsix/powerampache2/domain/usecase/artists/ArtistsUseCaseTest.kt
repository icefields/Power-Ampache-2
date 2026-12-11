package luci.sixsixsix.powerampache2.domain.usecase.artists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.ArtistsRepository
import luci.sixsixsix.powerampache2.domain.models.ArtistSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistsUseCaseTest {

    private val repository = mockk<ArtistsRepository>()
    private val useCase = ArtistsUseCase(repository)

    @Test
    fun `forwards query offset and the sort selection to the repository`() = runTest {
        val expected = flowOf<Resource<List<luci.sixsixsix.powerampache2.domain.models.Artist>>>()
        coEvery {
            repository.getArtists(any(), any(), any(), any(), any())
        } returns expected

        val result = useCase(
            query = "cynic",
            offset = 40,
            fetchRemote = false,
            sort = ArtistSortOrder.ALBUM_COUNT,
            order = SortOrder.DESC
        )

        assertEquals(expected, result)
        coVerify {
            repository.getArtists(
                fetchRemote = false,
                query = "cynic",
                offset = 40,
                sort = ArtistSortOrder.ALBUM_COUNT,
                order = SortOrder.DESC
            )
        }
    }

    @Test
    fun `defaults to name ascending`() = runTest {
        coEvery { repository.getArtists(any(), any(), any(), any(), any()) } returns flowOf()

        useCase(query = "")

        coVerify {
            repository.getArtists(
                fetchRemote = true,
                query = "",
                offset = 0,
                sort = ArtistSortOrder.NAME,
                order = SortOrder.ASC
            )
        }
    }
}
