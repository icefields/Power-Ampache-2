package luci.sixsixsix.powerampache2.data

import androidx.room.InvalidationTracker
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.PodcastDao
import luci.sixsixsix.powerampache2.data.local.TimelineDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import luci.sixsixsix.powerampache2.domain.utils.StorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Regression tests for review issue 2.4: "Delete all can orphan app-storage episode files".
 * Files must go before rows, every failed path (app storage and SAF) keeps its record,
 * a failed folder wipe keeps the song rows, and the flow reports the failure instead
 * of an unconditional Success.
 */
class DeleteAllDownloadedSongsTest {

    private val musicDao = mockk<MusicDao>(relaxed = true)
    private val podcastDao = mockk<PodcastDao>(relaxed = true)
    private val db = FakeMusicDatabase(musicDao, podcastDao)
    private val storage = FakeStorage()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val api = mockk<MainNetwork>(relaxed = true)
    private lateinit var repository: SettingsRepositoryImpl

    @Before
    fun setup() {
        storage.reset()
        repository = SettingsRepositoryImpl(api, db, errorHandler, storage)
    }

    @Test
    fun filesDeletedOnAllBackendsThenRowsClearedAndSuccess() = runTest {
        coEvery { podcastDao.getAllDownloadedEpisodePaths() } returns
            listOf("/data/user/0/app/files/offline_music/u/podcasts/p/ep1.mp3", "content://saf/ep2")

        val emissions = repository.deleteAllDownloadedSongs().toList()

        // every recorded path is attempted, not only the SAF ones
        assertEquals(
            listOf("/data/user/0/app/files/offline_music/u/podcasts/p/ep1.mp3", "content://saf/ep2"),
            storage.deletedEpisodePaths
        )
        coVerify { musicDao.deleteAllDownloadedSong() }
        coVerify { podcastDao.deleteAllDownloadedEpisodes(keepPaths = emptyList()) }
        assertTrue(emissions.first() is Resource.Loading<*>)
        assertTrue(emissions.any { it is Resource.Success<*> })
        assertTrue(emissions.none { it is Resource.Error<*> })
    }

    @Test
    fun failedAppStorageEpisodeFileKeepsItsRowAndReportsError() = runTest {
        coEvery { podcastDao.getAllDownloadedEpisodePaths() } returns
            listOf("/data/app/ep1.mp3", "content://saf/ep2")
        storage.failPaths = setOf("/data/app/ep1.mp3")

        val emissions = repository.deleteAllDownloadedSongs().toList()

        coVerify { podcastDao.deleteAllDownloadedEpisodes(keepPaths = listOf("/data/app/ep1.mp3")) }
        // the folder wipe succeeded, so the song rows may still go
        coVerify { musicDao.deleteAllDownloadedSong() }
        val error = emissions.filterIsInstance<Resource.Error<*>>().single()
        assertTrue("message should name the kept file count: ${error.message}",
            error.message!!.contains("1 episode file(s) kept"))
    }

    @Test
    fun failedFolderWipeKeepsSongRowsAndReportsError() = runTest {
        coEvery { podcastDao.getAllDownloadedEpisodePaths() } returns listOf("/data/app/ep1.mp3")
        storage.wipeResult = false

        val emissions = repository.deleteAllDownloadedSongs().toList()

        // episode files went individually, so their rows are safe to clear
        coVerify { podcastDao.deleteAllDownloadedEpisodes(keepPaths = emptyList()) }
        // the wipe failed: the song rows must stay so the user can retry
        coVerify(exactly = 0) { musicDao.deleteAllDownloadedSong() }
        val error = emissions.filterIsInstance<Resource.Error<*>>().single()
        assertTrue("message should name the wipe failure: ${error.message}",
            error.message!!.contains("folder wipe failed"))
    }

    @Test
    fun throwingEpisodeDeletionIsContainedKeepsTheRowAndReportsError() = runTest {
        coEvery { podcastDao.getAllDownloadedEpisodePaths() } returns listOf("content://saf/boom")
        storage.throwingPaths = setOf("content://saf/boom")

        val emissions = repository.deleteAllDownloadedSongs().toList()

        coVerify { podcastDao.deleteAllDownloadedEpisodes(keepPaths = listOf("content://saf/boom")) }
        coVerify { errorHandler.logError(any(), any()) }
        val error = emissions.filterIsInstance<Resource.Error<*>>().single()
        assertTrue("message should name the kept file count: ${error.message}",
            error.message!!.contains("1 episode file(s) kept"))
    }

    /** subclass fake: MusicDatabase only exposes abstract DAO vals */
    private class FakeMusicDatabase(
        override val dao: MusicDao,
        override val podcastDao: PodcastDao,
        /** never used in these tests; relaxed so Room-style calls on it do nothing */
        override val timelineDao: TimelineDao = mockk(relaxed = true)
    ) : MusicDatabase() {
        /** generated by Room in the real subclass, never used in these tests */
        override fun createInvalidationTracker(): InvalidationTracker =
            throw UnsupportedOperationException("fake database, no invalidation tracking")
        override fun clearAllTables() { }
    }

    /** scripted storage: records deletions, fails or throws on demand */
    private class FakeStorage : StorageManager {
        val deletedEpisodePaths = mutableListOf<String>()
        var failPaths: Set<String> = emptySet()
        var throwingPaths: Set<String> = emptySet()
        var wipeResult = true
        var deleteAllCalls = 0

        fun reset() {
            deletedEpisodePaths.clear()
            failPaths = emptySet()
            throwingPaths = emptySet()
            wipeResult = true
            deleteAllCalls = 0
        }

        override suspend fun saveSong(song: Song, inputStream: InputStream): String = "/saved/${song.mediaId}"
        override suspend fun existingSongPath(song: Song): String? = null // no skip-download behaviour in these tests
        override suspend fun existingSongArtPath(song: Song): String? = null
        override suspend fun saveImage(song: Song, inputStream: InputStream): String = "/image"
        override suspend fun saveEpisode(episode: PodcastEpisode, inputStream: InputStream): String = "/episode"
        override suspend fun saveEpisodeImage(episode: PodcastEpisode, inputStream: InputStream): String = "/episode-image"
        override suspend fun deleteEpisodeFile(path: String): Boolean {
            deletedEpisodePaths += path
            if (path in throwingPaths) throw IOException("boom: $path")
            return path !in failPaths
        }
        override suspend fun isFilePresent(path: String): Boolean = true
        override suspend fun deleteSong(song: Song): Boolean = true
        override suspend fun deleteAll(): Boolean {
            deleteAllCalls++
            return wipeResult
        }
        override suspend fun getAllSongsFromInternalStorages(): List<File> = emptyList()
        // the sync of downloaded music is not exercised here: no file is found
        override suspend fun getCustomStorageSongFiles(): List<StoredSongFile> = emptyList()
    }
}
