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

import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** the picture a user shows on the wall and in the lists */
class TimelineStateTest {

    private val me = User(id = "1", username = "me", art = "https://server/me")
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
        assertNull(TimelineState(user = User(id = "1", username = "me")).pictureOf(TimelineUser("1", "me")))
    }

    @Test
    fun thePictureOfOneUserIsNotShownForAnotherWithTheSameName() {
        val state = TimelineState(user = me, userPictures = mapOf("7" to "https://server/ann"))
        assertNull(state.pictureOf(TimelineUser("8", "ann")))
    }
}
