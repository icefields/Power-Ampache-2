package luci.sixsixsix.powerampache2.presentation.models

import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the List<SongUI>.toSong() mapping: the presentation model list must
 * round-trip back to the same domain songs.
 */
class SongUITest {

    private fun song(id: String, title: String) = Song(
        mediaId = id,
        title = title,
        averageRating = -1.0f,
        preciseRating = -1.0f,
        rating = -1.0f
    )

    @Test
    fun toSongMapsEverySongUIBackToADomainSong() = runTest {
        val songs = listOf(song("s1", "Veil of Maya"), song("s2", "Sentiment"))

        val mapped = songs.toSongUI { true }.toSong()

        assertEquals(2, mapped.size)
        assertEquals(listOf("s1", "s2"), mapped.map { it.mediaId })
        assertEquals(listOf("Veil of Maya", "Sentiment"), mapped.map { it.title })
    }

    @Test
    fun toSongOfAnEmptyListStaysEmpty() {
        assertTrue(emptyList<SongUI>().toSong().isEmpty())
    }
}
