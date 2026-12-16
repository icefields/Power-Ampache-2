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

import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** the reading of the answers of the server for the radio stations */
class LiveStreamDtoTest {

    private val gson = Gson()
    private val stream = LiveStream(
        id = "7", name = "Jazz", url = "https://server.example/stream",
        codec = "mp3", siteUrl = "https://jazz.example", catalog = "2"
    )

    @Test
    fun theListIsReadWithEveryField() {
        val answer = """{"live_stream":[{"id":"7","name":"Jazz","url":"https://server.example/stream","codec":"mp3","catalog":"2","site_url":"https://jazz.example"}]}"""
        assertEquals(listOf(stream), gson.fromJson(answer, LiveStreamsResponse::class.java).validated().toLiveStreams())
    }

    @Test
    fun anEmptyListOrAListThatIsNotThereGivesNoStream() {
        assertEquals(0, gson.fromJson("""{"live_stream":[]}""", LiveStreamsResponse::class.java).toLiveStreams().size)
        assertEquals(0, gson.fromJson("{}", LiveStreamsResponse::class.java).toLiveStreams().size)
    }

    @Test
    fun theFieldsTheServerLeavesOutAreEmpty() {
        assertEquals(LiveStream(id = "7"), gson.fromJson("""{"live_stream":[{"id":"7"}]}""", LiveStreamsResponse::class.java).toLiveStreams().first())
    }

    @Test
    fun oneStationIsRead() {
        val answer = """{"live_stream":{"id":"7","name":"Jazz","url":"https://server.example/stream","codec":"mp3","catalog":"2","site_url":"https://jazz.example"}}"""
        assertEquals(stream, gson.fromJson(answer, LiveStreamResponse::class.java).validated().toLiveStream())
    }

    @Test
    fun aStationThatIsNotThereIsNull() {
        assertNull(gson.fromJson("""{"live_stream":null}""", LiveStreamResponse::class.java).toLiveStream())
        assertNull(gson.fromJson("{}", LiveStreamResponse::class.java).toLiveStream())
    }

    @Test
    fun aRefusedAnswerThrowsTheErrorOfTheServer() {
        val answer = """{"error":{"errorCode":"401","errorMessage":"Session Expired","errorType":"account"}}"""
        try {
            gson.fromJson(answer, LiveStreamsResponse::class.java).validated()
            fail("a refused answer must throw")
        } catch (e: MusicException) {
            assertTrue(e.musicError.errorMessage == "Session Expired")
            assertTrue(e.musicError.errorType == "account")
        }
    }
}
