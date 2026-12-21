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
package luci.sixsixsix.powerampache2.domain.usecase.timeline

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.TimelineRepository
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineUseCasesTest {

    /** writes down every call and answers with fixed values */
    private class FakeRepository : TimelineRepository {
        val calls = mutableListOf<String>()
        private val entry = TimelineActivity(id = "1", date = 10, action = "play", objectType = "song", objectId = "1", user = TimelineUser("u", "u"))
        override fun activitiesFlow(scope: String): Flow<List<TimelineActivity>> = flowOf(listOf(entry))
        override suspend fun getActivities(scope: String, username: String, fetchRemote: Boolean, limit: Int, since: Long): Flow<Resource<List<TimelineActivity>>> {
            calls += "activities:$scope:$username:$fetchRemote:$limit:$since"
            return flow { emit(Resource.Success(listOf(entry), networkData = listOf(entry))) }
        }
        override suspend fun getUserProfile(username: String): Flow<Resource<User>> {
            calls += "profile:$username"
            return flow { emit(Resource.Success(User(id = "5", username = "bob", serverUrl = "https://ampache.example.com"))) }
        }
        override suspend fun getFollowing(username: String): Flow<Resource<List<TimelineUser>>> {
            calls += "following:$username"
            return flow { emit(Resource.Success(listOf(TimelineUser("2", "ann")))) }
        }
        override suspend fun getFollowers(username: String): Flow<Resource<List<TimelineUser>>> {
            calls += "followers:$username"
            return flow { emit(Resource.Success(listOf(TimelineUser("3", "bo")))) }
        }
        override suspend fun getUsers(offset: Int, limit: Int): Flow<Resource<List<TimelineUser>>> {
            calls += "users:$offset:$limit"
            return flow { emit(Resource.Success(listOf(TimelineUser("4", "cy")))) }
        }
        override suspend fun getSessionUsername(): String = "ann"

        override suspend fun completeObject(scope: String, activity: TimelineActivity) {
            calls += "complete:$scope:${activity.id}"
        }
        override suspend fun toggleFollow(username: String): Flow<Resource<Boolean>> {
            calls += "toggle:$username"
            return flow { emit(Resource.Success(true)) }
        }
    }

    @Test
    fun theWallUseCasePassesEveryArgument() = runTest {
        val repository = FakeRepository()
        GetTimelineActivitiesUseCase(repository)(TIMELINE_HOME_SCOPE, "", fetchRemote = true).toList()
        GetTimelineActivitiesUseCase(repository)("bob", "bob", false, 20, 700L).toList()
        assertEquals(listOf("activities:home::true:$TIMELINE_PAGE_SIZE:0", "activities:bob:bob:false:20:700"), repository.calls)
    }

    @Test
    fun theWallFlowGivesTheCachedWall() = runTest {
        assertEquals("1", TimelineActivitiesFlowUseCase(FakeRepository())("home").toList().flatten().first().id)
    }

    @Test
    fun theProfileAndTheListsReachTheRepository() = runTest {
        val repository = FakeRepository()
        val profile = GetTimelineUserProfileUseCase(repository)("bob").toList().filterIsInstance<Resource.Success<User>>().first().data!!
        val following = GetTimelineFollowingUseCase(repository)("bob").toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data!!
        val followers = GetTimelineFollowersUseCase(repository)("bob").toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data!!
        assertEquals(listOf("profile:bob", "following:bob", "followers:bob"), repository.calls)
        assertEquals("bob", profile.username)
        assertEquals("ann", following.first().username)
        assertEquals("bo", followers.first().username)
        assertEquals("https://ampache.example.com", profile.serverUrl)
    }

    @Test
    fun aPageOfUsersReachesTheRepository() = runTest {
        val repository = FakeRepository()
        val users = GetTimelineUsersUseCase(repository)(20, 50).toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data
        assertEquals(listOf("users:20:50"), repository.calls)
        assertEquals("cy", users?.first()?.username)
    }

    @Test
    fun followingIsReportedAsDone() = runTest {
        val repository = FakeRepository()
        val done = ToggleTimelineFollowUseCase(repository)("bob").toList().filterIsInstance<Resource.Success<Boolean>>().first().data!!
        assertTrue(done == true)
        assertEquals(listOf("toggle:bob"), repository.calls)
    }

    @Test
    fun theLookupOfOneObjectReachesTheRepository() = runTest {
        val repository = FakeRepository()
        val entry = TimelineActivity(id = "9", date = 1, action = "play", objectType = "song", objectId = "9", user = TimelineUser("u", "user"))
        CompleteTimelineObjectUseCase(repository)("home", entry)
        assertEquals(listOf("complete:home:9"), repository.calls)
    }

    @Test
    fun theNameOfTheSessionComesFromTheRepository() = runTest {
        assertEquals("ann", TimelineSessionUsernameUseCase(FakeRepository())())
    }
}
