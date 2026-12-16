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
package luci.sixsixsix.powerampache2.data.remote.datasource

import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import com.google.gson.Gson
import luci.sixsixsix.powerampache2.data.remote.dto.LiveStreamDto
import luci.sixsixsix.powerampache2.data.remote.dto.LiveStreamResponse
import luci.sixsixsix.powerampache2.data.remote.dto.LiveStreamsResponse
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** the calls of the server for the radio stations and their parameters */
class LiveStreamsRemoteDataSourceImplTest {

    private val api = mockk<MainNetwork>()
    private val dataSource = LiveStreamsRemoteDataSourceImpl(api)
    private val stream = LiveStream(
        id = "7", name = "Jazz", url = "https://server.example/stream",
        codec = "mp3", siteUrl = "https://jazz.example", catalog = "2"
    )
    private val dto = LiveStreamDto(
        id = "7", name = "Jazz", url = "https://server.example/stream",
        codec = "mp3", catalog = "2", siteUrl = "https://jazz.example"
    )

    @Test
    fun theListIsAskedForWithTheGivenTextAndPaging() = runTest {
        coEvery { api.getLiveStreams("token1", "jazz", 1, 30, 10) } returns LiveStreamsResponse(listOf(dto))
        assertEquals(listOf(stream), dataSource.getLiveStreams("token1", filter = "jazz", exact = true, offset = 30, limit = 10))
    }

    @Test
    fun withoutAGivenTextNothingIsFiltered() = runTest {
        coEvery { api.getLiveStreams("token1", null, 0, 0, 0) } returns LiveStreamsResponse(listOf(dto))
        assertEquals(listOf(stream), dataSource.getLiveStreams("token1"))
    }

    @Test
    fun oneStationIsAskedForByItsId() = runTest {
        coEvery { api.getLiveStream("token1", "7") } returns LiveStreamResponse(dto)
        assertEquals(stream, dataSource.getLiveStream("token1", "7"))
    }

    @Test
    fun aStationThatIsNotThereIsNull() = runTest {
        coEvery { api.getLiveStream("token1", "8") } returns LiveStreamResponse(null)
        assertNull(dataSource.getLiveStream("token1", "8"))
    }

    @Test
    fun aRefusedAnswerThrowsTheErrorOfTheServer() = runTest {
        val refused: LiveStreamsResponse = Gson().fromJson(
            """{"error":{"errorAction":"live_streams","errorCode":"401","errorMessage":"Session Expired","errorType":"account"}}""",
            LiveStreamsResponse::class.java
        )
        coEvery { api.getLiveStreams("token1", null, 0, 0, 0) } returns refused
        try {
            dataSource.getLiveStreams("token1")
            fail("a refused answer must throw")
        } catch (e: MusicException) {
            assertTrue(e.musicError.errorMessage == "Session Expired")
        }
    }
}
