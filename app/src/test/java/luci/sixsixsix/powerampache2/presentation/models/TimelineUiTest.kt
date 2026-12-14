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
package luci.sixsixsix.powerampache2.presentation.models

import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineUiTest {

    private fun entry(type: String, objectId: String = "9", title: String = "Song", action: String = "play") =
        TimelineActivity(
            id = "1", date = 10, action = action, objectType = type, objectId = objectId,
            user = TimelineUser("u", "user"), objectTitle = title, objectSubtitle = "Artist", imageUrl = "art"
        )

    @Test
    fun aNamedSongBecomesASongRow() {
        val song = entry("song").toSongUI()
        assertNotNull(song)
        assertEquals("9", song?.mediaId)
        assertEquals("Song", song?.title)
        assertEquals("Artist", song?.artist?.name)
        assertEquals("art", song?.imageUrl)
    }

    @Test
    fun aNamelessSongOrAnotherObjectIsNotASongRow() {
        assertNull(entry("song", title = "").toSongUI())
        assertNull(entry("album").toSongUI())
        assertNull(entry("video").toSongUI())
    }

    @Test
    fun theSongsOfTheWallKeepTheOrderOfTheWall() {
        val wall = listOf(entry("song", "1"), entry("album", "2"), entry("song", "3", title = ""))
        assertEquals(listOf("1"), wall.songsOfWall().map { it.mediaId })
    }

    @Test
    fun songsAlbumsArtistsAndNamedUsersOpen() {
        assertTrue(entry("song").openTarget() is TimelineOpenTarget.PlaySong)
        assertEquals(TimelineOpenTarget.OpenAlbum("9"), entry("album").openTarget())
        assertEquals(TimelineOpenTarget.OpenArtist("9"), entry("artist").openTarget())
        assertEquals(TimelineOpenTarget.OpenUser("ann"), entry("user", "2", "ann", action = "follow").openTarget())
    }

    @Test
    fun whatHasNoPageDoesNotOpen() {
        assertEquals(TimelineOpenTarget.None, entry("song", title = "").openTarget())
        assertEquals(TimelineOpenTarget.None, entry("video").openTarget())
        assertEquals(TimelineOpenTarget.None, entry("podcast_episode").openTarget())
        assertEquals(TimelineOpenTarget.None, entry("user", "2", "", action = "follow").openTarget())
    }

    @Test
    fun anUnknownDateIsNotShownAndAKnownOneIs() {
        assertNull(formatTimelineDate(0))
        assertNull(formatTimelineDate(-1))
        assertTrue(formatTimelineDate(1700000000)?.isNotBlank() == true)
    }

    @Test
    fun theSongRowKnowsItsAlbumAndItsYear() {
        val song = entry("song").copy(albumId = "8", albumName = "Album", year = 1999).toSongUI()
        assertEquals("Album", song?.album?.name)
        assertEquals("8", song?.album?.id)
        assertEquals(1999, song?.year)
    }
}
