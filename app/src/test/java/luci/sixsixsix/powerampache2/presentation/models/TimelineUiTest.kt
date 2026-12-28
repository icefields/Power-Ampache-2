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
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun theSongRowKnowsItsArtist() {
        val song = entry("song").copy(artistId = "7").toSongUI()
        assertEquals("7", song?.artist?.id)
    }

    @Test
    fun anEntryNeedsALookupWhileItHasNoNameOrItsSongHasNoArtist() {
        assertTrue(entry("song", title = "").needsObject())
        assertTrue(entry("song").needsObject())
        assertFalse(entry("song").copy(albumId = "8", artistId = "7").needsObject())
        assertFalse(entry("album").needsObject())
        assertTrue(entry("album", title = "").needsObject())
    }

    @Test
    fun theDayAndTheTimeFollowTheLanguageAndTheChoiceOfHours() {
        val utc = ZoneId.of("UTC")
        val evening = LocalDateTime.of(2026, 12, 14, 21, 4).toEpochSecond(ZoneOffset.UTC)
        // the language orders the date, the choice of the device orders the hours
        assertEquals("Dec 14, 2026 9:04 PM", formatTimelineDateTime(evening, is24Hour = false, Locale.US, utc))
        assertEquals("Dec 14, 2026 21:04", formatTimelineDateTime(evening, is24Hour = true, Locale.US, utc))
        // British English writes the half of the day in lower case
        assertEquals("14 Dec 2026 9:04 pm", formatTimelineDateTime(evening, is24Hour = false, Locale.UK, utc))
        assertEquals("14 Dec 2026 21:04", formatTimelineDateTime(evening, is24Hour = true, Locale.UK, utc))
        assertEquals("14.12.2026 21:04", formatTimelineDateTime(evening, is24Hour = true, Locale.GERMANY, utc))
    }

    @Test
    fun theDayFollowsTheZoneGivenWhateverTheZoneOfTheMachine() {
        // 20:00 UTC on the 30th of October is already the 31st in Taipei and still the 30th in Honolulu
        val evening = LocalDateTime.of(2026, 10, 30, 20, 0).toEpochSecond(ZoneOffset.UTC)
        assertEquals("Oct 31, 2026 4:00 AM", formatTimelineDateTime(evening, is24Hour = false, Locale.US, ZoneId.of("Asia/Taipei")))
        assertEquals("Oct 30, 2026 10:00 AM", formatTimelineDateTime(evening, is24Hour = false, Locale.US, ZoneId.of("Pacific/Honolulu")))
    }

    @Test
    fun anUnknownDateGivesNoText() {
        assertEquals("", formatTimelineDateTime(0L, is24Hour = true))
        assertEquals("", formatTimelineDateTime(-1L, is24Hour = false))
    }

    @Test
    fun theMorningAndTheAfternoonAreToldApartWithTwelveHours() {
        val utc = ZoneId.of("UTC")
        val morning = LocalDateTime.of(2026, 12, 14, 9, 4).toEpochSecond(ZoneOffset.UTC)
        assertTrue(formatTimelineDateTime(morning, is24Hour = false, Locale.US, utc).endsWith("AM"))
        assertTrue(formatTimelineDateTime(morning, is24Hour = true, Locale.US, utc).endsWith("09:04"))
    }
}
