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
 *
 */

package luci.sixsixsix.powerampache2.presentation.screens.timeline

import luci.sixsixsix.powerampache2.common.TIMELINE_POLLING_INTERVAL_SECS
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** the picture a user shows on the wall and in the lists */
class TimelineStateTest {

    private val me = User(serverUrl = "https://ampache.example.com", id = "1", username = "me", art = "https://server/me")
    private val ann = TimelineUser("7", "ann")

    @Test
    fun thePictureOfTheUserOfThePageIsTheOneOfTheirProfile() {
        assertEquals("https://server/me", TimelineState(user = me).pictureOf(TimelineUser("1", "me")))
    }

    @Test
    fun thePictureOfAnotherUserIsTheOneThatWasLearnedForThem() {
        val state = TimelineState(user = me, userPictures = mapOf("7" to "https://server/ann"))
        assertEquals("https://server/ann", state.pictureOf(ann))
    }

    @Test
    fun aUserWithoutAPictureHasNone() {
        assertNull(TimelineState(user = me).pictureOf(ann))
        assertNull(TimelineState(user = me, userPictures = mapOf("7" to "")).pictureOf(ann))
        assertNull(TimelineState(user = User(serverUrl = "https://ampache.example.com", id = "1", username = "me")).pictureOf(TimelineUser("1", "me")))
    }

    @Test
    fun thePictureOfOneUserIsNotShownForAnotherWithTheSameName() {
        val state = TimelineState(user = me, userPictures = mapOf("7" to "https://server/ann"))
        assertNull(state.pictureOf(TimelineUser("8", "ann")))
    }

    @Test
    fun onlyTheUserOfTheSessionIsMe() {
        assertTrue(TimelineState(sessionUsername = "me").isMe("me"))
        assertTrue(TimelineState(sessionUsername = "me").isMe("ME"))
        assertFalse(TimelineState(sessionUsername = "me").isMe("ann"))
        assertFalse(TimelineState(user = me).isMe("me"))
        assertFalse(TimelineState(sessionUsername = "me").isMe(""))
    }

    @Test
    fun thePageOfTheUserOfTheSessionOffersNoFollow() {
        // the wall of the current user
        assertFalse(TimelineState(user = me).canFollowOnThisPage())
        // the page of that same user, opened from the users list
        assertFalse(TimelineState(scope = "me", isOwnPage = false, user = me, sessionUsername = "me").canFollowOnThisPage())
        // the page of another user
        assertTrue(
            TimelineState(scope = "ann", isOwnPage = false, user = User(serverUrl = "https://ampache.example.com", id = "7", username = "ann"), sessionUsername = "me").canFollowOnThisPage()
        )
    }

    @Test
    fun thePageIsPolledEverySixtySecondsByDefault() {
        assertEquals(TIMELINE_POLLING_INTERVAL_SECS, TimelineState().pollingIntervalSecs)
        assertEquals(60, TimelineState().pollingIntervalSecs)
    }

    @Test
    fun theIntervalFollowsTheConfigurationOfTheApp() {
        val state = TimelineState(pollingIntervalSecs = 0)
        assertEquals(0, state.pollingIntervalSecs)
        assertEquals(45, state.copy(pollingIntervalSecs = 45).pollingIntervalSecs)
        assertEquals(0, state.copy(activities = emptyList()).pollingIntervalSecs)
    }

    @Test
    fun aPageOfTheWallHasFiftyEntriesByDefault() {
        assertEquals(TIMELINE_PAGE_SIZE, TimelineState().pageSize)
        assertEquals(50, TimelineState().pageSize)
        assertEquals(25, TimelineState().copy(pageSize = 25).pageSize)
    }
}
