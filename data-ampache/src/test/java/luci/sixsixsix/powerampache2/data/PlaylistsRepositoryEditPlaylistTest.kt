package luci.sixsixsix.powerampache2.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.ErrorDto
import luci.sixsixsix.powerampache2.data.remote.dto.PlaylistDto
import luci.sixsixsix.powerampache2.data.remote.dto.SuccessResponse
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regression suite for the playlist edit encoding against Ampache's
 * playlist_edit semantics: the API writes (song, track) pairs POSITIONALLY
 * and never removes songs, so songs that leave the playlist must be removed
 * explicitly by song id before the positional write of the new order. The
 * old playlist content is read from the local cache the repository maintains.
 */
class PlaylistsRepositoryEditPlaylistTest {

    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private lateinit var repository: PlaylistsRepositoryImpl

    @Before
    fun stubSession() {
        every { db.dao } returns dao
        // constructed after db.dao is stubbed: BaseAmpacheRepository reads it in init
        repository = PlaylistsRepositoryImpl(
            playlistsDbDataSource = mockk<PlaylistsDbDataSource>(relaxed = true),
            playlistsOfflineDataSource = mockk<PlaylistsOfflineDataSource>(relaxed = true),
            playlistsRemoteDataSource = mockk<PlaylistsRemoteDataSource>(relaxed = true),
            api = api,
            db = db,
            errorHandler = errorHandler,
            configProvider = mockk<ConfigProvider>(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        // by default the server-reported count does not exceed the local read,
        // so the incomplete-cache guard stays off (the healthy path)
        coEvery { api.getPlaylist(any(), any()) } returns playlistDto(itemCount = 0)
    }

    private fun cachedPlaylist(vararg songIds: String) {
        coEvery { dao.getSongsFromPlaylist(multiUserId = any(), playlistId = "p1") } returns
            songIds.map { id -> mockk<SongEntity> { every { mediaId } returns id } }
    }

    private fun songs(vararg ids: String) =
        ids.map { id -> mockk<Song>(relaxed = true) { every { mediaId } returns id } }

    private fun stubRemovalSuccess() {
        coEvery { api.removeSongFromPlaylist(any(), any(), any()) } returns SuccessResponse(success = "ok")
    }

    private fun stubEditSuccess() {
        coEvery { api.editPlaylist(any(), any(), any(), any(), any(), any()) } returns
            SuccessResponse(success = "ok")
    }

    private fun playlistDto(itemCount: Int) = PlaylistDto(
        id = "p1", name = "Roadburn setlist", owner = "admin", items = JsonPrimitive(itemCount)
    )

    private suspend fun edit(items: List<Song>) =
        repository.editPlaylist(
            playlistId = "p1",
            playlistName = "Roadburn setlist",
            items = items,
            owner = "admin",
            tracks = null,
            playlistType = PlaylistType.private
        ).toList()

    @Test
    fun bulkDeleteRemovesTheDeletedSongsByIdBeforeWritingTheNewOrder() = runTest {
        cachedPlaylist("s1", "s2", "s3", "s4", "s5")
        stubRemovalSuccess()
        stubEditSuccess()

        val results = edit(songs("s1", "s2", "s5"))

        // s3 and s4 left the playlist: each removed by song id
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s3") }
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s4") }
        coVerify(exactly = 2) { api.removeSongFromPlaylist(any(), any(), any()) }
        // the surviving order is written positionally over the shrunken playlist
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", null, "s1,s2,s5", "1,2,3", "Roadburn setlist") }
        assertTrue(results.any { it is Resource.Success })
    }

    @Test
    fun deletingAllSongsRemovesEverySongAndNeedsNoEditCall() = runTest {
        cachedPlaylist("s1", "s2", "s3")
        stubRemovalSuccess()
        stubEditSuccess()

        val results = edit(emptyList())

        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s1") }
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s2") }
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s3") }
        // the playlist is empty after the removals: nothing is left to write, and an edit
        // call without (song, track) pairs is refused by current Ampache versions
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
        // the emptied playlist is a successful edit: the local cache follows the server
        coVerify(exactly = 1) { dao.clearPlaylistSongs("p1") }
        assertTrue(results.any { it is Resource.Success })
    }

    @Test
    fun aPureReorderIssuesNoRemovals() = runTest {
        cachedPlaylist("s1", "s2", "s3")
        stubEditSuccess()

        edit(songs("s3", "s1", "s2"))

        coVerify(exactly = 0) { api.removeSongFromPlaylist(any(), any(), any()) }
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", null, "s3,s1,s2", "1,2,3", "Roadburn setlist") }
    }

    @Test
    fun aSongKeptOnceOutOfTwoCopiesLosesExactlyOneCopy() = runTest {
        cachedPlaylist("s1", "s1", "s2")
        stubRemovalSuccess()
        stubEditSuccess()

        edit(songs("s1", "s2"))

        // multiset semantics: one of the two s1 copies is removed, not zero, not two
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s1") }
        coVerify(exactly = 0) { api.removeSongFromPlaylist("token1", "p1", "s2") }
    }

    @Test
    fun anUnchangedListRemovesNothingAndRewritesTheSameOrder() = runTest {
        cachedPlaylist("s1", "s2")
        stubEditSuccess()

        edit(songs("s1", "s2"))

        coVerify(exactly = 0) { api.removeSongFromPlaylist(any(), any(), any()) }
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", null, "s1,s2", "1,2", "Roadburn setlist") }
    }

    @Test
    fun aFailedRemovalStopsBeforeTheOrderWrite() = runTest {
        cachedPlaylist("s1", "s2", "s3")
        coEvery { api.removeSongFromPlaylist(any(), any(), any()) } returns
            mockk<SuccessResponse> { every { error } returns mockk<ErrorDto>(relaxed = true) }

        val results = edit(songs("s1", "s2"))

        // the failure aborts the flow: the positional write must never run
        // against a playlist that still contains the songs it would duplicate
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s3") }
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
        assertTrue("no success may be reported for a partially applied edit", results.none { it is Resource.Success })
    }

    @Test
    fun anIncompleteLocalReadComputesRemovalsFromTheServerList() = runTest {
        // the local read holds only 2 of the 5 server entries (the rest are not
        // song-cached yet): removals must come from the true server list
        cachedPlaylist("s1", "s2")
        coEvery { api.getPlaylist(any(), any()) } returns playlistDto(itemCount = 5)
        coEvery { api.getSongsFromPlaylist(any(), any(), any(), any(), any()) } returns
            ModelFixtures.songsResponse("s1", "s2", "s3", "s4", "s5")
        stubRemovalSuccess()
        stubEditSuccess()

        edit(songs("s1", "s2"))

        // s3, s4 and s5 left the playlist: each removed by id, computed from the server list
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s3") }
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s4") }
        coVerify(exactly = 1) { api.removeSongFromPlaylist("token1", "p1", "s5") }
        coVerify(exactly = 3) { api.removeSongFromPlaylist(any(), any(), any()) }
        coVerify(exactly = 1) { api.editPlaylist("token1", "p1", null, "s1,s2", "1,2", "Roadburn setlist") }
    }

    @Test
    fun onSuccessTheLocalCacheIsReplacedWithTheNewList() = runTest {
        cachedPlaylist("s1", "s2", "s3")
        stubRemovalSuccess()
        stubEditSuccess()

        edit(songs("s1", "s3"))

        coVerify(exactly = 1) { dao.clearPlaylistSongs("p1") }
        coVerify(exactly = 1) { dao.insertPlaylistSongs(any()) }
    }
}
