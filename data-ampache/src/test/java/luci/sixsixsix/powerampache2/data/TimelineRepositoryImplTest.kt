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
package luci.sixsixsix.powerampache2.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.datasource.TimelineObjectResolver
import luci.sixsixsix.powerampache2.domain.datasource.TimelineDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.TimelineRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.errors.MusicError
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TimelineRepositoryImplTest {

    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val remote = mockk<TimelineRemoteDataSource>()
    private val local = mockk<TimelineDbDataSource>()
    private val resolver = mockk<TimelineObjectResolver>()
    private lateinit var repository: TimelineRepositoryImpl

    /** the key of the account tester at https://ampache.example.com, built by the app itself */
    private val accountKey = ModelFixtures.credentials().multiUserId

    @Before
    fun setup() {
        every { db.dao } returns dao
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        // no row of a user in the database: the name of the account comes from the credentials
        coEvery { dao.getUser() } returns null
        repository = TimelineRepositoryImpl(api, db, errorHandler, remote, local, resolver)
    }

    private fun entry(id: String, date: Long, title: String = "") = TimelineActivity(
        id = id, date = date, action = "play", objectType = "song", objectId = id,
        user = TimelineUser("u", "u"), objectTitle = title
    )

    private suspend fun wall(scope: String, since: Long = 0L): List<TimelineActivity> =
        repository.getActivities(scope, scope, fetchRemote = true, since = since)
            .toList()
            .filterIsInstance<Resource.Success<List<TimelineActivity>>>()
            .last()
            .data!!

    @Test
    fun theHomeWallIsTheMergeOfTheUserAndOfTheFollowedUsers() = runTest {
        coEvery { local.getActivities(TIMELINE_HOME_SCOPE) } returns emptyList()
        coEvery { local.saveActivities(any(), any(), any(), any()) } returns Unit
        coEvery { resolver.resolve(any(), any()) } returns emptyMap()
        coEvery { remote.getTimeline("token1", "tester", 50, 0L) } returns listOf(entry("1", 900), entry("2", 700))
        coEvery { remote.getFriendsTimeline("token1", 50, 0L) } returns listOf(entry("3", 800), entry("2", 700))

        assertEquals(listOf("1", "3", "2"), wall(TIMELINE_HOME_SCOPE).map { it.id })
        coVerify { local.saveActivities(TIMELINE_HOME_SCOPE, listOf(entry("1", 900), entry("3", 800), entry("2", 700)), accountKey, true) }
    }

    @Test
    fun theCachedWallIsShownBeforeTheServerAnswers() = runTest {
        val cached = listOf(entry("1", 900, "Known"))
        coEvery { local.getActivities("bob") } returns cached
        coEvery { local.saveActivities(any(), any(), any(), any()) } returns Unit
        coEvery { resolver.resolve(any(), any()) } returns emptyMap()
        coEvery { remote.getTimeline("token1", "bob", 50, 0L) } returns listOf(entry("1", 900))

        val results = repository.getActivities("bob", "bob", fetchRemote = true).toList()

        assertEquals(cached, results.filterIsInstance<Resource.Success<List<TimelineActivity>>>().first().data)
        // the entry keeps the name its object already had on the wall
        coVerify { local.saveActivities("bob", listOf(entry("1", 900, "Known")), accountKey, true) }
    }

    @Test
    fun anOlderPageIsAddedToTheWall() = runTest {
        val cached = listOf(entry("1", 900), entry("2", 700))
        coEvery { local.getActivities("bob") } returns cached
        coEvery { local.saveActivities(any(), any(), any(), any()) } returns Unit
        coEvery { resolver.resolve(any(), any()) } returns emptyMap()
        coEvery { remote.getTimeline("token1", "bob", 50, 700L) } returns listOf(entry("4", 600))

        assertEquals(listOf("1", "2", "4"), wall("bob", since = 700L).map { it.id })
        coVerify { local.saveActivities("bob", listOf(entry("4", 600)), accountKey, false) }
    }

    @Test
    fun aPageOfTheUsersOfTheServerIsRead() = runTest {
        val users = listOf(TimelineUser("5", "ann"))
        coEvery { remote.getUsers("token1", 60, 50) } returns users
        assertEquals(users, repository.getUsers(60, 50).toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data)
    }

    @Test
    fun anEntryKeepsTheNameItsObjectAlreadyHas() = runTest {
        coEvery { local.getActivities("bob") } returns listOf(entry("1", 900, "Known").copy(albumId = "8", albumName = "Album", year = 1999))
        coEvery { local.saveActivities(any(), any(), any(), any()) } returns Unit
        coEvery { resolver.resolve(any(), any()) } returns emptyMap()
        coEvery { remote.getTimeline("token1", "bob", 50, 0L) } returns listOf(entry("1", 900))

        val merged = wall("bob").first()
        assertEquals("Known", merged.objectTitle)
        assertEquals("Album", merged.albumName)
        assertEquals("8", merged.albumId)
        assertEquals(1999, merged.year)
        coVerify {
            local.saveActivities(
                "bob",
                listOf(entry("1", 900, "Known").copy(albumId = "8", albumName = "Album", year = 1999)),
                accountKey,
                true
            )
        }
    }

    @Test
    fun theObjectsOfNewEntriesAreLoadedAndStored() = runTest {
        val fresh = listOf(entry("1", 900))
        coEvery { local.getActivities("bob") } returns emptyList()
        coEvery { local.saveActivities(any(), any(), any(), any()) } returns Unit
        coEvery { local.updateObject(any(), any(), any()) } returns Unit
        coEvery { remote.getTimeline("token1", "bob", 50, 0L) } returns fresh
        coEvery { resolver.resolve("token1", fresh) } returns mapOf("1" to TimelineObject("Song", "Artist", "art"))

        assertEquals("Song", wall("bob").first().objectTitle)
        coVerify { local.updateObject("bob", "1", TimelineObject("Song", "Artist", "art")) }
    }

    @Test
    fun anEntryThatIsLookedUpLaterStoresItsObject() = runTest {
        val obj = TimelineObject("Song 2", "Artist", "art2", albumId = "8", albumName = "Album", year = 1999, artistId = "7")
        coEvery { remote.getObject("token1", TimelineObjectType.SONG, "12") } returns obj
        repository.completeObject("bob", entry("12", 700, ""))
        coVerify(exactly = 1) { local.updateObject("bob", "12", obj) }
    }

    @Test
    fun anEntryWhoseObjectIsGoneStoresNothing() = runTest {
        coEvery { remote.getObject("token1", TimelineObjectType.SONG, "12") } returns null
        repository.completeObject("bob", entry("12", 700, ""))
        coVerify(exactly = 0) { local.updateObject(any(), any(), any()) }
    }

    @Test
    fun aRefusedAnswerReportsAnErrorAndNoSuccess() = runTest {
        coEvery { local.getActivities("bob") } returns emptyList()
        coEvery { remote.getTimeline("token1", "bob", 50, 0L) } throws
            MusicException(MusicError(errorAction = "timeline", errorCode = "401", errorMessage = "Session Expired", errorType = "account"))

        val results = repository.getActivities("bob", "bob", fetchRemote = true).toList()

        assertTrue(results.none { it is Resource.Success })
        assertTrue(results.first() is Resource.Loading)
    }

    @Test
    fun theProfileOfTheCurrentUserIsLoadedWhenNoNameIsGiven() = runTest {
        val profile = User(id = "7", username = "tester", serverUrl = "")
        coEvery { remote.getUser("token1", "tester") } returns profile.copy(serverUrl = "")

        val user = requireNotNull(
            repository.getUserProfile("").toList().filterIsInstance<Resource.Success<User>>().first().data
        )

        assertEquals("https://ampache.example.com", user.serverUrl)
        assertEquals("tester", user.username)
    }

    @Test
    fun theFollowerListsAndTheFollowSwitchArePassedOn() = runTest {
        val users = listOf(TimelineUser("2", "ann"))
        coEvery { remote.getFollowing("token1", "bob") } returns users
        coEvery { remote.getFollowers("token1", "bob") } returns users
        coEvery { remote.toggleFollow("token1", "bob") } returns Unit

        assertEquals(users, repository.getFollowing("bob").toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data)
        assertEquals(users, repository.getFollowers("bob").toList().filterIsInstance<Resource.Success<List<TimelineUser>>>().first().data)
        assertTrue(repository.toggleFollow("bob").toList().filterIsInstance<Resource.Success<Boolean>>().first().data == true)
    }

    @Test
    fun theCachedWallIsGivenOutAsItIs() = runTest {
        coEvery { local.activitiesFlow("bob") } returns flow { emit(listOf(entry("1", 900))) }
        assertEquals("1", repository.activitiesFlow("bob").toList().flatten().first().id)
    }
}
