package luci.sixsixsix.powerampache2.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.PodcastRepository
import luci.sixsixsix.powerampache2.domain.models.EpisodePosition
import luci.sixsixsix.powerampache2.domain.models.Podcast
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regression tests for the review of PR #566: "the listening position of a finished
 * episode is not saved". Playback reaching the end used to reset the tracker as if no
 * item were current, so rewinding or replaying the finished episode saved nothing.
 */
class EpisodeResumeTrackerTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val repository = RecordingPodcastRepositoryFake()
    private val tracker = EpisodeResumeTracker(
        repository,
        CoroutineScope(testDispatcher + SupervisorJob())
    )
    private val episode = "pe-7"
    private val duration = 600_000L

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** an episode that plays normally: the resume lookup is applied and the user is at 1:40 */
    private fun startListeningAt(positionMs: Long) {
        val generation = tracker.onItemStarted(episode)
        tracker.onResumeApplied(generation, 0)
        tracker.onSeek(episode, positionMs, duration)
        repository.savedPositions.clear()
        repository.clearedIds.clear()
    }

    @Test
    fun aFinishedEpisodeThatIsRewoundStillSavesItsPosition() {
        startListeningAt(100_000)
        tracker.onPlaybackEnded()

        // the user drags the progress bar back and listens on
        tracker.onSeek(episode, 50_000, duration)
        tracker.onProgress(episode, 60_000, duration)
        tracker.onPause(episode, 70_000, duration)

        assertTrue(repository.savedPositions.toString(), 50_000L in repository.savedPositions)
        assertEquals(70_000L, repository.savedPositions.last())
        assertTrue(repository.clearedIds.isEmpty())
    }

    @Test
    fun theEndOfAFinishedEpisodeClearsItsStoredPosition() {
        startListeningAt(300_000)

        tracker.onPlaybackEnded()
        // paused again at the exact end of the item
        tracker.onPause(episode, duration, duration)

        assertEquals(listOf("7"), repository.clearedIds)
        assertTrue(repository.savedPositions.isEmpty())
    }

    @Test
    fun theEndVoidsAPendingResumeLookup() {
        val generation = tracker.onItemStarted(episode)
        assertTrue(tracker.isResumePending(generation))

        tracker.onPlaybackEnded()

        assertFalse(tracker.isResumePending(generation))
    }
}

/** records every position the tracker writes, and every position it clears */
private class RecordingPodcastRepositoryFake : PodcastRepository {
    val savedPositions = mutableListOf<Long>()
    val clearedIds = mutableListOf<String>()

    override val downloadedEpisodesFlow: Flow<List<PodcastEpisode>> = MutableStateFlow(listOf())
    override val episodePositionsFlow: Flow<Map<String, EpisodePosition>> = MutableStateFlow(mapOf())
    override suspend fun getPodcasts(fetchRemote: Boolean): Flow<Resource<List<Podcast>>> =
        MutableStateFlow(Resource.Success(emptyList<Podcast>()))
    override suspend fun getPodcast(podcastId: String): Podcast? = null
    override suspend fun getPodcastEpisodes(
        podcastId: String,
        offset: Int,
        fetchRemote: Boolean
    ): Flow<Resource<List<PodcastEpisode>>> =
        MutableStateFlow(Resource.Success(emptyList<PodcastEpisode>()))
    override suspend fun getEpisodeUri(episode: PodcastEpisode): String = "episode://${episode.id}"
    override suspend fun isEpisodeDownloaded(episodeId: String): Boolean = false
    override suspend fun downloadEpisode(episode: PodcastEpisode) { }
    override suspend fun downloadEpisodeAndAddToDb(
        episodeId: String,
        multiUserId: String?,
        podcastId: String?,
        podcastName: String?
    ): PodcastEpisode? = null
    override suspend fun deleteDownloadedEpisode(episode: PodcastEpisode) { }
    override suspend fun getEpisodePosition(episodeId: String): EpisodePosition? = null
    override suspend fun saveEpisodePosition(position: EpisodePosition) {
        savedPositions += position.positionMs
    }
    override suspend fun clearEpisodePosition(episodeId: String) {
        clearedIds += episodeId
    }
}
