package luci.sixsixsix.powerampache2

import luci.sixsixsix.powerampache2.domain.PodcastRepository
import luci.sixsixsix.powerampache2.domain.SongsRepository
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import luci.sixsixsix.powerampache2.player.PlayableUriResolver
import luci.sixsixsix.powerampache2.presentation.models.toLiveStreamUI
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.presentation.models.toSong
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** where the player takes the address of what it plays */
class PlayableUriResolverTest {

    private val songsRepository = mockk<SongsRepository>()
    private val podcastRepository = mockk<PodcastRepository>()
    private lateinit var resolver: PlayableUriResolver

    @Before
    fun setup() {
        resolver = PlayableUriResolver(songsRepository, podcastRepository)
    }

    @Test
    fun aSongIsPlayedThroughTheAddressTheServerGives() = runTest {
        val song = testSong("7")
        coEvery { songsRepository.getSongUri(song.toSong()) } returns "https://server.example/song/7"
        assertEquals("https://server.example/song/7", resolver(song))
        coVerify(exactly = 0) { podcastRepository.getEpisodeUri(any()) }
    }

    @Test
    fun anEpisodeIsPlayedThroughTheAddressTheServerGives() = runTest {
        val episode = testEpisode("7")
        coEvery { podcastRepository.getEpisodeUri(episode.episode) } returns "https://server.example/episode/7"
        assertEquals("https://server.example/episode/7", resolver(episode))
        coVerify(exactly = 0) { songsRepository.getSongUri(any()) }
    }

    @Test
    fun aStationIsPlayedFromItsOwnAddressAndAsksNothingFromTheServer() = runTest {
        val station = LiveStream(id = "7", url = "https://radio.example/stream").toLiveStreamUI()
        assertEquals("https://radio.example/stream", resolver(station))
        coVerify(exactly = 0) { songsRepository.getSongUri(any()) }
        coVerify(exactly = 0) { podcastRepository.getEpisodeUri(any()) }
    }
}
