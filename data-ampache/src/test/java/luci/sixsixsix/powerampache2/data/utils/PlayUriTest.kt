package luci.sixsixsix.powerampache2.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.URI

class PlayUriTest {

    /**
     * The exact path from the bug report: an episode titled with '#' whose raw
     * path got amputated at the '#' by Uri.parse and skipped by the player.
     */
    private val reproPath = "/data/user/0/luci.sixsixsix.powerampache2.fdroid.debug" +
        "/files/offline_music/luci2/podcasts/Heavy Metal Philosophy" +
        "/587 - #299 - The 10 Best \"Modern Metal\" Albums of 2026!.mp3"

    @Test
    fun rawPathBecomesEncodedFileUri() {
        assertEquals("file:///a/b%20c.mp3", PlayUri.fromLocalPath("/a/b c.mp3"))
    }

    @Test
    fun reproPathSurvivesRoundTrip() {
        val uri = PlayUri.fromLocalPath(reproPath)
        assertTrue(uri.startsWith("file:///"))
        // a raw '#' or '?' would become a fragment/query delimiter again in any
        // downstream Uri.parse, so the encoded form must not contain either
        assertFalse("encoded uri must not contain '#': $uri", uri.contains("#"))
        assertFalse("encoded uri must not contain '?': $uri", uri.contains("?"))
        // decoded back, the path is the file that was saved
        assertEquals(File(reproPath).absolutePath, File(URI(uri)).absolutePath)
    }

    @Test
    fun uriDelimitersAndPercentRoundTrip() {
        val path = "/music/100%_mix (feat. X?).mp3"
        val uri = PlayUri.fromLocalPath(path)
        assertFalse(uri.contains("?"))
        assertEquals(File(path).absolutePath, File(URI(uri)).absolutePath)
    }

    @Test
    fun contentUriPassesThrough() {
        val content = "content://com.android.externalstorage.documents/tree/primary%3APodcasts" +
            "/document/primary%3APodcasts%2Fepisode.mp3"
        assertEquals(content, PlayUri.fromLocalPath(content))
    }

    @Test
    fun fileUriPassesThrough() {
        val file = "file:///storage/emulated/0/Music/x.mp3"
        assertEquals(file, PlayUri.fromLocalPath(file))
    }
}
