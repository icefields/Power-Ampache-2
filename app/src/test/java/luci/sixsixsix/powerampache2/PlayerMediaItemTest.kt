package luci.sixsixsix.powerampache2

import luci.sixsixsix.powerampache2.common.toPlayerMediaItem
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import luci.sixsixsix.powerampache2.presentation.models.toLiveStreamUI
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** what the player receives for a song, an episode and a station */
@OptIn(UnstableApi::class)
class PlayerMediaItemTest {

    @Test
    fun aSongKeepsTheIdOfTheServerAsItsPlayerId() {
        val item = testSong("7").toPlayerMediaItem("https://server.example/song/7")
        assertEquals("7", item.mediaId)
    }

    @Test
    fun anEpisodeKeepsItsPrefixedId() {
        assertEquals("pe-7", testEpisode("7").toPlayerMediaItem("https://server.example/episode/7").mediaId)
    }

    @Test
    fun aStationIsARadioStationWithItsOwnIdAndAddress() {
        val station = LiveStream(id = "7", name = "Jazz", url = "https://radio.example/stream", codec = "mp3").toLiveStreamUI()
        val item = station.toPlayerMediaItem(station.stream.url)
        assertEquals("ls-7", item.mediaId)
        assertEquals("Jazz", item.mediaMetadata.title)
        assertEquals("Jazz", item.mediaMetadata.station)
        assertEquals("https://radio.example/stream", item.localConfiguration?.uri.toString())
        assertEquals("audio/mpeg", item.localConfiguration?.mimeType)
    }

    @Test
    fun aStationWithAnUnknownCodecLetsThePlayerFindTheType() {
        val station = LiveStream(id = "7", url = "https://radio.example/stream").toLiveStreamUI()
        assertNull(station.toPlayerMediaItem(station.stream.url).localConfiguration?.mimeType)
    }
}
