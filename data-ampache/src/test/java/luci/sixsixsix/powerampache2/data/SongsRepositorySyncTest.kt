package luci.sixsixsix.powerampache2.data

import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongFilenameRow
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.SongsResponse
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.datasource.DbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import luci.sixsixsix.powerampache2.domain.utils.StorageManager
import luci.sixsixsix.powerampache2.domain.utils.WorkerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SongsRepositorySyncTest {
    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val storageManager = mockk<StorageManager>()
    private val gson = Gson()
    private lateinit var repository: SongsRepositoryImpl

    @Before
    fun setup() {
        every { db.dao } returns dao
        Constants.config = Pa2Config(
            queueResetOnNewSession = true, dogmazicDemoUser = "demo", forceLoginDialogsOnAllVersions = false,
            enableTokenLogin = true, dogmazicDemoToken = "t", dogmazicDemoUrl = "https://demo.example.com",
            playlistsUserFetch = true, smartlistsUserFetch = true, playlistsAdminFetch = false,
            smartlistsAdminFetch = false, playlistsServerAllFetch = false, useIncrementalLimitForAlbums = false
        )
        repository = SongsRepositoryImpl(
            api, db, mockk<ErrorHandler>(relaxed = true), storageManager, mockk<WorkerHelper>(relaxed = true),
            mockk<DbDataSource>(relaxed = true), mockk<SongsOfflineDataSource>(relaxed = true),
            mockk<SongsDbDataSource>(relaxed = true), mockk<SongsRemoteDataSource>(relaxed = true),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job()),
            mockk(relaxed = true), mockk(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
    }

    /** an answer of the server with songs whose file name on the server is [paths] */
    private fun page(vararg paths: String): SongsResponse {
        val songs = paths.joinToString(",") { """{"id": "s$it", "title": "Song $it", "filename": "$it", "album": {"id": "1", "name": "A"}, "artist": {"id": "2", "name": "B"}}""" }
        return gson.fromJson("""{"song": [$songs]}""", SongsResponse::class.java)
    }

    private fun cached(vararg pairs: Pair<String, String>) = pairs.map { SongFilenameRow(mediaId = it.first, filename = it.second) }
    private fun file(path: String) = StoredSongFile(relativePath = path, uri = "content://card/$path")
    private fun songEntity(id: String) = mockk<SongEntity>(relaxed = true) { every { mediaId } returns id }

    @Test
    fun theLibraryIsReadPageAfterPageUntilAnEmptyPage() = runTest {
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returnsMany listOf(
            page(*Array(1000) { "p$it.mp3" }), page("last.mp3"), page()
        )
        val count = repository.syncLibrary()
        assertEquals(1001, count)
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 0) }
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 1000) }
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 1001) }
        coVerify(exactly = 2) { dao.insertSongs(any()) }
    }

    @Test
    fun aLibraryThatFitsOnePageIsReadOnce() = runTest {
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returnsMany listOf(page("a.mp3", "b.mp3"), page())
        assertEquals(2, repository.syncLibrary())
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 0) }
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 2) }
    }

    @Test
    fun aServerThatGivesShortPagesIsReadToTheEnd() = runTest {
        // the server caps its pages below the size asked for: the reading goes on until an empty page
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returnsMany listOf(
            page(*Array(500) { "p$it.mp3" }), page(*Array(500) { "q$it.mp3" }), page()
        )
        assertEquals(1000, repository.syncLibrary())
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 0) }
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 500) }
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 1000) }
    }

    @Test
    fun aServerThatIgnoresTheOffsetDoesNotKeepTheReadingBusyForever() = runTest {
        // every call answers the same page: the reading stops instead of starting again forever
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returns page("a.mp3", "b.mp3")
        assertEquals(2, repository.syncLibrary())
        coVerify(exactly = 2) { api.getSongs(any(), any(), any(), any(), any()) }
    }

    @Test
    fun anEmptyLibraryReadsNothing() = runTest {
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returns page()
        assertEquals(0, repository.syncLibrary())
        coVerify(exactly = 0) { dao.insertSongs(any()) }
    }

    /** the answers of the server in order: a page, or a failure */
    private fun answersInOrder(vararg answers: Any) {
        val queue = java.util.ArrayDeque(answers.toList())
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } answers {
            val next = queue.removeFirst()
            if (next is Throwable) throw next
            next as SongsResponse
        }
    }

    @Test
    fun aPageThatFailsOnceIsAskedAgain() = runTest {
        answersInOrder(java.io.IOException("connection reset"), page("a.mp3"), page())
        assertEquals(1, repository.syncLibrary())
        coVerify(exactly = 3) { api.getSongs(any(), any(), any(), any(), any()) }
        coVerify(exactly = 2) { api.getSongs("token1", 1000, "", 0, 0) }
    }

    @Test
    fun aPageThatKeepsFailingStopsTheReadingAfterThreeTries() = runTest {
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } throws retrofit2.HttpException(
            retrofit2.Response.error<Any>(400, okhttp3.ResponseBody.create(null, ""))
        )
        val failed = runCatching { repository.syncLibrary() }
        assertTrue(failed.isFailure)
        coVerify(exactly = 3) { api.getSongs(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { dao.insertSongs(any()) }
    }

    @Test
    fun theSecondPageIsAskedForAgainWithoutReadingTheFirstOneTwice() = runTest {
        answersInOrder(page("a.mp3"), java.io.IOException("cut"), page("b.mp3"), page())
        assertEquals(2, repository.syncLibrary())
        coVerify(exactly = 1) { api.getSongs("token1", 1000, "", 0, 0) }
        coVerify(exactly = 2) { api.getSongs("token1", 1000, "", 0, 1) }
    }

    @Test
    fun aLibraryThatCannotBeReadToTheEndStillSyncsTheFilesWhoseSongIsKnown() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("Rock/01.mp3"), file("Jazz/02.mp3"))
        coEvery { dao.getSongFilenames() } returns cached("s1" to "Rock/01.mp3")
        coEvery { dao.getOfflineSongs() } returns listOf()
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } throws java.io.IOException("server busy")
        coEvery { dao.getSongsByIds(listOf("s1")) } returns listOf(songEntity("s1"))
        assertEquals(1, repository.syncDownloadedSongs())
    }

    @Test
    fun aRefusedReadIsNotSwallowed() = runTest {
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returns
            gson.fromJson("""{"error": {"errorAction": "songs", "errorCode": "4701", "errorMessage": "Invalid Login - session expired", "errorType": "account"}}""", SongsResponse::class.java)
        val failed = runCatching { repository.syncLibrary() }
        assertTrue(failed.isFailure)
    }

    @Test
    fun withoutACustomLocationNothingIsRead() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf()
        assertEquals(0, repository.syncDownloadedSongs())
        coVerify(exactly = 0) { api.getSongs(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { dao.addDownloadedSongsIgnoreOnConflict(any()) }
    }

    @Test
    fun aFileWhoseSongIsKnownIsAddedWithItsOwnAddress() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("Rock/01.mp3"))
        coEvery { dao.getSongFilenames() } returns cached("s1" to "Rock/01.mp3")
        coEvery { dao.getOfflineSongs() } returns listOf()
        coEvery { dao.getSongsByIds(listOf("s1")) } returns listOf(songEntity("s1"))
        assertEquals(1, repository.syncDownloadedSongs())
        // every song is in the cache: the server is not asked for the library
        coVerify(exactly = 0) { api.getSongs(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { dao.addDownloadedSongsIgnoreOnConflict(match { it.size == 1 && it.first().songUri == "content://card/Rock/01.mp3" }) }
    }

    @Test
    fun aFileAlreadyDownloadedIsSkipped() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("Rock/01.mp3"))
        coEvery { dao.getSongFilenames() } returns cached("s1" to "Rock/01.mp3")
        coEvery { dao.getOfflineSongs() } returns listOf(mockk<DownloadedSongEntity>(relaxed = true) { every { mediaId } returns "S1" })
        assertEquals(0, repository.syncDownloadedSongs())
        coVerify(exactly = 0) { dao.addDownloadedSongsIgnoreOnConflict(any()) }
        coVerify(exactly = 0) { api.getSongs(any(), any(), any(), any(), any()) }
    }

    @Test
    fun aFileWhoseSongIsNotInTheCacheReadsTheLibraryOnce() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("Rock/01.mp3"), file("Jazz/02.mp3"))
        // the first reading knows one song, the second knows both: the library was read in between
        coEvery { dao.getSongFilenames() } returnsMany listOf(cached("s1" to "Rock/01.mp3"), cached("s1" to "Rock/01.mp3", "s2" to "Jazz/02.mp3"))
        coEvery { dao.getOfflineSongs() } returns listOf()
        // the server gives one page, then the empty page that ends the reading
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returnsMany listOf(page("Jazz/02.mp3"), page())
        coEvery { dao.getSongsByIds(listOf("s1", "s2")) } returns listOf(songEntity("s1"), songEntity("s2"))
        assertEquals(2, repository.syncDownloadedSongs())
        coVerify(exactly = 2) { api.getSongs(any(), any(), any(), any(), any()) }
    }

    @Test
    fun manyFilesAreAskedToTheDatabaseByGroups() = runTest {
        val ids = (1..1201).map { "s$it" }
        coEvery { storageManager.getCustomStorageSongFiles() } returns ids.map { file("F/$it.mp3") }
        coEvery { dao.getSongFilenames() } returns ids.map { SongFilenameRow(mediaId = it, filename = "F/$it.mp3") }
        coEvery { dao.getOfflineSongs() } returns listOf()
        coEvery { dao.getSongsByIds(any()) } answers { firstArg<List<String>>().map { songEntity(it) } }
        assertEquals(1201, repository.syncDownloadedSongs())
        coVerify(exactly = 3) { dao.getSongsByIds(any()) }
    }

    @Test
    fun aFileWithoutASongOnTheServerIsLeftAlone() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("Rock/01.mp3"), file("Other/99.mp3"))
        coEvery { dao.getSongFilenames() } returns cached("s1" to "Rock/01.mp3")
        coEvery { dao.getOfflineSongs() } returns listOf()
        coEvery { api.getSongs(any(), any(), any(), any(), any()) } returnsMany listOf(page("Jazz/02.mp3"), page())
        coEvery { dao.getSongsByIds(listOf("s1")) } returns listOf(songEntity("s1"))
        assertEquals(1, repository.syncDownloadedSongs())
        coVerify(exactly = 1) { dao.addDownloadedSongsIgnoreOnConflict(match { it.size == 1 }) }
    }

    @Test
    fun theNamesOfFilesIgnoreTheCaseAndTheSlashesAtTheEnds() = runTest {
        coEvery { storageManager.getCustomStorageSongFiles() } returns listOf(file("/rock/01.mp3"), file("Jazz\\02.mp3"))
        coEvery { dao.getSongFilenames() } returns cached("s1" to "Rock/01.mp3", "s2" to "Jazz/02.mp3")
        coEvery { dao.getOfflineSongs() } returns listOf()
        coEvery { dao.getSongsByIds(any()) } returns listOf(songEntity("s1"), songEntity("s2"))
        assertEquals(2, repository.syncDownloadedSongs())
    }
}
