package luci.sixsixsix.powerampache2.presentation.screens.artists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.Artist
import luci.sixsixsix.powerampache2.domain.models.ArtistSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import luci.sixsixsix.powerampache2.domain.usecase.artists.ArtistsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.OfflineModeFlowUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ArtistsViewModelTest {

    private val artistsUseCase = mockk<ArtistsUseCase>()
    private val offlineModeFlowUseCase = mockk<OfflineModeFlowUseCase>()
    private lateinit var viewModel: ArtistsViewModel

    private val artists = listOf(Artist(id = "a1", name = "Cynic"))

    @Before
    fun setup() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { offlineModeFlowUseCase() } returns flowOf(false)
        coEvery {
            artistsUseCase(any(), any(), any(), any(), any())
        } returns flowOf(Resource.Success(data = artists, networkData = artists))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun makeViewModel() {
        viewModel = ArtistsViewModel(artistsUseCase, offlineModeFlowUseCase)
    }

    @Test
    fun `sort order event updates state and refetches with the new sort`() = runTest {
        makeViewModel()
        viewModel.onEvent(ArtistEvent.OnSortOrder(ArtistSortOrder.ALBUM_COUNT))
        advanceUntilIdle()

        assertEquals(ArtistSortOrder.ALBUM_COUNT, viewModel.state.sort)
        coVerify(atLeast = 1) {
            artistsUseCase(sort = ArtistSortOrder.ALBUM_COUNT, order = any(), query = any(), offset = any(), fetchRemote = any())
        }
    }

    @Test
    fun `sort direction event updates state and refetches with the new direction`() = runTest {
        makeViewModel()
        viewModel.onEvent(ArtistEvent.OnSortDirection(SortOrder.DESC))
        advanceUntilIdle()

        assertEquals(SortOrder.DESC, viewModel.state.order)
        coVerify(atLeast = 1) {
            artistsUseCase(sort = any(), order = SortOrder.DESC, query = any(), offset = any(), fetchRemote = any())
        }
    }

    @Test
    fun `success emissions update the artist list`() = runTest {
        makeViewModel()
        advanceUntilIdle()

        assertEquals(artists, viewModel.state.artists)
    }

    @Test
    fun `refresh forces a remote fetch`() = runTest {
        makeViewModel()
        viewModel.onEvent(ArtistEvent.Refresh)
        advanceUntilIdle()

        coVerify(atLeast = 1) {
            artistsUseCase(fetchRemote = true, query = any(), offset = any(), sort = any(), order = any())
        }
    }

    @Test
    fun `search query change updates the query and fetches`() = runTest {
        makeViewModel()
        viewModel.onEvent(ArtistEvent.OnSearchQueryChange("ulcerate"))
        advanceUntilIdle()

        assertEquals("ulcerate", viewModel.state.searchQuery)
        coVerify(atLeast = 1) {
            artistsUseCase(query = "ulcerate", fetchRemote = any(), offset = any(), sort = any(), order = any())
        }
    }
}
