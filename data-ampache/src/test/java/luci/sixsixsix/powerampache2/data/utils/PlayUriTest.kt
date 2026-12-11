package luci.sixsixsix.powerampache2.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun playerUriOfADownloadResolvesBackToTheFile() {
        val path = "/storage/emulated/0/Android/data/app/files/offline_music/100%_mix (feat. X?).mp3"
        val file = PlayUri.toFileOrNull(PlayUri.fromLocalPath(path))
        assertEquals(File(path).absolutePath, file?.absolutePath)
    }

    @Test
    fun rawPathResolvesToItsFile() {
        assertEquals(File("/a/b c.mp3").absolutePath, PlayUri.toFileOrNull("/a/b c.mp3")?.absolutePath)
    }

    @Test
    fun singleSlashFileUriResolvesToItsFile() {
        assertEquals(File("/a/b.mp3").absolutePath, PlayUri.toFileOrNull("file:/a/b.mp3")?.absolutePath)
    }

    @Test
    fun anythingThatIsNotALocalFileResolvesToNothing() {
        val content = "content://com.android.externalstorage.documents/document/primary%3AMusic%2Fx.mp3"
        assertNull(PlayUri.toFileOrNull(content))
        assertNull(PlayUri.toFileOrNull("https://music.example.com/play/index.php?ssid=1"))
        assertNull(PlayUri.toFileOrNull("file:"))
    }
}
