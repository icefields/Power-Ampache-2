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

    /** the steps of the logout, in the order the application makes them */
    private val steps = mutableListOf<String>()

    @Before
    fun setup() {
        val db = mockk<MusicDatabase>()
        every { db.dao } returns dao
        coEvery { dao.clearCachedData() } answers { steps += "cache cleared" }
        coEvery { dao.clearUser() } answers { steps += "user cleared" }
        coEvery { dao.clearCredentials() } answers { steps += "login forgotten" }
        coEvery { dao.clearSession() } answers { steps += "session forgotten" }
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
    fun theCacheIsClearedBeforeTheLoginIsForgotten() = runTest {
        repository.logout().toList()
        assertEquals(
            listOf("cache cleared", "user cleared", "login forgotten", "session forgotten"),
            steps
        )
    }

    @Test
    fun theLogoutEndsWellAndClearsTheCacheOnce() = runTest {
        val results = repository.logout().toList()
        // one success, then the end of the loading
        assertEquals(1, results.count { it is Resource.Success })
        assertTrue(results.last() is Resource.Loading)
        coVerify(exactly = 1) { dao.clearCachedData() }
        coVerify(exactly = 1) { dao.clearCredentials() }
        coVerify(exactly = 1) { dao.clearSession() }
    }
}
