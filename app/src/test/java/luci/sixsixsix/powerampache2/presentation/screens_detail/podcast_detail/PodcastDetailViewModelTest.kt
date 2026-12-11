package luci.sixsixsix.powerampache2.presentation.screens_detail.podcast_detail

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PodcastRepository
import luci.sixsixsix.powerampache2.domain.models.EpisodePosition
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Podcast
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Regression tests for review issue 2.6: "Pagination can remain idle after loading
 * finishes". The screen now re-fires the bottom trigger when a load completes even if
 * the page has the same size; these tests pin the view-model side of that contract -
 * onBottomReached is rejected while a load runs and accepted again right after a
 * same-size completion, and never again after the end of the list.
 */
class PodcastDetailViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val repository = PagingPodcastRepositoryFake()
    private lateinit var viewModel: PodcastDetailViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository.reset()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** a completed page that brings no new rows must make the view model accept the next bottom event */
    @Test
    fun sameSizePageCompletionAcceptsTheNextBottomEvent() {
        val page = episodeList()
        val gate = CompletableDeferred<List<PodcastEpisode>>()
        repository.script = { offset ->
            when (offset) {
                0 -> flowOf(
                    Resource.Loading<List<PodcastEpisode>>(true),
                    Resource.Success(page, networkData = page),
                    Resource.Loading(false)
                )
                2 -> flow {
                    emit(Resource.Loading<List<PodcastEpisode>>(true))
                    val samePage = gate.await()
                    emit(Resource.Success(samePage, networkData = samePage))
                    emit(Resource.Loading(false))
                }
                else -> flowOf(
                    Resource.Loading<List<PodcastEpisode>>(true),
                    Resource.Success(emptyList(), networkData = emptyList()),
                    Resource.Loading(false)
                )
            }
        }
        viewModel = PodcastDetailViewModel(SavedStateHandle(mapOf("podcastId" to "p1")), repository)
        assertEquals(listOf(0), repository.requestedOffsets)

        // at the bottom while page 2 is in flight: accepted once, then rejected while fetching
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2), repository.requestedOffsets)
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2), repository.requestedOffsets)

        // page 2 completes with the SAME list: size unchanged, the trigger must work again
        gate.complete(page)
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2, 4), repository.requestedOffsets)

        // page 4 is empty: end of the list, no more requests
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2, 4), repository.requestedOffsets)
    }

    /** the bottom event while the first page is still loading is rejected */
    @Test
    fun bottomEventWhileInitialLoadRunsIsRejected() {
        val gate = CompletableDeferred<List<PodcastEpisode>>()
        repository.script = { offset ->
            flow {
                emit(Resource.Loading<List<PodcastEpisode>>(true))
                val page = gate.await()
                emit(Resource.Success(page, networkData = page))
                emit(Resource.Loading(false))
            }
        }
        viewModel = PodcastDetailViewModel(SavedStateHandle(mapOf("podcastId" to "p1")), repository)

        viewModel.onBottomReached()
        assertEquals(listOf(0), repository.requestedOffsets)

        // the first page completes: the next bottom event now goes through
        gate.complete(episodeList())
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2), repository.requestedOffsets)
    }

    /** a failed page load must not be repeated by the bottom event until a refresh */
    @Test
    fun failedLoadIsNotRetriedByTheBottomEventUntilRefresh() {
        val page = episodeList()
        repository.script = { offset ->
            when (offset) {
                0 -> flowOf(
                    Resource.Loading<List<PodcastEpisode>>(true),
                    Resource.Success(page, networkData = page),
                    Resource.Loading(false)
                )
                // every later page fails, as with no connection
                else -> flowOf(
                    Resource.Loading<List<PodcastEpisode>>(true),
                    Resource.Error<List<PodcastEpisode>>(exception = IOException("offline")),
                    Resource.Loading(false)
                )
            }
        }
        viewModel = PodcastDetailViewModel(SavedStateHandle(mapOf("podcastId" to "p1")), repository)
        assertEquals(listOf(0), repository.requestedOffsets)

        // the page load fails and resets the loading flags: the bottom event goes through once
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2), repository.requestedOffsets)
        assertFalse(viewModel.state.isFetchingMore)

        // it must not go through again: the failed request would repeat without end
        viewModel.onBottomReached()
        assertEquals(listOf(0, 2), repository.requestedOffsets)

        // a refresh starts the paging again
        viewModel.refresh()
        assertEquals(listOf(0, 2, 0), repository.requestedOffsets)
    }

    private fun episodeList() = listOf(
        PodcastEpisode(
            id = "1", title = "t1", podcast = MusicAttribute("p1", "podcast"), description = "d",
            author = "a", pubDateEpochSec = 1_700_000_000L, state = "completed", time = 1000,
            size = 1_000_000L, mime = "audio/mpeg", filename = "e1.mp3",
            artUrl = "https://art", website = "https://w"
        ),
        PodcastEpisode(
            id = "2", title = "t2", podcast = MusicAttribute("p1", "podcast"), description = "d",
            author = "a", pubDateEpochSec = 1_700_000_000L, state = "completed", time = 1000,
            size = 1_000_000L, mime = "audio/mpeg", filename = "e2.mp3",
            artUrl = "https://art", website = "https://w"
        )
    )
}

/** scripted repository: records the requested offsets and serves a page script */
private class PagingPodcastRepositoryFake : PodcastRepository {
    val requestedOffsets = mutableListOf<Int>()
    var script: (suspend (offset: Int) -> Flow<Resource<List<PodcastEpisode>>>)? = null

    fun reset() {
        requestedOffsets.clear()
        script = null
    }

    override val downloadedEpisodesFlow: Flow<List<PodcastEpisode>> = MutableStateFlow(listOf())
    override val episodePositionsFlow: Flow<Map<String, EpisodePosition>> = MutableStateFlow(mapOf())
    override suspend fun getPodcasts(fetchRemote: Boolean): Flow<Resource<List<Podcast>>> = flowOf()
    override suspend fun getPodcast(podcastId: String): Podcast? = null
    override suspend fun getPodcastEpisodes(podcastId: String, offset: Int, fetchRemote: Boolean): Flow<Resource<List<PodcastEpisode>>> {
        requestedOffsets += offset
        return script?.invoke(offset) ?: flowOf()
    }
    override suspend fun getEpisodeUri(episode: PodcastEpisode): String = "episode://${episode.id}"
    override suspend fun isEpisodeDownloaded(episodeId: String): Boolean = false
    override suspend fun downloadEpisode(episode: PodcastEpisode) { }
    override suspend fun downloadEpisodeAndAddToDb(episodeId: String, multiUserId: String?, podcastId: String?, podcastName: String?): PodcastEpisode? = null
    override suspend fun deleteDownloadedEpisode(episode: PodcastEpisode) { }
    override suspend fun getEpisodePosition(episodeId: String): EpisodePosition? = null
    override suspend fun saveEpisodePosition(position: EpisodePosition) { }
    override suspend fun clearEpisodePosition(episodeId: String) { }
}
