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
package luci.sixsixsix.powerampache2.data.remote.dto

import com.google.gson.Gson
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_LONG
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineDtoTest {

    private val gson = Gson()

    @Test
    fun readsTheEntriesOfAFeed() {
        val feed = gson.fromJson(
            """{"activity":[
                {"id":"12","date":"1700000000","object_type":"song","object_id":"99","action":"play","user":{"id":"7","username":"Iodlwpa"}},
                {"id":"13","date":1700000100,"object_type":null,"object_id":"3","action":"follow","user":{"id":"2","username":"bob"}}
            ]}""",
            TimelineResponse::class.java
        ).toTimelineActivities()

        assertEquals(2, feed.size)
        assertEquals(
            TimelineActivity(
                id = "12", date = 1700000000L, action = "play", objectType = "song", objectId = "99",
                user = TimelineUser("7", "Iodlwpa")
            ),
            feed[0]
        )
        assertEquals(1700000100L, feed[1].date)
        assertEquals("", feed[1].objectType)
        assertEquals(TimelineUser("2", "bob"), feed[1].user)
    }

    @Test
    fun aFeedWithoutEntriesIsEmpty() {
        assertTrue(gson.fromJson("{}", TimelineResponse::class.java).toTimelineActivities().isEmpty())
        assertTrue(TimelineResponse(activity = null).toTimelineActivities().isEmpty())
    }

    @Test
    fun aMissingDateAndUserAreErrorValues() {
        val entry = gson.fromJson("""{"id":"1"}""", TimelineActivityDto::class.java).toTimelineActivity()
        assertEquals(ERROR_LONG, entry.date)
        assertEquals(TimelineUser(), entry.user)
        assertEquals("", entry.action)
        assertEquals("", entry.objectId)
    }

    @Test
    fun readsAListOfUsers() {
        val users = gson.fromJson(
            """{"user":[{"id":"5","username":"ann"},{"id":"6","username":"bo"}]}""",
            FollowResponse::class.java
        ).toTimelineUsers()
        assertEquals(listOf(TimelineUser("5", "ann"), TimelineUser("6", "bo")), users)
        assertTrue(FollowResponse(users = null).toTimelineUsers().isEmpty())
    }

    @Test
    fun keepsTheRefusalOfTheServer() {
        val refused = gson.fromJson(
            """{"error":{"errorAction":"timeline","errorCode":"401","errorMessage":"Session Expired","errorType":"account"}}""",
            TimelineResponse::class.java
        )
        assertEquals("Session Expired", refused.error?.errorMessage)
        assertNull(refused.activity)
    }
}
