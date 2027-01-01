package luci.sixsixsix.powerampache2.data

import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.SongsResponse
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.datasource.DbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.WorkerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * The list of the liked songs: the songs already saved are shown at once, then the answer of the
 * server replaces them in the same order, so the list never changes place.
 */
class SongsRepositoryFlaggedTest {

    private val dao = mockk<MusicDao>(relaxed = true)
    private val api = mockk<MainNetwork>()
    private val db = mockk<MusicDatabase>()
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
            api, db, mockk<ErrorHandler>(relaxed = true), mockk(relaxed = true), mockk<WorkerHelper>(relaxed = true),
            mockk<DbDataSource>(relaxed = true), mockk<SongsOfflineDataSource>(relaxed = true),
            mockk<SongsDbDataSource>(relaxed = true), mockk<SongsRemoteDataSource>(relaxed = true),
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Job()),
            mockk(relaxed = true), mockk(relaxed = true)
        )
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        coEvery { dao.getDownloadedSong(any(), any(), any()) } returns null
        coEvery { dao.insertSongs(any()) } returns Unit
    }

    private fun saved(id: String, title: String = id) = ModelFixtures.songEntity(id).copy(title = title, flag = 1)

    /** an answer of the server with liked songs, in the order the server gives them */
    private fun answer(vararg ids: String): SongsResponse {
        val songs = ids.joinToString(",") {
            """{"id": "$it", "title": "$it", "flag": true, "filename": "$it", "album": {"id": "1", "name": "A"}, "artist": {"id": "2", "name": "B"}}"""
        }
        return gson.fromJson("""{"song": [$songs]}""", SongsResponse::class.java)
    }

    @Test
    fun theLikedSongsAlreadySavedAreShownBeforeTheServerIsAsked() = runTest {
        coEvery { dao.getFlaggedSongs() } returns listOf(saved("a"))
        coEvery { api.getSongsStats("token1", any(), any(), any(), any(), any()) } returns answer("a")
        val first = repository.getFlaggedSongs().toList().first { it is Resource.Success<List<Song>> } as Resource.Success<List<Song>>
        assertEquals(listOf("a"), first.data?.map { it.mediaId })
        // it is the saved list, not the answer of the server
        assertNull(first.networkData)
    }

    @Test
    fun theSavedListAndTheAnswerOfTheServerFollowTheSameOrder() = runTest {
        // saved in the order zeta, alpha; the server answers in the order zeta, alpha as well
        coEvery { dao.getFlaggedSongs() } returns listOf(saved("zeta"), saved("alpha"))
        coEvery { api.getSongsStats("token1", any(), any(), any(), any(), any()) } returns answer("zeta", "alpha")
        val lists = repository.getFlaggedSongs().toList().filterIsInstance<Resource.Success<List<Song>>>()
            .map { result -> result.data?.map { it.mediaId } }
        assertEquals(listOf(listOf("alpha", "zeta"), listOf("alpha", "zeta")), lists)
    }

    @Test
    fun theAnswerOfTheServerIsSavedAndReplacesTheSavedList() = runTest {
        // before the answer: "a" is saved; the server knows "a" and "b"
        coEvery { dao.getFlaggedSongs() } returns listOf(saved("a"))
        coEvery { api.getSongsStats("token1", any(), any(), any(), any(), any()) } returns answer("b", "a")
        val lists = repository.getFlaggedSongs().toList().filterIsInstance<Resource.Success<List<Song>>>()
            .map { result -> result.data?.map { it.mediaId } }
        assertEquals(listOf(listOf("a"), listOf("a", "b")), lists)
        // the answer is saved as before
        coVerify(exactly = 1) { dao.insertSongs(any()) }
    }

    @Test
    fun anAnswerWithoutSongsKeepsTheSavedList() = runTest {
        coEvery { dao.getFlaggedSongs() } returns listOf(saved("a"))
        // an answer of the server without songs: the reading ends in error and saves nothing
        coEvery { api.getSongsStats("token1", any(), any(), any(), any(), any()) } returns
            gson.fromJson("""{}""", SongsResponse::class.java)
        val lists = repository.getFlaggedSongs().toList().filterIsInstance<Resource.Success<List<Song>>>()
            .map { result -> result.data?.map { it.mediaId } }
        assertEquals(listOf(listOf("a")), lists)
        coVerify(exactly = 0) { dao.insertSongs(any()) }
    }
}
