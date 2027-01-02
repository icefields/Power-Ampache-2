package luci.sixsixsix.powerampache2.data

import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.entities.SessionEntity
import luci.sixsixsix.powerampache2.data.local.entities.toSession
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.mappers.DateMapper
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * A re-login that cannot reach the server puts the last session back, so the app stays in its
 * account and the home loads from the cache. The row is written only when it is missing and a login
 * is still saved: a logout, which forgets the login first, is never undone.
 */
class MusicRepositoryRestoreSessionTest {

    private val dao = mockk<MusicDao>(relaxed = true)
    private lateinit var repository: MusicRepositoryImpl

    @Before
    fun setup() {
        val db = mockk<MusicDatabase>()
        every { db.dao } returns dao
        repository = MusicRepositoryImpl(
            api = mockk<MainNetwork>(relaxed = true),
            dateMapper = mockk<DateMapper>(relaxed = true),
            db = db,
            errorHandler = mockk<ErrorHandler>(relaxed = true),
            configProvider = mockk<ConfigProvider>(relaxed = true),
            applicationCoroutineScope = CoroutineScope(Job())
        )
        // setSession reads the configuration (the check of the catalog clean date)
        Constants.config = Pa2Config(
            queueResetOnNewSession = false, dogmazicDemoUser = "", forceLoginDialogsOnAllVersions = false,
            enableTokenLogin = false, dogmazicDemoToken = "", dogmazicDemoUrl = "",
            playlistsUserFetch = true, smartlistsUserFetch = true, playlistsAdminFetch = false,
            smartlistsAdminFetch = false, playlistsServerAllFetch = false, useIncrementalLimitForAlbums = false
        )
    }

    @Test
    fun aMissingSessionIsPutBackForASavedLogin() = runTest {
        val written = slot<SessionEntity>()
        coEvery { dao.getSession() } returns null
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        coEvery { dao.updateSession(capture(written)) } just Runs

        val putBack = repository.restoreSession(ModelFixtures.session("token1").toSession())

        assertTrue(putBack)
        coVerify(exactly = 1) { dao.updateSession(any()) }
        assertEquals("token1", written.captured.auth)
    }

    @Test
    fun nothingIsPutBackWhenNoLoginIsSaved() = runTest {
        coEvery { dao.getSession() } returns null
        coEvery { dao.getCredentials() } returns null

        val putBack = repository.restoreSession(ModelFixtures.session("token1").toSession())

        assertFalse(putBack)
        coVerify(exactly = 0) { dao.updateSession(any()) }
    }

    /** after a logout the automatic re-login saves a blank login: that is no login to restore a session for */
    @Test
    fun nothingIsPutBackForABlankLogin() = runTest {
        coEvery { dao.getSession() } returns null
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials().copy(username = "", authToken = "")

        val putBack = repository.restoreSession(ModelFixtures.session("token1").toSession())

        assertFalse(putBack)
        coVerify(exactly = 0) { dao.updateSession(any()) }
    }

    @Test
    fun aSessionIsPutBackForALoginWithATokenOnly() = runTest {
        coEvery { dao.getSession() } returns null
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials().copy(username = "", authToken = "key1")
        coEvery { dao.updateSession(any()) } just Runs

        assertTrue(repository.restoreSession(ModelFixtures.session("token1").toSession()))
        coVerify(exactly = 1) { dao.updateSession(any()) }
    }

    @Test
    fun aSessionThatExistsIsLeftAlone() = runTest {
        coEvery { dao.getSession() } returns ModelFixtures.session("newer")
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()

        val putBack = repository.restoreSession(ModelFixtures.session("older").toSession())

        assertFalse(putBack)
        coVerify(exactly = 0) { dao.updateSession(any()) }
    }
}
