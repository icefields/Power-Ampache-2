package luci.sixsixsix.powerampache2.data

import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.PlaylistsResponse
import luci.sixsixsix.powerampache2.data.remote.dto.SongsResponse
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class PlaylistsRepositorySyncTest {
    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val playlistsDb = mockk<PlaylistsDbDataSource>()
    private val gson = Gson()
    private lateinit var repository: PlaylistsRepositoryImpl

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
        repository = PlaylistsRepositoryImpl(
            playlistsDbDataSource = playlistsDb,
            playlistsOfflineDataSource = mockk<PlaylistsOfflineDataSource>(relaxed = true),
            playlistsRemoteDataSource = mockk<PlaylistsRemoteDataSource>(relaxed = true),
            api = api, db = db, errorHandler = mockk<ErrorHandler>(relaxed = true),
            configProvider = mockk<ConfigProvider>(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
    }

    private fun playlist(id: String) = mockk<Playlist>(relaxed = true) { every { this@mockk.id } returns id }

    /** an answer of the server with songs of the given ids */
    private fun songs(vararg ids: String): SongsResponse {
        val songs = ids.joinToString(",") {
            """{"id": "$it", "title": "Song $it", "album": {"id": "1", "name": "A"}, "artist": {"id": "2", "name": "B"}}"""
        }
        return gson.fromJson("""{"song": [$songs]}""", SongsResponse::class.java)
    }

    @Test
    fun everySongOfEveryPlaylistIsReadAndKept() = runTest {
        coEvery { playlistsDb.getPlaylists(any()) } returns listOf(playlist("p1"), playlist("p2"))
        coEvery { api.getSongsFromPlaylist("token1", 0, 0, "p1", any()) } returns songs("s1", "s2")
        coEvery { api.getSongsFromPlaylist("token1", 0, 0, "p2", any()) } returns songs("s3")
        assertEquals(2, repository.syncPlaylists())
        // the former songs of a playlist are replaced by all the songs of the server
        coVerify(exactly = 1) { dao.clearPlaylistSongs("p1") }
        coVerify(exactly = 1) { dao.clearPlaylistSongs("p2") }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(match { it.size == 2 && it.map { e -> e.songId } == listOf("s1", "s2") }) }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(match { it.size == 1 && it.first().songId == "s3" }) }
    }

    @Test
    fun aPlaylistWithoutSongsOnTheServerIsEmptied() = runTest {
        coEvery { playlistsDb.getPlaylists(any()) } returns listOf(playlist("p1"))
        coEvery { api.getSongsFromPlaylist("token1", 0, 0, "p1", any()) } returns songs()
        assertEquals(1, repository.syncPlaylists())
        coVerify(exactly = 1) { dao.clearPlaylistSongs("p1") }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(match { it.isEmpty() }) }
    }

    @Test
    fun aRefusedAnswerForTheSongsIsNotSwallowed() = runTest {
        coEvery { playlistsDb.getPlaylists(any()) } returns listOf(playlist("p1"))
        coEvery { api.getSongsFromPlaylist("token1", 0, 0, "p1", any()) } returns
            gson.fromJson("""{"error": {"errorAction": "playlist_songs", "errorCode": "4701", "errorMessage": "Invalid Login", "errorType": "account"}}""", SongsResponse::class.java)
        val failed = runCatching { repository.syncPlaylists() }
        assertEquals(true, failed.isFailure)
        coVerify(exactly = 0) { dao.clearPlaylistSongs(any()) }
    }
}
