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
package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineActivityTest {

    private val activity = TimelineActivity(
        id = "1", date = 10, action = "play", objectType = "song", objectId = "5", user = TimelineUser("u", "user")
    )

    @Test
    fun anEntryIsNamelessUntilItsObjectIsLoaded() {
        assertFalse(activity.isObjectResolved())
        assertTrue(activity.withObject("Song", "Artist", "art").isObjectResolved())
    }

    @Test
    fun aBlankNameDoesNotCountAsLoaded() {
        assertFalse(activity.copy(objectTitle = " ").isObjectResolved())
    }

    @Test
    fun loadingTheObjectKeepsEverythingElse() {
        val named = activity.withObject("Song", "Artist", "art")
        assertEquals("Song", named.objectTitle)
        assertEquals("Artist", named.objectSubtitle)
        assertEquals("art", named.imageUrl)
        assertEquals(activity.copy(), named.copy(objectTitle = "", objectSubtitle = "", imageUrl = ""))
    }

    @Test
    fun theScopeOfTheHomeWallIsAStableValue() {
        assertEquals("home", TIMELINE_HOME_SCOPE)
        assertTrue(TIMELINE_PAGE_SIZE > 0)
    }
}
