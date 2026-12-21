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
import org.junit.Test

class TimelineEnumsTest {

    @Test
    fun theActionsOfTheServerAreKnown() {
        assertEquals(TimelineAction.PLAY, TimelineAction.fromRaw("play"))
        assertEquals(TimelineAction.RATING, TimelineAction.fromRaw("rating"))
        assertEquals(TimelineAction.LIKE, TimelineAction.fromRaw("userflag"))
        assertEquals(TimelineAction.FOLLOW, TimelineAction.fromRaw("follow"))
        assertEquals(TimelineAction.SHOUT, TimelineAction.fromRaw("shout"))
        assertEquals(TimelineAction.UPLOAD, TimelineAction.fromRaw("upload"))
    }

    @Test
    fun anUnknownActionIsNotMistakenForAKnownOne() {
        assertEquals(TimelineAction.UNKNOWN, TimelineAction.fromRaw("new_action_of_a_new_server"))
        assertEquals(TimelineAction.UNKNOWN, TimelineAction.fromRaw(null))
        assertEquals(TimelineAction.UNKNOWN, TimelineAction.fromRaw(""))
    }

    @Test
    fun actionAndTypeNamesIgnoreCaseAndBlanks() {
        assertEquals(TimelineAction.PLAY, TimelineAction.fromRaw(" PLAY "))
        assertEquals(TimelineObjectType.PODCAST_EPISODE, TimelineObjectType.fromRaw("Podcast_Episode"))
    }

    @Test
    fun theObjectTypesOfTheServerAreKnown() {
        assertEquals(TimelineObjectType.SONG, TimelineObjectType.fromRaw("song"))
        assertEquals(TimelineObjectType.ALBUM, TimelineObjectType.fromRaw("album"))
        assertEquals(TimelineObjectType.ARTIST, TimelineObjectType.fromRaw("artist"))
        assertEquals(TimelineObjectType.VIDEO, TimelineObjectType.fromRaw("video"))
        assertEquals(TimelineObjectType.USER, TimelineObjectType.fromRaw("user"))
    }

    @Test
    fun anUnknownObjectTypeIsNotMistakenForAKnownOne() {
        assertEquals(TimelineObjectType.OTHER, TimelineObjectType.fromRaw("playlist"))
        assertEquals(TimelineObjectType.OTHER, TimelineObjectType.fromRaw(null))
    }
}
