package luci.sixsixsix.powerampache2.data

import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.PlaylistDto
import luci.sixsixsix.powerampache2.data.remote.dto.SuccessResponse
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.PlaylistsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PlaylistsRepositoryCreatePlaylistTest {
    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private lateinit var repository: PlaylistsRepositoryImpl
    private val gson = Gson()

    @Before
    fun setup() {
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
        coEvery { api.getPlaylist(any(), any()) } returns PlaylistDto(id = "p9", name = "Doom")
    }

    private fun songs(vararg ids: String) =
        ids.map { id -> mockk<Song>(relaxed = true) { every { mediaId } returns id } }

    /** the answer of a server that refuses the creation: an error object, no playlist */
    private fun refused() = gson.fromJson(
        """{"error": {"errorAction": "playlist_create", "errorCode": "4701", "errorMessage": "Access Denied", "errorType": "account"}}""",
        PlaylistDto::class.java
    )

    @Test
    fun aCreatedPlaylistIsFilledWithTheSongsAndKept() = runTest {
        coEvery { api.createNewPlaylist(any(), any(), any()) } returns PlaylistDto(id = "p9", name = "Doom")
        coEvery { api.editPlaylist(any(), any(), any(), any(), any(), any()) } returns SuccessResponse(success = "ok")
        val results = repository.createNewPlaylistAddSongs("Doom", PlaylistType.public, songs("s1", "s2")).toList()
        // the songs go into the playlist the server just made, known by its id
        coVerify(exactly = 1) { api.editPlaylist(any(), "p9", any(), any(), any(), any()) }
        assertTrue(results.any { it is Resource.Success })
        assertFalse(results.any { it is Resource.Error })
    }

    @Test
    fun aRefusedCreationIsReportedAndNoPlaylistIsUsed() = runTest {
        coEvery { api.createNewPlaylist(any(), any(), any()) } returns refused()
        val results = repository.createNewPlaylistAddSongs("Doom", PlaylistType.public, songs("s1")).toList()
        // nothing is built from the answer: no edit, no song added one by one, no success
        coVerify(exactly = 0) { api.editPlaylist(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { api.addSongToPlaylist(any(), any(), any()) }
        assertFalse(results.any { it is Resource.Success })
        coVerify(exactly = 1) {
            errorHandler("createNewPlaylistAddSongs()", any<MusicException>(), any<FlowCollector<Resource<Playlist>>>())
        }
    }

    @Test
    fun theRefusalCarriesTheMessageOfTheServer() = runTest {
        coEvery { api.createNewPlaylist(any(), any(), any()) } returns refused()
        var reported: MusicException? = null
        coEvery { errorHandler(any(), any<MusicException>(), any<FlowCollector<Resource<Playlist>>>()) } coAnswers {
            reported = secondArg(); null
        }
        repository.createNewPlaylistAddSongs("Doom", PlaylistType.public, songs("s1")).toList()
        assertEquals("Access Denied", reported?.musicError?.errorMessage)
    }
}
