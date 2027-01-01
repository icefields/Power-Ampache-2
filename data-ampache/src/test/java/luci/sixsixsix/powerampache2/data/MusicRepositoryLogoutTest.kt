package luci.sixsixsix.powerampache2.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.utils.ConfigProvider
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.mappers.DateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The logout: the cache is cleared while the login of the account is still known (two clearing
 * steps of the playlists look for that login), then the login and the session are forgotten.
 */
class MusicRepositoryLogoutTest {

    private val dao = mockk<MusicDao>(relaxed = true)
    private lateinit var repository: MusicRepositoryImpl

    /** the state of the login of the account at each step of the logout */
    private val loginAtEachStep = mutableListOf<String?>()

    @Before
    fun setup() {
        val db = mockk<MusicDatabase>()
        every { db.dao } returns dao
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        coEvery { dao.clearCachedData() } answers {
            loginAtEachStep += "cache cleared while the login is ${if (dao.getCredentials() == null) "forgotten" else "known"}"
        }
        coEvery { dao.clearUser() } returns Unit
        coEvery { dao.clearCredentials() } answers {
            loginAtEachStep += "login forgotten"
            coEvery { dao.getCredentials() } returns null
        }
        coEvery { dao.clearSession() } returns Unit
        repository = MusicRepositoryImpl(
            api = mockk<MainNetwork>(relaxed = true),
            dateMapper = mockk<DateMapper>(relaxed = true),
            db = db,
            errorHandler = mockk<ErrorHandler>(relaxed = true),
            configProvider = mockk<ConfigProvider>(relaxed = true),
            applicationCoroutineScope = CoroutineScope(Job())
        )
    }

    @Test
    fun theCacheIsClearedWhileTheLoginIsStillKnown() = runTest {
        repository.logout().toList()
        assertEquals(
            listOf("cache cleared while the login is known", "login forgotten"),
            loginAtEachStep
        )
    }

    @Test
    fun theLogoutEndsWellAndClearsTheCacheOnce() = runTest {
        val results = repository.logout().toList()
        assertTrue(results.last() is Resource.Success)
        coVerify(exactly = 1) { dao.clearCachedData() }
        coVerify(exactly = 1) { dao.clearCredentials() }
        coVerify(exactly = 1) { dao.clearSession() }
    }
}
