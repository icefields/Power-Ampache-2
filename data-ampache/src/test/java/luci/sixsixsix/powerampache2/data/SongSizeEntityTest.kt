package luci.sixsixsix.powerampache2.data

import luci.sixsixsix.powerampache2.data.local.entities.toDownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.toSong
import luci.sixsixsix.powerampache2.data.local.entities.toSongEntity
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class SongSizeEntityTest {
    private val largeSize = 2147483648L
    private val song = Song(
        mediaId = "123",
        title = "Large recording",
        artist = MusicAttribute("1", "Artist"),
        album = MusicAttribute("2", "Album"),
        size = largeSize,
        averageRating = 0f,
        preciseRating = 0f,
        rating = 0f
    )

    @Test
    fun songEntityRoundTripPreservesLargeSize() {
        val entity = song.toSongEntity(username = "user", serverUrl = "server")

        assertEquals(largeSize, entity.size)
        assertEquals(largeSize, entity.toSong().size)
    }

    @Test
    fun downloadedSongEntityRoundTripPreservesLargeSize() {
        val entity = song.toDownloadedSongEntity(
            downloadedSongUri = "file",
            downloadedImageUri = "image",
            owner = "user",
            serverUrl = "server"
        )

        assertEquals(largeSize, entity.size)
        assertEquals(largeSize, entity.toSong().size)
    }
}
