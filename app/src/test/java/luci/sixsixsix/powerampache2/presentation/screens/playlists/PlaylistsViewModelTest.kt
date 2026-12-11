package luci.sixsixsix.powerampache2.presentation.screens.playlists

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.PlaylistSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.DeletePlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsFlow
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.OfflineModeFlowUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PlaylistsViewModelTest {

    private val deletePlaylistUseCase = mockk<DeletePlaylistUseCase>()
    private val playlistsUseCase = mockk<PlaylistsUseCase>()
    private val offlineModeFlow = mockk<OfflineModeFlowUseCase>()
    private val userFlowUseCase = mockk<UserFlowUseCase>()
    private val playlistsFlow = mockk<PlaylistsFlow>()
    private lateinit var viewModel: PlaylistsViewModel

    private val user = User(id = "u1", username = "tester", serverUrl = "https://example.com")
    private val mine = Playlist(id = "p1", name = "Zeta", owner = "tester", items = 5)
    private val other = Playlist(id = "p2", name = "Alpha", owner = "someoneelse", items = 50)

    @Before
    fun setup() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { offlineModeFlow() } returns flowOf(false)
        every { userFlowUseCase() } returns flowOf(user)
        every { playlistsFlow() } returns flowOf(listOf(mine, other))
        coEvery { playlistsUseCase(any(), any(), any()) } returns flowOf(
            Resource.Success(data = listOf(mine, other), networkData = listOf(mine, other))
        )
        coEvery { deletePlaylistUseCase(any()) } returns flowOf(Resource.Success(data = Any()))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun makeViewModel() {
        viewModel = PlaylistsViewModel(
            deletePlaylistUseCase, playlistsUseCase, offlineModeFlow, userFlowUseCase, playlistsFlow
        )
    }

    /** stateIn(WhileSubscribed) needs an active collector */
    private fun kotlinx.coroutines.test.TestScope.collectPlaylists() =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.playlistsStateFlow.collect {}
        }

    @Test
    fun `sort order event updates state and re-sorts the flow`() = runTest {
        makeViewModel()
        collectPlaylists()
        advanceUntilIdle()

        // default (the order the list had before the sort menu): neither is
        // liked or rated, so the current user's playlist comes first
        assertEquals(PlaylistSortOrder.DEFAULT, viewModel.state.sort)
        assertEquals(listOf("p1", "p2"), viewModel.playlistsStateFlow.value.map { it.id })

        viewModel.onEvent(PlaylistEvent.OnSortOrder(PlaylistSortOrder.NAME))
        advanceUntilIdle()

        assertEquals(PlaylistSortOrder.NAME, viewModel.state.sort)
        assertEquals(listOf("p2", "p1"), viewModel.playlistsStateFlow.value.map { it.id })
    }

    @Test
    fun `owned sorting puts the current user's playlists first`() = runTest {
        makeViewModel()
        collectPlaylists()
        advanceUntilIdle()

        viewModel.onEvent(PlaylistEvent.OnSortOrder(PlaylistSortOrder.OWNED))
        advanceUntilIdle()

        assertEquals(listOf("p1", "p2"), viewModel.playlistsStateFlow.value.map { it.id })
    }

    @Test
    fun `sort direction event updates state and reverses the ordering`() = runTest {
        makeViewModel()
        collectPlaylists()
        advanceUntilIdle()

        // name ascending puts Alpha first, the direction flips it
        viewModel.onEvent(PlaylistEvent.OnSortOrder(PlaylistSortOrder.NAME))
        viewModel.onEvent(PlaylistEvent.OnSortDirection(SortOrder.DESC))
        advanceUntilIdle()

        assertEquals(SortOrder.DESC, viewModel.state.order)
        assertEquals(listOf("p1", "p2"), viewModel.playlistsStateFlow.value.map { it.id })
    }

    @Test
    fun `delete event delegates to the delete use case and refreshes`() = runTest {
        makeViewModel()
        viewModel.onEvent(PlaylistEvent.OnPlaylistDelete(mine))
        advanceUntilIdle()

        coVerify(exactly = 1) { deletePlaylistUseCase("p1") }
        coVerify(atLeast = 1) { playlistsUseCase(fetchRemote = true, query = any(), offset = any()) }
    }

    @Test
    fun `refresh forces a remote fetch`() = runTest {
        makeViewModel()
        viewModel.onEvent(PlaylistEvent.Refresh)
        advanceUntilIdle()

        coVerify(atLeast = 1) { playlistsUseCase(fetchRemote = true, query = any(), offset = any()) }
    }

    @Test
    fun `search query change updates state`() = runTest {
        makeViewModel()
        viewModel.onEvent(PlaylistEvent.OnSearchQueryChange("roadburn"))
        advanceUntilIdle()

        assertEquals("roadburn", viewModel.state.searchQuery)
    }
}
