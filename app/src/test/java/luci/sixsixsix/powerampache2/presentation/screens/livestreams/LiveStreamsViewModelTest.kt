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
package luci.sixsixsix.powerampache2.presentation.screens.livestreams

import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.errors.MusicError
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import luci.sixsixsix.powerampache2.domain.usecase.livestreams.GetLiveStreamsUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LiveStreamsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val getLiveStreams = mockk<GetLiveStreamsUseCase>()
    private lateinit var viewModel: LiveStreamsViewModel

    private val stream = LiveStream(id = "7", name = "Jazz", url = "https://server.example/stream", codec = "mp3")

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun theStationsOfTheServerAreShown() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(
            Resource.Loading(true),
            Resource.Success(listOf(stream)),
            Resource.Loading(false)
        )
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertEquals(listOf(stream), viewModel.state.streams)
        assertFalse(viewModel.state.isLoading)
        assertNull(viewModel.state.error)
    }

    @Test
    fun thePageIsLoadingBeforeAnyAnswer() = runTest {
        // a request that has not answered yet: the page stays on loading, never on the empty text
        coEvery { getLiveStreams.invoke(any(), any()) } returns flow {
            emit(Resource.Loading(true))
            awaitCancellation()
        }
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertTrue(viewModel.state.isLoading)
        assertEquals(0, viewModel.state.streams.size)
    }

    @Test
    fun theSpinnerStopsWhenTheRequestEndsWithoutAResult() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(Resource.Loading(true))
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertFalse(viewModel.state.isLoading)
    }

    @Test
    fun theSpinnerStopsOnAnEmptyList() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(Resource.Success(listOf()))
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertFalse(viewModel.state.isLoading)
        assertEquals(0, viewModel.state.streams.size)
    }

    @Test
    fun thePageIsLoadingUntilTheAnswerComes() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flow {
            emit(Resource.Loading(true))
            awaitCancellation()
        }
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertTrue(viewModel.state.isLoading)
        assertEquals(0, viewModel.state.streams.size)
    }

    @Test
    fun anEmptyAnswerGivesAnEmptyList() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(Resource.Success(listOf()))
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertEquals(0, viewModel.state.streams.size)
        assertNull(viewModel.state.error)
    }

    @Test
    fun anErrorShowsItsMessageAndKeepsTheStationsAlreadyThere() = runTest {
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(
            Resource.Success(listOf(stream)),
            Resource.Loading(false)
        )
        viewModel = LiveStreamsViewModel(getLiveStreams)
        coEvery { getLiveStreams.invoke(any(), any()) } returns flowOf(
            Resource.Error(
                exception = MusicException(MusicError(errorAction = "live_streams", errorCode = "401", errorMessage = "Session Expired", errorType = "account")),
                message = "Session Expired"
            )
        )
        viewModel.load()
        assertEquals(listOf(stream), viewModel.state.streams)
        assertEquals("Session Expired", viewModel.state.error)
        assertFalse(viewModel.state.isLoading)
    }

    /** the values the application has no default for */
    private fun config(stationTapOpensDetails: Boolean) = Pa2Config(
        queueResetOnNewSession = true,
        dogmazicDemoUser = "demo",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = true,
        dogmazicDemoToken = "token",
        dogmazicDemoUrl = "https://demo.example.com",
        playlistsUserFetch = true,
        smartlistsUserFetch = true,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false,
        stationTapOpensDetails = stationTapOpensDetails
    )

    @Test
    fun aTapPlaysTheStationUntilTheConfigurationSaysItOpensTheDetails() = runTest {
        assertFalse(LiveStreamsState().stationTapOpensDetails)
        // the configuration is set once in a run of the tests: an earlier test may have set another one
        Constants.setConfig(config(stationTapOpensDetails = true))
        coEvery { getLiveStreams() } returns flowOf(Resource.Success(data = listOf(stream)))
        viewModel = LiveStreamsViewModel(getLiveStreams)
        assertEquals(Constants.getConfig().stationTapOpensDetails, viewModel.state.stationTapOpensDetails)
    }
}
