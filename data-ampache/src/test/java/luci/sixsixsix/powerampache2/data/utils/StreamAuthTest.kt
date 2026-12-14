package luci.sixsixsix.powerampache2.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Regression tests for the playback error after the session expired while the app was
 * away: the queue holds the stream link built with the token of that moment, and the
 * server answers 401 for it once the session was renewed.
 */
class StreamAuthTest {

    private val host = "music.example.com"
    private val stale =
        "https://$host/json.server.php?action=stream&stats=0&auth=OLD-TOKEN&type=song&id=17"

    @Test
    fun staleTokenIsReplacedAndNothingElseChanges() {
        val renewed = StreamAuth.withCurrentToken(stale, serverHost = host, token = "NEW-TOKEN")
        assertEquals(
            "https://$host/json.server.php?action=stream&stats=0&auth=NEW-TOKEN&type=song&id=17",
            renewed
        )
    }

    @Test
    fun authAsLastParameterIsReplaced() {
        assertEquals(
            "https://$host/json.server.php?action=stream&id=17&auth=NEW-TOKEN",
            StreamAuth.withCurrentToken(
                "https://$host/json.server.php?action=stream&id=17&auth=OLD-TOKEN",
                serverHost = host, token = "NEW-TOKEN"
            )
        )
    }

    @Test
    fun currentTokenLeavesTheLinkAlone() {
        val same = "https://$host/json.server.php?action=stream&auth=NEW-TOKEN&type=song&id=17"
        assertSame(same, StreamAuth.withCurrentToken(same, serverHost = host, token = "NEW-TOKEN"))
    }

    @Test
    fun onlyTheExactParameterIsReplaced() {
        val renewed = StreamAuth.withCurrentToken(
            "https://$host/json.server.php?xauth=OLD-TOKEN&auth=OLD-TOKEN&type=song",
            serverHost = host, token = "NEW-TOKEN"
        )
        assertEquals("https://$host/json.server.php?xauth=OLD-TOKEN&auth=NEW-TOKEN&type=song", renewed)
    }

    @Test
    fun localFilesAndOtherLinksAreLeftAlone() {
        val token = "NEW-TOKEN"
        for (untouched in listOf(
            "file:///storage/emulated/0/Music/17.mp3",
            "content://com.android.externalstorage.documents/document/17",
            "https://other.example.com/json.server.php?action=stream&auth=OLD-TOKEN",
            "https://$host/ampache/play/17.mp3",
            "https://$host/json.server.php?action=stream&type=song&id=17"
        )) {
            assertSame(untouched, StreamAuth.withCurrentToken(untouched, serverHost = host, token = token))
        }
    }

    @Test
    fun withoutServerOrTokenTheLinkIsLeftAlone() {
        assertSame(stale, StreamAuth.withCurrentToken(stale, serverHost = null, token = "NEW-TOKEN"))
        assertSame(stale, StreamAuth.withCurrentToken(stale, serverHost = host, token = null))
        assertSame(stale, StreamAuth.withCurrentToken(stale, serverHost = host, token = ""))
        // a token that could break the query is not written into the link
        assertSame(stale, StreamAuth.withCurrentToken(stale, serverHost = host, token = "NEW&TOKEN"))
    }

    @Test
    fun httpServerIsRenewedToo() {
        val renewed = StreamAuth.withCurrentToken(
            "http://$host/json.server.php?action=stream&auth=OLD-TOKEN&type=song&id=17",
            serverHost = host, token = "NEW-TOKEN"
        )
        assertNotEquals("OLD-TOKEN", renewed.substringAfter("auth=").substringBefore('&'))
    }

    @Test
    fun podcastEpisodeLinkIsRenewed() {
        val renewed = StreamAuth.withCurrentToken(
            "https://$host/json.server.php?action=stream&stats=0&auth=OLD-TOKEN&type=podcast_episode&id=42",
            serverHost = host, token = "NEW-TOKEN"
        )
        assertEquals(
            "https://$host/json.server.php?action=stream&stats=0&auth=NEW-TOKEN&type=podcast_episode&id=42",
            renewed
        )
    }
}
