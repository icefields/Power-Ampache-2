package luci.sixsixsix.powerampache2.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.data.common.Constants.NETWORK_REQUEST_LIMIT_ARTISTS
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.datasource.AlbumsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.ArtistsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.ArtistsOfflineModeDataSource
import luci.sixsixsix.powerampache2.domain.datasource.ArtistsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.plugin.info.InfoPluginDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Artist
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ArtistsRepositorySyncTest {
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val remote = mockk<ArtistsRemoteDataSource>()
    private val artistsDb = mockk<ArtistsDbDataSource>(relaxed = true)
    private val albumsDb = mockk<AlbumsDbDataSource>(relaxed = true)
    private lateinit var repository: ArtistsRepositoryImpl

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
        repository = ArtistsRepositoryImpl(
            remote, artistsDb, albumsDb, mockk<SongsDbDataSource>(relaxed = true),
            mockk<ArtistsOfflineModeDataSource>(relaxed = true), mockk<SongsOfflineDataSource>(relaxed = true),
            mockk<InfoPluginDataSource>(relaxed = true), mockk<MainNetwork>(relaxed = true), db, mockk<ErrorHandler>(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
    }

    private fun artists(count: Int, firstNumber: Int = 0): List<Artist> =
        // real artists with distinct ids: the reading stops when a page starts with the artist the last page started with
        (firstNumber until firstNumber + count).map { Artist(id = "ar-$it", name = "Artist $it") }

    @Test
    fun theArtistsAreReadPageAfterPageUntilAShortPage() = runTest {
        coEvery { remote.getArtists(any(), any(), any(), any(), any()) } returnsMany listOf(
            artists(NETWORK_REQUEST_LIMIT_ARTISTS), artists(30, 30), artists(5, 60)
        )
        assertEquals(65, repository.syncArtists())
        coVerify(exactly = 1) { remote.getArtists("token1", "", 0, any(), any()) }
        coVerify(exactly = 1) { remote.getArtists("token1", "", 30, any(), any()) }
        coVerify(exactly = 1) { remote.getArtists("token1", "", 60, any(), any()) }
        coVerify(exactly = 3) { artistsDb.saveArtistsToDb(any(), any(), any()) }
    }

    @Test
    fun aServerThatGivesTheSamePageAgainDoesNotReadForever() = runTest {
        val samePage = artists(NETWORK_REQUEST_LIMIT_ARTISTS)
        coEvery { remote.getArtists(any(), any(), any(), any(), any()) } returnsMany listOf(samePage, samePage, samePage)
        assertEquals(30, repository.syncArtists())
        // the page given again is neither counted nor saved again
        coVerify(exactly = 2) { remote.getArtists(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { artistsDb.saveArtistsToDb(any(), any(), any()) }
    }

    @Test
    fun anEmptyAnswerReadsNothing() = runTest {
        coEvery { remote.getArtists(any(), any(), any(), any(), any()) } returns listOf()
        assertEquals(0, repository.syncArtists())
        coVerify(exactly = 0) { artistsDb.saveArtistsToDb(any(), any(), any()) }
    }
}
