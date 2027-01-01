/*
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.presentation.screens.timeline

import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import luci.sixsixsix.powerampache2.presentation.models.needsObject
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.TIMELINE_POLLING_INTERVAL_SECS
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.domain.usecase.timeline.CompleteTimelineObjectUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineActivitiesUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.TimelineActivitiesFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.TimelineSessionUsernameUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowingUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUserProfileUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUsersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.ToggleTimelineFollowUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TimelineViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val getActivities = mockk<GetTimelineActivitiesUseCase>()
    private val completeObject = mockk<CompleteTimelineObjectUseCase>(relaxed = true)
    private val getSessionUsername = mockk<TimelineSessionUsernameUseCase>(relaxed = true)
    private val getActivitiesFlow = mockk<TimelineActivitiesFlowUseCase>()
    private val getUserProfile = mockk<GetTimelineUserProfileUseCase>()
    private val getFollowing = mockk<GetTimelineFollowingUseCase>()
    private val getFollowers = mockk<GetTimelineFollowersUseCase>()
    private val toggleFollow = mockk<ToggleTimelineFollowUseCase>()
    private val getUsers = mockk<GetTimelineUsersUseCase>()

    private fun entry(id: String, date: Long, title: String = "") = TimelineActivity(
        id = id, date = date, action = "play", objectType = "song", objectId = id, user = TimelineUser("u", "user"),
        objectTitle = title
    )

    private fun wall(vararg entries: TimelineActivity) = flow {
        emit(Resource.Success(data = entries.toList(), networkData = entries.toList()))
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        coEvery { getUserProfile(any()) } returns flowOf()
        coEvery { getFollowing(any()) } returns flowOf()
        coEvery { getFollowers(any()) } returns flowOf()
        coEvery { getActivities(any(), any(), any(), any(), any()) } returns flowOf()
        coEvery { getActivitiesFlow(any()) } returns flowOf(emptyList())
        coEvery { getUsers(any(), any()) } returns flowOf()
        coEvery { getSessionUsername() } returns "ann"
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(username: String? = null): TimelineViewModel =
        TimelineViewModel(
            SavedStateHandle(if (username == null) emptyMap<String, Any?>() else mapOf("username" to username)),
            getActivities, completeObject, getSessionUsername, getActivitiesFlow, getUserProfile, getFollowing, getFollowers, toggleFollow, getUsers
        )

    @Test
    fun withoutAUserNameThePageIsTheWallOfTheCurrentUser() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900)))
        val viewModel = viewModel()
        assertEquals(TIMELINE_HOME_SCOPE, viewModel.state.scope)
        assertTrue(viewModel.state.isOwnPage)
        assertEquals("1", viewModel.state.activities.first().id)
        coVerify(exactly = 1) { getUserProfile("") }
    }

    @Test
    fun aUserNameMakesThePageOfThatUser() = runTest {
        coEvery { getActivities("bob", "Bob", true, any(), 0L) } returns wall(entry("1", 900))
        coEvery { getUserProfile("Bob") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "5", username = "bob")))
        coEvery { getFollowing("") } returns flowOf(Resource.Success(listOf(TimelineUser("5", "bob"))))
        val viewModel = viewModel("Bob")
        assertEquals("bob", viewModel.state.scope)
        assertFalse(viewModel.state.isOwnPage)
        assertEquals("bob", viewModel.state.user?.username)
        // the current user follows bob
        assertTrue(viewModel.state.isFollowing == true)
    }

    @Test
    fun anOlderPageIsAddedAndAnEmptyOneEndsTheWall() = runTest {
        val cache = MutableStateFlow(listOf(entry("1", 900)))
        coEvery { getActivitiesFlow("bob") } returns cache
        coEvery { getActivities("bob", "Bob", true, any(), 0L) } returns wall(entry("1", 900))
        coEvery { getActivities("bob", "Bob", true, any(), 900L) } returns flowOf(
            Resource.Success(data = listOf(entry("2", 500), entry("1", 900)), networkData = listOf(entry("2", 500)))
        )
        val viewModel = viewModel("Bob")
        assertEquals(listOf("1"), viewModel.state.activities.map { it.id })
        viewModel.onEvent(TimelineEvent.LoadMore)
        assertFalse(viewModel.state.isFetchingMore)
        // the older page is written to the cache, and the wall follows the cache
        cache.value = listOf(entry("2", 500), entry("1", 900))
        assertEquals(listOf("2", "1"), viewModel.state.activities.map { it.id })
        assertFalse(viewModel.state.isEndReached)
        // the server has nothing older
        coEvery { getActivities("bob", "Bob", true, any(), 500L) } returns flowOf(
            Resource.Success(data = listOf(entry("2", 500), entry("1", 900)))
        )
        viewModel.onEvent(TimelineEvent.LoadMore)
        assertTrue(viewModel.state.isEndReached)
    }

    @Test
    fun aFollowGetsTheNameOfTheFollowedUserFromTheLists() = runTest {
        val follow = TimelineActivity(
            id = "7", date = 800, action = "follow", objectType = "user", objectId = "5", user = TimelineUser("2", "ann")
        )
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900), follow)
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900), follow))
        coEvery { getFollowing("") } returns flowOf(Resource.Success(listOf(TimelineUser("5", "bob"))))
        val viewModel = viewModel()
        assertEquals("bob", viewModel.state.activities.first { it.id == "7" }.objectTitle)
    }

    @Test
    fun aRefusedLoadKeepsTheWallAndShowsTheMessage() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns flowOf(
            Resource.Error(exception = IllegalStateException("social features are off"), message = "social features are off")
        )
        val viewModel = viewModel()
        assertTrue(viewModel.state.activities.isEmpty())
        assertEquals("social features are off", viewModel.state.errorMessage)
    }

    @Test
    fun followingReloadsTheListOfWhoTheCurrentUserFollows() = runTest {
        coEvery { getActivities("bob", "Bob", true, any(), 0L) } returns flowOf()
        coEvery { getUserProfile("Bob") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "5", username = "bob")))
        coEvery { getFollowing("") } returns flowOf() andThen flowOf(Resource.Success(listOf(TimelineUser("5", "bob"))))
        coEvery { toggleFollow("bob") } returns flowOf(Resource.Success(true))
        val viewModel = viewModel("Bob")
        assertNull(viewModel.state.isFollowing?.takeIf { it })
        viewModel.onEvent(TimelineEvent.ToggleFollow)
        assertTrue(viewModel.state.isFollowing == true)
        assertFalse(viewModel.state.isFollowLoading)
    }

    @Test
    fun theUsersOfTheServerFillTheirListAndAnEmptyPageEndsIt() = runTest {
        coEvery { getUsers(0, 50) } returns flowOf(Resource.Success(listOf(TimelineUser("1", "ann"))))
        coEvery { getUsers(1, 50) } returns flowOf(Resource.Success(listOf(TimelineUser("1", "ann"), TimelineUser("2", "bo"))))
        coEvery { getUsers(2, 50) } returns flowOf(Resource.Success(emptyList()))
        val viewModel = viewModel()
        assertEquals(listOf("ann"), viewModel.state.users.map { it.username })
        viewModel.onEvent(TimelineEvent.LoadMoreUsers)
        assertEquals(listOf("ann", "bo"), viewModel.state.users.map { it.username })
        viewModel.onEvent(TimelineEvent.LoadMoreUsers)
        assertTrue(viewModel.state.isUsersEndReached)
        assertFalse(viewModel.state.isUsersLoading)
    }

    @Test
    fun aRefusedUsersPageKeepsTheListAndShowsTheMessage() = runTest {
        coEvery { getUsers(any(), any()) } returns flowOf(Resource.Error(exception = Exception("refused"), message = "not allowed"))
        val viewModel = viewModel()
        assertEquals("not allowed", viewModel.state.errorMessage)
        assertFalse(viewModel.state.isUsersLoading)
    }

    @Test
    fun followingFromTheUsersListMarksTheUserAndReloadsTheFollowedList() = runTest {
        coEvery { toggleFollow("cy") } returns flowOf(Resource.Success(true))
        coEvery { getFollowing("") } returns flowOf() andThen flowOf(Resource.Success(listOf(TimelineUser("1", "cy"))))
        val viewModel = viewModel()
        assertFalse(viewModel.state.isFollowed(TimelineUser("1", "cy")))
        viewModel.onEvent(TimelineEvent.ToggleFollowFor("cy"))
        assertTrue(viewModel.state.isFollowed(TimelineUser("1", "CY")))
        assertEquals("", viewModel.state.userFollowLoading)
    }

    @Test
    fun aRefusedFollowFromTheUsersListKeepsTheState() = runTest {
        coEvery { toggleFollow("ann") } returns flowOf(Resource.Error(exception = Exception("refused")))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.ToggleFollowFor("ann"))
        assertFalse(viewModel.state.isFollowed(TimelineUser("1", "ann")))
        assertEquals("", viewModel.state.userFollowLoading)
    }

    @Test
    fun thePictureOfAUserIsAskedForOnceAndKept() = runTest {
        coEvery { getUserProfile("ann") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "7", username = "ann", art = "https://server/ann")))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        assertEquals("https://server/ann", viewModel.state.userPictures["7"])
        coVerify(exactly = 1) { getUserProfile("ann") }
    }

    @Test
    fun aUserWithoutAPictureIsNotAskedForAgain() = runTest {
        coEvery { getUserProfile("ann") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "7", username = "ann")))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        assertEquals("", viewModel.state.userPictures["7"])
        coVerify(exactly = 1) { getUserProfile("ann") }
    }

    @Test
    fun aPictureThatCouldNotBeLoadedIsAskedForAgain() = runTest {
        coEvery { getUserProfile("ann") } returns flowOf(Resource.Error(exception = Exception("down"))) andThen
            flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "7", username = "ann", art = "https://server/ann")))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        assertEquals(null, viewModel.state.userPictures["7"])
        viewModel.onEvent(TimelineEvent.LoadPicture("7", "ann"))
        assertEquals("https://server/ann", viewModel.state.userPictures["7"])
    }

    @Test
    fun theWallFollowsTheCacheWithoutAnyEvent() = runTest {
        val cache = MutableStateFlow(listOf(entry("1", 900)))
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns cache
        val viewModel = viewModel()
        assertEquals(listOf("1"), viewModel.state.activities.map { it.id })
        // something else writes the cache: the wall changes by itself
        cache.value = listOf(entry("2", 500), entry("1", 900))
        assertEquals(listOf("2", "1"), viewModel.state.activities.map { it.id })
    }

    @Test
    fun followingFromTheUsersListLoadsTheWallAgain() = runTest {
        coEvery { toggleFollow("cy") } returns flowOf(Resource.Success(true))
        val viewModel = viewModel()
        coVerify(exactly = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
        viewModel.onEvent(TimelineEvent.ToggleFollowFor("cy"))
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun followingUpdatesTheCountOfFollowingOnTheWallOfTheCurrentUser() = runTest {
        coEvery { toggleFollow("cy") } returns flowOf(Resource.Success(true))
        coEvery { getFollowing("") } returns flowOf() andThen flowOf(Resource.Success(listOf(TimelineUser("1", "cy"))))
        val viewModel = viewModel()
        assertEquals(0, viewModel.state.following.size)
        viewModel.onEvent(TimelineEvent.ToggleFollowFor("cy"))
        assertEquals(listOf("cy"), viewModel.state.following.map { it.username })
    }

    @Test
    fun followingOnThePageOfAUserLoadsTheFollowersOfThatUserAgain() = runTest {
        coEvery { getUserProfile("Bob") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "5", username = "bob")))
        coEvery { toggleFollow("bob") } returns flowOf(Resource.Success(true))
        val viewModel = viewModel("Bob")
        coVerify(exactly = 1) { getFollowers("Bob") }
        viewModel.onEvent(TimelineEvent.ToggleFollow)
        coVerify(exactly = 2) { getFollowers("Bob") }
        // following on the page of another user does not load the wall of that user again
        coVerify(exactly = 1) { getActivities("bob", "Bob", true, any(), 0L) }
    }

    @Test
    fun anEntryWithoutANameIsLookedUpOnce() = runTest {
        val nameless = entry("40", 700)
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.CompleteObject(nameless))
        viewModel.onEvent(TimelineEvent.CompleteObject(nameless))
        coVerify(exactly = 1) { completeObject(TIMELINE_HOME_SCOPE, nameless) }
    }

    @Test
    fun aSongOfAnOldWallIsLookedUpAgainForItsArtist() = runTest {
        val old = entry("1", 900, "Known song")
        assertTrue(old.needsObject())
        assertFalse(old.copy(albumId = "8", artistId = "7").needsObject())
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.CompleteObject(old))
        coVerify(exactly = 1) { completeObject(TIMELINE_HOME_SCOPE, old) }
    }

    @Test
    fun theUserOfTheSessionCannotFollowThemselves() = runTest {
        coEvery { getUserProfile("") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "1", username = "ann")))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.ToggleFollowFor("ann"))
        coVerify(exactly = 0) { toggleFollow(any()) }
        assertFalse(viewModel.state.isFollowLoading)
    }

    @Test
    fun theNameOfTheUserOfTheSessionIsKnownWithoutTheServer() = runTest {
        coEvery { getSessionUsername() } returns "ann"
        val viewModel = viewModel()
        assertTrue(viewModel.state.isMe("ANN"))
        assertFalse(viewModel.state.isMe("bob"))
    }

    @Test
    fun thePageOfTheUserOfTheSessionOffersNoFollowEvenThoughItIsNotTheirWall() = runTest {
        coEvery { getUserProfile("Ann") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "1", username = "ann")))
        val viewModel = viewModel("Ann")
        assertFalse(viewModel.state.isOwnPage)
        assertFalse(viewModel.state.canFollowOnThisPage())
        viewModel.onEvent(TimelineEvent.ToggleFollow)
        coVerify(exactly = 0) { toggleFollow(any()) }
    }

    /** the values the application has no default for */
    private fun config(intervalSecs: Int = TIMELINE_POLLING_INTERVAL_SECS, pageSize: Int = TIMELINE_PAGE_SIZE) = Pa2Config(
        queueResetOnNewSession = true,
        dogmazicDemoUser = "demo",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = true,
        dogmazicDemoToken = "token",
        dogmazicDemoUrl = "https://demo.example.com",
        playlistsUserFetch = true,
        smartlistsUserFetch = true,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false,
        timelinePollingIntervalSecs = intervalSecs,
        timelinePageSize = pageSize
    )

    @Test
    fun thePageShownRightAfterALoadDoesNotAskTheServerAgain() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        val viewModel = viewModel()
        val loaded = 1_000_000L
        viewModel.now = { loaded }
        viewModel.onEvent(TimelineEvent.PageShown)
        viewModel.now = { loaded + ON_OPEN_REFRESH_MIN_AGE_MILLIS - 1L }
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun thePageShownAMinuteAfterTheLastLoadLoadsTheWallAgain() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
        clock += 5_000L
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun aRefreshMadeByThePageOrByThePollingShowsNoSpinner() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns flow {
            emit(Resource.Loading(isLoading = true))
            emit(Resource.Success(data = listOf(entry("1", 900)), networkData = listOf(entry("1", 900))))
        }
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900)))
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.PageShown)
        viewModel.onEvent(TimelineEvent.Poll)
        assertFalse(viewModel.state.isLoading)
        assertEquals("1", viewModel.state.activities.first().id)
    }

    @Test
    fun aSavedWallLargerThanAPageIsStillRefreshedQuietly() = runTest {
        // the saved wall holds more than one page of old entries: that is not a wall read with "show more"
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf((1..200).map { entry("$it", it.toLong()) })
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.state.activities.size > viewModel.state.pageSize)
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.PageShown)
        advanceUntilIdle()
        viewModel.onEvent(TimelineEvent.Poll)
        advanceUntilIdle()
        // the first load, the refresh on return and the poll all asked the server
        coVerify(exactly = 3) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun aWallReadWithShowMoreIsLeftAloneByTheSilentRefresh() = runTest {
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900), entry("2", 800)))
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900), entry("2", 800))
        // "show more" adds two older entries
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 800L) } returns wall(entry("1", 900), entry("2", 800), entry("3", 700), entry("4", 600))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(TimelineEvent.LoadMore)
        advanceUntilIdle()
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.PageShown)
        viewModel.onEvent(TimelineEvent.Poll)
        advanceUntilIdle()
        // the first load and "show more" asked the server; the quiet refreshes did not
        coVerify(exactly = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
        coVerify(exactly = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 800L) }
    }

    @Test
    fun aRefreshFromTheStartMakesTheQuietRefreshesWorkAgain() = runTest {
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900), entry("2", 800)))
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900), entry("2", 800))
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 800L) } returns wall(entry("1", 900), entry("2", 800), entry("3", 700), entry("4", 600))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onEvent(TimelineEvent.LoadMore)
        advanceUntilIdle()
        // the user refreshes the page himself: the wall is read from the start again
        viewModel.onEvent(TimelineEvent.Refresh)
        advanceUntilIdle()
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.Poll)
        advanceUntilIdle()
        // the first load, the refresh and the poll asked the server
        coVerify(exactly = 3) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun aRefreshAskedByThePersonShowsTheSpinner() = runTest {
        val gate = CompletableDeferred<Unit>()
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returnsMany listOf(
            wall(entry("1", 900)),
            flow {
                emit(Resource.Loading(isLoading = true))
                gate.await()
                emit(Resource.Success(data = listOf(entry("1", 900))))
            }
        )
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.Refresh)
        assertTrue(viewModel.state.isLoading)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(viewModel.state.isLoading)
    }

    @Test
    fun aPollWhileALoadRunsIsSkipped() = runTest {
        val gate = CompletableDeferred<Unit>()
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns flow {
            emit(Resource.Success(data = emptyList()))
            gate.await()
        }
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.Poll)
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
        gate.complete(Unit)
        advanceUntilIdle()
        viewModel.onEvent(TimelineEvent.Poll)
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun aPollThatFailsKeepsTheWallAndShowsNoMessage() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returnsMany listOf(
            wall(entry("1", 900)),
            flowOf(Resource.Error(exception = IllegalStateException("server busy"), message = "server busy"))
        )
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900)))
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.Poll)
        assertEquals("", viewModel.state.errorMessage)
        assertFalse(viewModel.state.isLoading)
        // the wall is kept as it is
        assertEquals("1", viewModel.state.activities.first().id)
    }

    @Test
    fun aPageShownRightAfterAFailedPollDoesNotAskTheServerAgain() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns flowOf(
            Resource.Error(exception = IllegalStateException("server busy"), message = "server busy")
        )
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += ON_OPEN_REFRESH_MIN_AGE_MILLIS
        viewModel.onEvent(TimelineEvent.Poll)
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }

    @Test
    fun aLoadOfAnOlderPageThatFailsStillShowsTheMessage() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 900L) } returns flowOf(
            Resource.Error(exception = IllegalStateException("server busy"), message = "server busy")
        )
        coEvery { getActivitiesFlow(TIMELINE_HOME_SCOPE) } returns flowOf(listOf(entry("1", 900)))
        val viewModel = viewModel()
        viewModel.onEvent(TimelineEvent.LoadMore)
        assertEquals("server busy", viewModel.state.errorMessage)
        assertFalse(viewModel.state.isFetchingMore)
    }

    @Test
    fun theIntervalOfThePollingComesFromTheConfiguration() = runTest {
        // the configuration is set once in a run of the tests: an earlier test may have set another one
        Constants.setConfig(config(intervalSecs = 30, pageSize = 25))
        val viewModel = viewModel()
        assertEquals(Constants.getConfig().timelinePollingIntervalSecs, viewModel.state.pollingIntervalSecs)
        assertEquals(Constants.getConfig().timelinePageSize, viewModel.state.pageSize)
        // the page is asked for with that size
        coVerify(atLeast = 1) { getActivities(TIMELINE_HOME_SCOPE, "", true, Constants.getConfig().timelinePageSize, 0L) }
    }

    @Test
    fun theWallIsPolledAgainAfterThePageIsShownAgainMuchLater() = runTest {
        coEvery { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) } returns wall(entry("1", 900))
        val viewModel = viewModel()
        // the first load ran with the real clock: the fake one starts from the present
        var clock = System.currentTimeMillis()
        viewModel.now = { clock }
        clock += 3_600_000L
        viewModel.onEvent(TimelineEvent.PageShown)
        coVerify(exactly = 2) { getActivities(TIMELINE_HOME_SCOPE, "", true, any(), 0L) }
    }
}
