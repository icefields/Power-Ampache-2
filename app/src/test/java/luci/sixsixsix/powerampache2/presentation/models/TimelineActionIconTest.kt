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

package luci.sixsixsix.powerampache2.presentation.models

import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Test

/** the small picture beside an entry, one for each kind of action */
class TimelineActionIconTest {

    private fun entry(action: String) = TimelineActivity(
        id = "1", date = 10, action = action, objectType = "song", objectId = "9", user = TimelineUser("u", "user")
    )

    @Test
    fun eachActionOfTheServerHasItsOwnPicture() {
        assertEquals(TimelineActionIcon.NOTE, entry("play").actionIcon())
        assertEquals(TimelineActionIcon.HEART, entry("userflag").actionIcon())
        assertEquals(TimelineActionIcon.STAR, entry("rating").actionIcon())
        assertEquals(TimelineActionIcon.FOLLOW, entry("follow").actionIcon())
        assertEquals(TimelineActionIcon.COMMENT, entry("shout").actionIcon())
        assertEquals(TimelineActionIcon.UPLOAD, entry("upload").actionIcon())
    }

    @Test
    fun everyKindOfActionHasADifferentPicture() {
        val pictures = TimelineAction.entries.map { it.icon() }
        assertEquals(pictures.size, pictures.toSet().size)
        assertEquals(TimelineActionIcon.entries.size, pictures.toSet().size)
    }

    @Test
    fun anActionTheAppDoesNotKnowGetsTheQuestionMark() {
        assertEquals(TimelineActionIcon.OTHER, entry("somethingnew").actionIcon())
        assertEquals(TimelineActionIcon.OTHER, entry("").actionIcon())
    }

    @Test
    fun theNameIsReadWithoutLookingAtCapitalLetters() {
        assertEquals(TimelineActionIcon.HEART, entry("UserFlag").actionIcon())
    }

    @Test
    fun thePictureDoesNotDependOnTheObject() {
        assertEquals(TimelineActionIcon.HEART, entry("userflag").copy(objectType = "album").actionIcon())
        assertEquals(TimelineActionIcon.NOTE, entry("play").copy(objectType = "video").actionIcon())
    }
}
