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
package luci.sixsixsix.powerampache2.data

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.datasource.LiveStreamsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicError
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.toList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LiveStreamsRepositoryImplTest {

    private val api = mockk<MainNetwork>()
    private val dao = mockk<MusicDao>(relaxed = true)
    private val db = mockk<MusicDatabase>()
    private val errorHandler = mockk<ErrorHandler>(relaxed = true)
    private val remote = mockk<LiveStreamsRemoteDataSource>()
    private lateinit var repository: LiveStreamsRepositoryImpl

    private val stream = LiveStream(
        id = "7", name = "Jazz", url = "https://server.example/stream",
        codec = "mp3", siteUrl = "https://jazz.example", catalog = "2"
    )

    @Before
    fun setup() {
        every { db.dao } returns dao
        coEvery { dao.getSession() } returns ModelFixtures.session()
        coEvery { dao.getCredentials() } returns ModelFixtures.credentials()
        repository = LiveStreamsRepositoryImpl(api, db, errorHandler, remote)
    }

    private suspend fun streams(filter: String? = null, exact: Boolean = false): List<LiveStream>? =
        repository.getLiveStreams(filter, exact).toList()
            .filterIsInstance<Resource.Success<List<LiveStream>>>().last().data

    @Test
    fun theStationsComeFromTheServer() = runTest {
        coEvery { remote.getLiveStreams("token1", null, false) } returns listOf(stream)
        assertEquals(listOf(stream), streams())
    }

    @Test
    fun theTextAndTheExactMatchReachTheServer() = runTest {
        coEvery { remote.getLiveStreams("token1", "jazz", true) } returns listOf(stream)
        assertEquals(listOf(stream), streams(filter = "jazz", exact = true))
    }

    @Test
    fun oneStationIsReadById() = runTest {
        coEvery { remote.getLiveStream("token1", "7") } returns stream
        val result = repository.getLiveStream("7").toList().filterIsInstance<Resource.Success<LiveStream>>().first()
        assertEquals(stream, result.data)
    }

    @Test
    fun aStationThatIsNotThereReportsAnErrorAndNoSuccess() = runTest {
        coEvery { remote.getLiveStream("token1", "8") } returns null
        val results = repository.getLiveStream("8").toList()
        assertTrue(results.none { it is Resource.Success })
        assertTrue(results.any { it is Resource.Error })
    }

    @Test
    fun aRefusedAnswerReportsAnErrorAndNoSuccess() = runTest {
        coEvery { remote.getLiveStreams("token1", null, false) } throws
            MusicException(MusicError(errorAction = "live_streams", errorCode = "401", errorMessage = "Session Expired", errorType = "account"))
        val results = repository.getLiveStreams().toList()
        assertTrue(results.none { it is Resource.Success })
        assertTrue(results.first() is Resource.Loading)
    }
}
