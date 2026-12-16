/**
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

import luci.sixsixsix.powerampache2.domain.models.LiveStream
import luci.sixsixsix.powerampache2.domain.models.MediaKey
import luci.sixsixsix.powerampache2.domain.models.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** what the queue and the player read from a station */
class LiveStreamUITest {

    private val stream = LiveStream(
        id = "7", name = "Jazz", url = "https://server.example/stream",
        codec = "mp3", siteUrl = "https://jazz.example", catalog = "2"
    )

    @Test
    fun theNameIsTheTitleAndTheCodecIsWrittenUnderIt() {
        val item = stream.toLiveStreamUI()
        assertEquals("Jazz", item.title)
        assertEquals("mp3", item.subtitle)
        assertEquals("mp3 · https://jazz.example", item.details)
        assertTrue(item.isPlayable)
        assertFalse(item.isDownloaded)
        assertEquals(0, item.durationSec)
    }

    @Test
    fun aStationWithoutNameShowsItsSiteOrItsAddress() {
        assertEquals("https://jazz.example", stream.copy(name = "").toLiveStreamUI().title)
        assertEquals("https://server.example/stream", stream.copy(name = "", siteUrl = "").toLiveStreamUI().title)
    }

    @Test
    fun nothingIsWrittenUnderAStationWithoutCodecAndSite() {
        assertEquals("", stream.copy(codec = "", siteUrl = "").toLiveStreamUI().details)
        assertEquals("https://jazz.example", stream.copy(codec = "").toLiveStreamUI().details)
    }

    @Test
    fun aStationWithoutAddressCannotBePlayed() {
        assertFalse(stream.copy(url = "").toLiveStreamUI().isPlayable)
    }

    @Test
    fun aStationNeverPassesForASongOrAnEpisodeWithTheSameId() {
        val key = stream.toLiveStreamUI().key
        assertEquals(MediaKey(MediaType.LIVE_STREAM, "7"), key)
        assertEquals("ls-7", key.playerId)
        assertEquals(key, MediaKey.fromPlayerId("ls-7"))
        assertEquals(MediaKey(MediaType.SONG, "7"), MediaKey.fromPlayerId("7"))
        assertEquals(MediaKey(MediaType.PODCAST_EPISODE, "7"), MediaKey.fromPlayerId("pe-7"))
    }

    @Test
    fun theTypeOfTheStreamComesFromTheCodec() {
        assertEquals("audio/mpeg", stream.toLiveStreamUI().mimeType())
        assertEquals("application/ogg", stream.copy(codec = " OGG ").toLiveStreamUI().mimeType())
        assertEquals("application/ogg", stream.copy(codec = "vorbis").toLiveStreamUI().mimeType())
        assertEquals("audio/ogg", stream.copy(codec = "opus").toLiveStreamUI().mimeType())
        assertEquals("audio/aac", stream.copy(codec = "aac").toLiveStreamUI().mimeType())
        assertEquals("audio/flac", stream.copy(codec = "flac").toLiveStreamUI().mimeType())
        assertEquals("audio/mp4", stream.copy(codec = "alac").toLiveStreamUI().mimeType())
    }

    @Test
    fun theDetailsShowWhatTheServerGave() {
        // the website is not in these rows: it is shown as a link
        assertEquals(
            listOf(
                "Codec" to "mp3",
                "Address" to "https://server.example/stream",
                "Catalog" to "2"
            ),
            stream.toLiveStreamUI().infoRows("Codec", "Address", "Catalog")
        )
    }

    @Test
    fun aDetailTheServerLeftOutHasNoRow() {
        assertEquals(
            listOf("Address" to "https://server.example/stream"),
            stream.copy(codec = "", catalog = "").toLiveStreamUI().infoRows("Codec", "Address", "Catalog")
        )
    }

    @Test
    fun aStationWithNothingButItsAddressStillShowsThat() {
        assertEquals(listOf("Address" to "https://server.example/stream"), LiveStream(id = "7", url = "https://server.example/stream").toLiveStreamUI().infoRows("Codec", "Address", "Catalog"))
    }

    @Test
    fun anUnknownCodecLeavesTheTypeToThePlayer() {
        assertNull(stream.copy(codec = "").toLiveStreamUI().mimeType())
        assertNull(stream.copy(codec = "weird").toLiveStreamUI().mimeType())
    }
}
