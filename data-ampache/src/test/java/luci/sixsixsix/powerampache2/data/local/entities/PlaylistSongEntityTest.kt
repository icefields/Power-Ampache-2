package luci.sixsixsix.powerampache2.data.local.entities

import io.mockk.every
import io.mockk.mockk
import luci.sixsixsix.powerampache2.domain.models.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Pins the playlist-songs cache contract: playlists hold unique songs. The
 * cache key is song + playlist + user, so a repeated song collapses to a
 * single row on insert - the app never allows repeated entries, and the
 * cache enforces the same contract the add flows do.
 */
class PlaylistSongEntityTest {

    private fun song(id: String) = Song(
        mediaId = id,
        title = id,
        averageRating = -1.0f,
        preciseRating = -1.0f,
        rating = -1.0f
    )

    private fun entries(songs: List<Song>) =
        PlaylistSongEntity.newEntries(songs, playlistId = "p1", username = "tester", serverUrl = "https://ampache.example.com")

    @Test
    fun aRepeatedSongCollapsesToASingleCacheIdentity() {
        val entries = entries(listOf(song("s1"), song("s1")))

        // same song twice: both entries share the key, so the insert keeps one row
        assertEquals(1, entries.map { it.id }.toSet().size)
    }

    @Test
    fun distinctSongsKeepTheirIdentityAndOrder() {
        val entries = entries(listOf(song("s1"), song("s2")))

        assertEquals(2, entries.size)
        assertEquals(listOf("s1", "s2"), entries.map { it.songId })
        assertEquals(listOf(0, 1), entries.map { it.position })
        assertNotEquals(entries[0].id, entries[1].id)
    }

    @Test
    fun theSameSongInDifferentPlaylistsStaysDistinct() {
        val first = PlaylistSongEntity.newEntry(
            songId = "s1", playlistId = "p1", position = 0,
            username = "tester", serverUrl = "https://ampache.example.com"
        )
        val second = PlaylistSongEntity.newEntry(
            songId = "s1", playlistId = "p2", position = 0,
            username = "tester", serverUrl = "https://ampache.example.com"
        )

        assertNotEquals(first.id, second.id)
    }
}
