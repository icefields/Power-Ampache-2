package luci.sixsixsix.powerampache2.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.datasource.AlbumsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.AlbumsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.AlbumsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.plugin.info.InfoPluginDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Album
import luci.sixsixsix.powerampache2.domain.models.AlbumSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AlbumsRepositorySyncTest {
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val remote = mockk<AlbumsRemoteDataSource>()
    private val albumsDb = mockk<AlbumsDbDataSource>(relaxed = true)
    private lateinit var repository: AlbumsRepositoryImpl

    /** the values the application has no default for */
    private fun config() = Pa2Config(
        queueResetOnNewSession = true,
        dogmazicDemoUser = "demo",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = true,
        dogmazicDemoToken = "token",
        dogmazicDemoUrl = "https://demo.example.com",
        playlistsUserFetch = false,
        smartlistsUserFetch = false,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false
    )

    @Before
    fun setup() {
        every { db.dao } returns dao
        Constants.config = config()
        repository = AlbumsRepositoryImpl(
            albumsDb, mockk<AlbumsOfflineDataSource>(relaxed = true), remote,
            mockk<InfoPluginDataSource>(relaxed = true), mockk<MainNetwork>(relaxed = true), db, mockk<ErrorHandler>(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
    }

    private fun albums(count: Int, firstNumber: Int = 0): List<Album> =
        // real albums with distinct ids: the reading stops when a page starts with the album the last page started with
        (firstNumber until firstNumber + count).map { Album(id = "al-$it") }

    @Test
    fun theAlbumsAreReadPageAfterPageUntilAShortPage() = runTest {
        coEvery { remote.getAlbums(any(), any(), any(), any(), any(), any()) } returnsMany listOf(
            albums(SYNC_COLLECTIONS_PAGE_SIZE), albums(SYNC_COLLECTIONS_PAGE_SIZE, 500), albums(7, 1000)
        )
        assertEquals(1007, repository.syncAlbums())
        coVerify(exactly = 1) { remote.getAlbums("token1", "", 0, SYNC_COLLECTIONS_PAGE_SIZE, AlbumSortOrder.NAME, SortOrder.ASC) }
        coVerify(exactly = 1) { remote.getAlbums("token1", "", 500, SYNC_COLLECTIONS_PAGE_SIZE, AlbumSortOrder.NAME, SortOrder.ASC) }
        coVerify(exactly = 1) { remote.getAlbums("token1", "", 1000, SYNC_COLLECTIONS_PAGE_SIZE, AlbumSortOrder.NAME, SortOrder.ASC) }
        coVerify(exactly = 3) { albumsDb.saveAlbumsToDb(any(), any(), any()) }
    }

    @Test
    fun aServerThatGivesTheSamePageAgainDoesNotReadForever() = runTest {
        val samePage = albums(SYNC_COLLECTIONS_PAGE_SIZE)
        coEvery { remote.getAlbums(any(), any(), any(), any(), any(), any()) } returnsMany listOf(samePage, samePage, samePage)
        assertEquals(SYNC_COLLECTIONS_PAGE_SIZE, repository.syncAlbums())
        // the page given again is neither counted nor saved again
        coVerify(exactly = 2) { remote.getAlbums(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { albumsDb.saveAlbumsToDb(any(), any(), any()) }
    }

    @Test
    fun anEmptyAnswerReadsNothing() = runTest {
        coEvery { remote.getAlbums(any(), any(), any(), any(), any(), any()) } returns listOf()
        assertEquals(0, repository.syncAlbums())
        coVerify(exactly = 1) { remote.getAlbums(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { albumsDb.saveAlbumsToDb(any(), any(), any()) }
    }
}
