package luci.sixsixsix.powerampache2.data

import com.google.gson.JsonPrimitive
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.SessionEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.PlaylistDto
import luci.sixsixsix.powerampache2.data.remote.dto.SuccessResponse
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

/**
 * Regression suite for the single-song playlist add: playlist_add_song is not
 * implemented by every Ampache-compatible backend (it fails at the HTTP
 * layer and used to surface as "server offline" on every attempt). The add
 * must fall back to the positional playlist edit the multi-song add uses.
 */
class PlaylistsRepositoryAddSongTest {

    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val dbDataSource = mockk<PlaylistsDbDataSource>()
    private val repository = PlaylistsRepositoryImpl(
        playlistsDbDataSource = dbDataSource,
        playlistsOfflineDataSource = mockk<PlaylistsOfflineDataSource>(relaxed = true),
        playlistsRemoteDataSource = mockk<PlaylistsRemoteDataSource>(relaxed = true),
        api = api,
        db = db,
        errorHandler = mockk<ErrorHandler>(relaxed = true),
        configProvider = mockk<ConfigProvider>(relaxed = true)
    )

    @Before
    fun stubSession() {
        every { db.dao } returns dao
        coEvery { dao.getSession() } returns mockk<SessionEntity> { every { auth } returns "token1" }
        coEvery { dao.getCredentials() } returns mockk<CredentialsEntity> {
            every { username } returns "tester"
            every { serverUrl } returns "https://ampache.example.com"
        }
    }

    private fun songEntity(id: String) = mockk<SongEntity>(relaxed = true) { every { mediaId } returns id }
    private fun song(id: String) = mockk<Song>(relaxed = true) { every { mediaId } returns id }
    private fun playlistDto(itemCount: Int) = PlaylistDto(
        id = "p1", name = "Roadburn setlist", owner = "admin", items = JsonPrimitive(itemCount)
    )

    private suspend fun addSong() = repository.addSongToPlaylist(playlistId = "p1", songId = "s9").toList()

    @Test
    fun theDirectActionAddsTheSongWithoutTheEdit() = runTest {
        coEvery { api.addSongToPlaylist(any(), any(), any(), any()) } returns SuccessResponse(success = "ok")
        coEvery { dao.getSongById("s9") } returns songEntity("s9")

        val results = addSong()

        assertTrue(results.any { it is Resource.Success })
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(any()) }
    }

    @Test
    fun fallsBackToThePositionalEditWhenTheBackendLacksTheAction() = runTest {
        coEvery { api.addSongToPlaylist(any(), any(), any(), any()) } throws mockk<HttpException>()
        coEvery { dao.getSongById("s9") } returns songEntity("s9")
        coEvery { dbDataSource.getSongsFromPlaylist(any()) } returns listOf(song("s1"), song("s2"))
        // first fetch (before the edit) reports 2 items, the verification fetch 3
        coEvery { api.getPlaylist(any(), any()) } returnsMany listOf(playlistDto(2), playlistDto(3))
        coEvery { api.editPlaylist(any(), any(), any(), any(), any(), any()) } returns SuccessResponse(success = "ok")

        val results = addSong()

        assertTrue(results.any { it is Resource.Success })
        // existing songs plus the new one, written as one full positional list
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", "admin", "s1,s2,s9", "1,2,3", null) }
        coVerify(exactly = 1) { dao.clearPlaylistSongs("p1") }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(any()) }
    }

    @Test
    fun aSongAlreadyInThePlaylistIsNotAddedTwice() = runTest {
        coEvery { api.addSongToPlaylist(any(), any(), any(), any()) } throws mockk<HttpException>()
        coEvery { dao.getSongById("s9") } returns songEntity("s9")
        coEvery { dbDataSource.getSongsFromPlaylist(any()) } returns listOf(song("s1"), song("s9"))
        coEvery { api.getPlaylist(any(), any()) } returns playlistDto(2)

        val results = addSong()

        // duplicate: no edit is issued at all, matching check=1 semantics
        assertTrue(results.any { it is Resource.Success })
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun anIncompleteCacheIsRebuiltFromTheServerBeforeTheEdit() = runTest {
        coEvery { api.addSongToPlaylist(any(), any(), any(), any()) } throws mockk<HttpException>()
        coEvery { dao.getSongById("s9") } returns songEntity("s9")
        // the cache holds fewer songs than the playlist reports (the legacy
        // cache dropped repeated entries): the full list must come from the server
        coEvery { dbDataSource.getSongsFromPlaylist(any()) } returns listOf(song("s1"), song("s2"))
        coEvery { api.getSongsFromPlaylist(any(), any(), any(), any(), any()) } returns
            mockk<luci.sixsixsix.powerampache2.data.remote.dto.SongsResponse>(relaxed = true) {
                every { songs } returns listOf(
                    songDto("s1"), songDto("s2"), songDto("s3"), songDto("s4"), songDto("s5")
                )
                every { error } returns null
            }
        coEvery { api.getPlaylist(any(), any()) } returnsMany listOf(playlistDto(5), playlistDto(6))
        coEvery { api.editPlaylist(any(), any(), any(), any(), any(), any()) } returns SuccessResponse(success = "ok")

        val results = addSong()

        assertTrue(results.any { it is Resource.Success })
        // the positional write must cover the FULL server-side list plus the new song
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", "admin", "s1,s2,s3,s4,s5,s9", "1,2,3,4,5,6", null) }
    }

    private fun songDto(id: String) =
        mockk<luci.sixsixsix.powerampache2.data.remote.dto.SongDto>(relaxed = true) { every { id } returns id }

    @Test
    fun aSongMissingFromTheLocalCacheFailsHonestly() = runTest {
        coEvery { api.addSongToPlaylist(any(), any(), any(), any()) } throws mockk<HttpException>()
        coEvery { dao.getSongById("s9") } returns null

        val results = addSong()

        assertTrue("no success may be reported when the song cannot be resolved",
            results.none { it is Resource.Success })
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
    }
}
