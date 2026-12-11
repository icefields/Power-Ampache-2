package luci.sixsixsix.powerampache2.data.local

import android.content.Context
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.SharedPreferencesManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Skip-download rule: a song whose file already exists at its download location
 * (identical filename) is not downloaded again, but is still recorded in the
 * database. These tests pin existingSongPath/existingSongArtPath for app storage:
 * a matching file is reported, a size-mismatched partial file is not trusted, and
 * an unknown song size falls back to the filename alone.
 */
class StorageManagerExistingSongTest {

    private lateinit var storageDir: File
    private val musicRepository = mockk<MusicRepository>(relaxed = true)
    private val context = mockk<Context>(relaxed = true)
    private val sharedPreferencesManager = mockk<SharedPreferencesManager>(relaxed = true)
    private lateinit var storageManager: StorageManagerImpl

    private val username = "tester"

    /** a Pa2Config with sane defaults: existingSongPath awaits Constants.getConfig(),
     *  so the deferred must be completed or every test hangs to the runTest timeout */
    private fun testConfig() = Pa2Config(
        queueResetOnNewSession = false,
        dogmazicDemoUser = "",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = false,
        dogmazicDemoToken = "",
        dogmazicDemoUrl = "",
        playlistsUserFetch = true,
        smartlistsUserFetch = true,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false
    )

    @Before
    fun setup() {
        storageDir = Files.createTempDirectory("pa2-storage").toFile()
        // existingSongPath reads Constants.getConfig(), which awaits the config
        // deferred: complete it or every test hangs until the runTest timeout
        Constants.setConfig(testConfig())
        coEvery { musicRepository.isDownloadsSdCard() } returns false
        coEvery { musicRepository.getUsername() } returns username
        every { context.filesDir } returns storageDir
        every { context.getExternalFilesDir(any()) } returns null
        every { sharedPreferencesManager.customDownloadRootUri } returns null
        storageManager = StorageManagerImpl(musicRepository, context, sharedPreferencesManager)
    }

    @After
    fun tearDown() {
        storageDir.deleteRecursively()
    }

    private fun song(size: Long = -1L) = Song(
        mediaId = "s1", title = "Veil of Maya",
        album = MusicAttribute("a1", "Focus"),
        artist = MusicAttribute("ar1", "Cynic"),
        filename = "Cynic/Focus - 01 - Veil of Maya.mp3",
        averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f,
        size = size
    )

    private fun expectedPath() =
        File(storageDir, "offline_music/$username/Cynic/Focus - 01 - Veil of Maya.mp3")

    /** the composed path may carry a cosmetic double slash (the dir helper keeps a trailing one); the filesystem collapses it - compare locations, not strings */
    private fun assertSameLocation(expected: File, actualPath: String?) {
        assertEquals(expected.canonicalPath, File(actualPath!!).canonicalPath)
    }

    private fun writeFile(bytes: Int): File {
        val file = expectedPath()
        file.parentFile!!.mkdirs()
        file.writeBytes(ByteArray(bytes))
        return file
    }

    @Test
    fun existingFileWithMatchingSizeIsReported() = runTest {
        writeFile(bytes = 128)

        assertSameLocation(expectedPath(), storageManager.existingSongPath(song(size = 128)))
    }

    @Test
    fun partialFileWithMismatchingSizeIsNotTrusted() = runTest {
        writeFile(bytes = 40) // a truncated download from an earlier failure

        assertNull("a partial file must not be treated as the downloaded song",
            storageManager.existingSongPath(song(size = 128)))
    }

    @Test
    fun unknownSizeFallsBackToTheFilename() = runTest {
        writeFile(bytes = 7) // the server did not report a size

        assertSameLocation(expectedPath(), storageManager.existingSongPath(song(size = -1)))
    }

    @Test
    fun missingFileIsNotReported() = runTest {
        assertNull(storageManager.existingSongPath(song(size = 128)))
    }

    @Test
    fun existingArtworkIsReported() = runTest {
        val art = File(storageDir, "offline_music/$username/Cynic/a1.png")
        art.parentFile!!.mkdirs()
        art.writeBytes(ByteArray(4))

        assertEquals(art.absolutePath, storageManager.existingSongArtPath(song()))
    }

    @Test
    fun missingArtworkIsNotReported() = runTest {
        assertNull(storageManager.existingSongArtPath(song()))
    }
}
