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
package luci.sixsixsix.powerampache2.domain.usecase.livestreams

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.LiveStreamsRepository
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** every argument of the use cases reaches the repository */
class LiveStreamsUseCasesTest {

    private val stream = LiveStream(id = "7", name = "Jazz", url = "https://server.example/stream", codec = "mp3")

    /** writes down every call and answers with fixed values */
    private class FakeRepository : LiveStreamsRepository {
        val calls = mutableListOf<String>()
        override suspend fun getLiveStreams(filter: String?, exact: Boolean): Flow<Resource<List<LiveStream>>> {
            calls += "streams:$filter:$exact"
            return flow { emit(Resource.Success(listOf(LiveStream(id = "7", name = "Jazz")))) }
        }

        override suspend fun getLiveStream(id: String): Flow<Resource<LiveStream>> {
            calls += "stream:$id"
            return flow { emit(Resource.Success(LiveStream(id = id, name = "Jazz"))) }
        }
    }

    @Test
    fun theListAndItsArgumentsReachTheRepository() = runTest {
        val repository = FakeRepository()
        val streams = GetLiveStreamsUseCase(repository)(filter = "jazz", exact = true).toList()
            .filterIsInstance<Resource.Success<List<LiveStream>>>().first().data
        assertEquals(listOf("streams:jazz:true"), repository.calls)
        assertEquals("Jazz", streams?.first()?.name)
    }

    @Test
    fun withoutArgumentsTheListIsNotFiltered() = runTest {
        val repository = FakeRepository()
        GetLiveStreamsUseCase(repository)().toList()
        assertEquals(listOf("streams:null:false"), repository.calls)
    }

    @Test
    fun theIdOfOneStationReachesTheRepository() = runTest {
        val repository = FakeRepository()
        val stream = GetLiveStreamUseCase(repository)("7").toList().filterIsInstance<Resource.Success<LiveStream>>().first().data
        assertEquals(listOf("stream:7"), repository.calls)
        assertEquals("7", stream?.id)
        assertTrue(stream?.url?.isEmpty() == true)
    }
}
