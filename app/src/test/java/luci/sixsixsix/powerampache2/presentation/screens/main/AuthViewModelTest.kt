package luci.sixsixsix.powerampache2.presentation.screens.main

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicError
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.ServerInfo
import luci.sixsixsix.powerampache2.domain.models.Session
import luci.sixsixsix.powerampache2.domain.usecase.PingUseCase
import luci.sixsixsix.powerampache2.domain.usecase.RestoreSessionUseCase
import luci.sixsixsix.powerampache2.domain.usecase.SessionFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.utils.AlarmScheduler
import luci.sixsixsix.powerampache2.domain.utils.SharedPreferencesManager
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDateTime

/**
 * The routing of the main screen rests on the session: when the server forgot it and the app
 * logs in again, the outcome of that re-login decides what the user sees. A re-login that cannot
 * reach the server keeps the account (the last session is put back, the home loads from the
 * cache); only a server that refuses the login leaves the user at the login screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val session = session("token1")
    private val sessionFlow = MutableStateFlow<Session?>(session)
    private val repository = mockk<MusicRepository>()
    private val sessionFlowUseCase = mockk<SessionFlowUseCase>()
    private val pingUseCase = mockk<PingUseCase>()
    private val restoreSessionUseCase = mockk<RestoreSessionUseCase>()
    private val userFlowUseCase = mockk<UserFlowUseCase>(relaxed = true)
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val sharedPreferencesManager = mockk<SharedPreferencesManager>(relaxed = true)
    private val pingScheduler = mockk<AlarmScheduler>(relaxed = true)
    private val application = mockk<Context>(relaxed = true)
    private lateinit var vm: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        // the jobs of the view model must end before the main dispatcher is reset,
        // or one of them resumes in the next test
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    /**
     * Builds the view model as the main screen has it: the session flow of the database is
     * collected by the screen (the state flow of the view model needs a subscriber), the first
     * ping answers [ping].
     */
    private fun TestScope.makeViewModel(
        start: Session? = session,
        ping: Resource<Pair<ServerInfo, Session?>>? = null
    ) {
        sessionFlow.value = start
        every { sessionFlowUseCase() } returns sessionFlow
        coEvery { pingUseCase() } returns (ping ?: Resource.Success(Pair(ServerInfo(), start)))
        // a re-login that ends without an answer; the tests that need one give their own
        coEvery { repository.autoLogin() } returns emptyFlow()
        vm = AuthViewModel(
            repository = repository,
            userFlowUseCase = userFlowUseCase,
            sessionFlowUseCase = sessionFlowUseCase,
            errorHandler = errorHandler,
            sharedPreferencesManager = sharedPreferencesManager,
            pingUseCase = pingUseCase,
            restoreSessionUseCase = restoreSessionUseCase,
            pingScheduler = pingScheduler,
            application = application,
            savedStateHandle = SavedStateHandle(emptyMap<String, Any?>())
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.sessionStateFlow.collect { }
        }
        advanceUntilIdle()
    }

    @Test
    fun theAppStaysInItsAccountWhenTheReLoginCannotReachTheServer() = runTest {
        makeViewModel()
        assertEquals(session, vm.sessionStateFlow.value)
        coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
            Resource.Loading(true),
            connectionFailure()
        )
        // the repository puts the row back: the session flow of the database answers with it
        coEvery { restoreSessionUseCase(session) } answers { sessionFlow.value = session; true }

        // the server forgot the session and the ping removed its row: the app logs in again
        sessionFlow.value = null
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.autoLogin() }
        coVerify(exactly = 1) { restoreSessionUseCase(session) }
        assertEquals(session, vm.sessionStateFlow.value)
        assertTrue(vm.isLoginCompletedStateFlow.value)
        assertFalse(vm.state.isLoading)
    }

    @Test
    fun aConnectionCutOnTheWayKeepsTheAccount() = runTest {
        makeViewModel()
        coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
            Resource.Error(exception = IOException("timeout"))
        )
        coEvery { restoreSessionUseCase(session) } returns true

        sessionFlow.value = null
        advanceUntilIdle()

        coVerify(exactly = 1) { restoreSessionUseCase(session) }
    }

    /** a proxy or a captive portal on the way answers with an error of its own: Ampache never refused anything */
    @Test
    fun anAnswerFromSomethingInBetweenKeepsTheAccount() = runTest {
        makeViewModel()
        coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
            Resource.Error(exception = HttpException(Response.error<Any>(503, "".toResponseBody())))
        )
        coEvery { restoreSessionUseCase(session) } returns true

        sessionFlow.value = null
        advanceUntilIdle()

        coVerify(exactly = 1) { restoreSessionUseCase(session) }
    }

    /** an answer that is no JSON (the page of a captive portal) fails before Ampache's error object exists */
    @Test
    fun anAnswerThatIsNotFromAmpacheKeepsTheAccount() = runTest {
        makeViewModel()
        coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
            Resource.Error(exception = IllegalStateException("Expected BEGIN_OBJECT but was STRING"))
        )
        coEvery { restoreSessionUseCase(session) } returns true

        sessionFlow.value = null
        advanceUntilIdle()

        coVerify(exactly = 1) { restoreSessionUseCase(session) }
    }

    @Test
    fun aReLoginRefusedByTheServerLeavesTheAccount() = runTest {
        makeViewModel()
        // the codes Ampache gives a refused request
        for (code in listOf(400, 401, 403)) {
            coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
                Resource.Error(exception = HttpException(Response.error<Any>(code, "".toResponseBody())))
            )
            sessionFlow.value = null
            advanceUntilIdle()
            coVerify(exactly = 0) { restoreSessionUseCase(any()) }
            assertFalse(vm.isLoginCompletedStateFlow.value)
            // the row of the next round: the session comes back and is forgotten again
            sessionFlow.value = session
            advanceUntilIdle()
        }
        assertFalse(vm.state.isLoading)
    }

    @Test
    fun aRefusalInAnErrorObjectLeavesTheAccount() = runTest {
        makeViewModel()
        coEvery { repository.autoLogin() } returns flowOf<Resource<Session>>(
            Resource.Error(exception = MusicException(MusicError("ping", "4701", "Session Expired", "account")))
        )

        sessionFlow.value = null
        advanceUntilIdle()

        coVerify(exactly = 0) { restoreSessionUseCase(any()) }
        assertFalse(vm.isLoginCompletedStateFlow.value)
    }

    @Test
    fun withoutASessionTheAppLogsInAgainWithTheSavedLogin() = runTest {
        makeViewModel(start = null)

        coVerify(exactly = 1) { repository.autoLogin() }
    }

    @Test
    fun aPingThatCannotReachTheServerStopsTheLoadingAndKeepsTheSession() = runTest {
        makeViewModel(ping = Resource.Error(exception = IOException("timeout")))

        assertFalse(vm.state.isLoading)
        assertEquals(session, vm.sessionStateFlow.value)
        coVerify(exactly = 0) { repository.autoLogin() }
    }

    @Test
    fun aSessionCompletesTheLoginAndSchedulesThePing() = runTest {
        makeViewModel()

        assertTrue(vm.isLoginCompletedStateFlow.value)
        assertEquals(session, vm.state.savedSession)
    }

    /** the answer AmpacheInterceptor builds for a failed connection: a 404 with the exception as its body */
    private fun connectionFailure(): Resource.Error<Session> =
        Resource.Error(exception = HttpException(Response.error<Any>(404, """{ "exception" : "timeout" }""".toResponseBody())))

    private fun session(auth: String) = Session(
        add = LocalDateTime.MIN, albums = 0, api = "", artists = 0, auth = auth, catalogs = 0,
        clean = LocalDateTime.MIN, genres = 0, labels = 0, licenses = 0, liveStreams = 0,
        playlists = 0, playlistsSearches = 0, podcastEpisodes = 0, podcasts = 0, searches = 0,
        sessionExpire = LocalDateTime.MAX, shares = 0, songs = 0, update = LocalDateTime.MIN,
        users = 0, videos = 0
    )
}
