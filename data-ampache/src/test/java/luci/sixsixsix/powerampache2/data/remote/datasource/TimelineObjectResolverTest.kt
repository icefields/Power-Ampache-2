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
package luci.sixsixsix.powerampache2.data.remote.datasource

import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.domain.datasource.TimelineRemoteDataSource
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineObjectResolverTest {

    /** answers from a fixed table and counts the calls */
    private class FakeRemote(private val answers: Map<String, TimelineObject?>) : TimelineRemoteDataSource {
        var calls = 0
        val asked = mutableListOf<String>()
        override suspend fun getObject(authToken: String, type: TimelineObjectType, id: String): TimelineObject? {
            calls++
            asked += "${type.raw}:$id"
            return answers["${type.raw}:$id"]
        }
        override suspend fun getTimeline(authToken: String, username: String, limit: Int, since: Long) = listOf<TimelineActivity>()
        override suspend fun getFriendsTimeline(authToken: String, limit: Int, since: Long) = listOf<TimelineActivity>()
        override suspend fun getFollowers(authToken: String, username: String) = listOf<luci.sixsixsix.powerampache2.domain.models.TimelineUser>()
        override suspend fun getFollowing(authToken: String, username: String) = listOf<luci.sixsixsix.powerampache2.domain.models.TimelineUser>()
        override suspend fun getUsers(authToken: String, offset: Int, limit: Int) = listOf<luci.sixsixsix.powerampache2.domain.models.TimelineUser>()
        override suspend fun toggleFollow(authToken: String, username: String) { }
        override suspend fun getUser(authToken: String, username: String) = luci.sixsixsix.powerampache2.domain.models.User.emptyUser()
    }

    private fun entry(id: String, type: String, objectId: String = id, title: String = "") = TimelineActivity(
        id = id, date = 1, action = "play", objectType = type, objectId = objectId,
        user = TimelineUser("u", "u"), objectTitle = title
    )

    private val song = TimelineObject("Song 1", "Artist", "art")

    @Test
    fun loadsTheObjectsThatAreStillNameless() = runTest {
        val remote = FakeRemote(mapOf("song:1" to song))
        val resolved = TimelineObjectResolver(remote).resolve("token", listOf(entry("10", "song", "1")))
        assertEquals(mapOf("10" to song), resolved)
    }

    @Test
    fun anObjectIsAskedOnceForEveryEntryThatPointsToIt() = runTest {
        val remote = FakeRemote(mapOf("song:1" to song))
        val entries = listOf(entry("10", "song", "1"), entry("11", "song", "1"), entry("12", "song", "1"))
        val resolved = TimelineObjectResolver(remote).resolve("token", entries)
        assertEquals(1, remote.calls)
        assertEquals(setOf("10", "11", "12"), resolved.keys)
    }

    @Test
    fun asksForAtMostTheAllowedNumberOfObjects() = runTest {
        val remote = FakeRemote(mapOf("song:1" to song, "song:2" to song, "song:3" to song, "song:4" to song))
        val entries = (1..4).map { entry("$it", "song") }
        val resolved = TimelineObjectResolver(remote).resolve("token", entries, maxRequests = 3)
        assertEquals(3, remote.calls)
        assertEquals(3, resolved.size)
    }

    @Test
    fun entriesThatAlreadyHaveANameAndOtherTypesAreNotAskedFor() = runTest {
        val remote = FakeRemote(emptyMap())
        val entries = listOf(
            entry("10", "song", "1", title = "Known"),
            entry("11", "user", "2"),
            entry("12", "video", "3"),
            entry("13", "podcast_episode", "4"),
            entry("14", "song", "")
        )
        val resolved = TimelineObjectResolver(remote).resolve("token", entries)
        assertTrue(resolved.isEmpty())
        assertEquals(listOf("song:"), remote.asked)
    }

    @Test
    fun anObjectTheServerDoesNotHaveStaysNameless() = runTest {
        val remote = FakeRemote(emptyMap())
        assertTrue(TimelineObjectResolver(remote).resolve("token", listOf(entry("10", "album", "9"))).isEmpty())
    }
}
