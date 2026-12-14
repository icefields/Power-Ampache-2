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
package luci.sixsixsix.powerampache2.data.local.entities

import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineActivityEntityTest {

    private val activity = TimelineActivity(
        id = "12", date = 1700000000L, action = "play", objectType = "song", objectId = "99",
        user = TimelineUser("7", "Iodlwpa"), objectTitle = "Song", objectSubtitle = "Artist", imageUrl = "art"
    )

    @Test
    fun anEntrySurvivesTheWayThroughTheCache() {
        val stored = activity.toTimelineActivityEntity(scope = "home", multiUserId = "key")
        assertEquals(activity, stored.toTimelineActivity())
    }

    @Test
    fun theAlbumAndTheYearOfTheSongSurviveTheCache() {
        val withAlbum = activity.copy(albumId = "8", albumName = "Album", year = 1999)
        assertEquals(withAlbum, withAlbum.toTimelineActivityEntity(scope = "home", multiUserId = "key").toTimelineActivity())
    }

    @Test
    fun theCacheIdNamesTheWallSoOneActivityCanSitInTwoWalls() {
        val home = activity.toTimelineActivityEntity("home", "key")
        val userPage = activity.toTimelineActivityEntity("iodlwpa", "key")
        assertEquals("home#12", home.id)
        assertEquals("iodlwpa#12", userPage.id)
        assertEquals("12", home.activityId)
        assertEquals("key", home.multiUserId)
    }
}
