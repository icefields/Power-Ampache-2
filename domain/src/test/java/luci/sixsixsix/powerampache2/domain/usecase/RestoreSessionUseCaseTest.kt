package luci.sixsixsix.powerampache2.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.models.Session
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class RestoreSessionUseCaseTest {

    private val repository = mockk<MusicRepository>()

    @Test
    fun invokePutsTheSessionBackThroughTheRepository() = runTest {
        val session = session("token1")
        coEvery { repository.restoreSession(session) } returns true

        val putBack = RestoreSessionUseCase(repository)(session)

        assertTrue(putBack)
        coVerify(exactly = 1) { repository.restoreSession(session) }
    }

    @Test
    fun theAnswerOfTheRepositoryIsGivenAsItIs() = runTest {
        val session = session("token1")
        coEvery { repository.restoreSession(session) } returns false

        assertFalse(RestoreSessionUseCase(repository)(session))
    }

    private fun session(auth: String) = Session(
        add = LocalDateTime.MIN, albums = 0, api = "", artists = 0, auth = auth, catalogs = 0,
        clean = LocalDateTime.MIN, genres = 0, labels = 0, licenses = 0, liveStreams = 0,
        playlists = 0, playlistsSearches = 0, podcastEpisodes = 0, podcasts = 0, searches = 0,
        sessionExpire = LocalDateTime.MAX, shares = 0, songs = 0, update = LocalDateTime.MIN,
        users = 0, videos = 0
    )
}
