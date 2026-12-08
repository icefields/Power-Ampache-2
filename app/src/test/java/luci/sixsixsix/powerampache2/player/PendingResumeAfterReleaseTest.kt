package luci.sixsixsix.powerampache2.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PodcastRepository
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.EpisodePosition
import luci.sixsixsix.powerampache2.domain.models.Podcast
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Regression test for review issue 2.2: "A pending resume lookup can recreate a
 * released ExoPlayer". The lookup finishing after the service released the player
 * must never touch the recreating PlayerManager.player getter - otherwise a
 * service-less ExoPlayer is retained by the singleton.
 */
class PendingResumeAfterReleaseTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val trackerScope = CoroutineScope(testDispatcher + SupervisorJob())
    private val repository = GatedPodcastRepositoryFake()
    private val playerManager = mockk<PlayerManager>(relaxed = true)
    private val player = mockk<ExoPlayer>(relaxed = true)
    private val playerState = MutableStateFlow<ExoPlayer?>(player)
    private val tracker = EpisodeResumeTracker(repository, trackerScope)
    private val playlistManager = MusicPlaylistManager()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private lateinit var handler: SimpleMediaServiceHandler

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { playerManager.playerState } returns playerState
        handler = SimpleMediaServiceHandler(playerManager, playlistManager, tracker, errorHandler, context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun lateResumeLookupAfterReleaseDoesNotRecreateThePlayer() {
        val gate = CompletableDeferred<EpisodePosition?>()
        repository.positionGate = gate

        // an episode becomes current: the resume lookup starts and blocks on the read
        handler.onMediaItemTransition(
            MediaItem.Builder().setMediaId("pe-7").build(),
            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
        )

        // service teardown: the player is released while the lookup is still pending
        playerState.value = null

        // the slow lookup completes after the release
        gate.complete(EpisodePosition(episodeId = "7", positionMs = 60_000L, durationMs = 600_000L))

        // the handler's permanent scope runs on the real IO dispatcher, so the lookup's
        // last hop is async to this thread: give it a bounded moment to land
        Thread.sleep(500)

        // the recreating player getter was never touched: no zombie ExoPlayer
        verify(exactly = 0) { playerManager.player }
    }
}

/** repository fake whose position read blocks until the test releases the gate */
private class GatedPodcastRepositoryFake : PodcastRepository {
    var positionGate: CompletableDeferred<EpisodePosition?>? = null

    override val downloadedEpisodesFlow: Flow<List<PodcastEpisode>> = MutableStateFlow(listOf())
    override val episodePositionsFlow: Flow<Map<String, EpisodePosition>> = MutableStateFlow(mapOf())
    override suspend fun getPodcasts(fetchRemote: Boolean): Flow<Resource<List<Podcast>>> = flowOf()
    override suspend fun getPodcast(podcastId: String): Podcast? = null
    override suspend fun getPodcastEpisodes(podcastId: String, offset: Int, fetchRemote: Boolean): Flow<Resource<List<PodcastEpisode>>> = flowOf()
    override suspend fun getEpisodeUri(episode: PodcastEpisode): String = "episode://${episode.id}"
    override suspend fun isEpisodeDownloaded(episodeId: String): Boolean = false
    override suspend fun downloadEpisode(episode: PodcastEpisode) { }
    override suspend fun downloadEpisodeAndAddToDb(episodeId: String, multiUserId: String?, podcastId: String?, podcastName: String?): PodcastEpisode? = null
    override suspend fun deleteDownloadedEpisode(episode: PodcastEpisode) { }
    override suspend fun getEpisodePosition(episodeId: String): EpisodePosition? = positionGate?.await()
    override suspend fun saveEpisodePosition(position: EpisodePosition) { }
    override suspend fun clearEpisodePosition(episodeId: String) { }
}
