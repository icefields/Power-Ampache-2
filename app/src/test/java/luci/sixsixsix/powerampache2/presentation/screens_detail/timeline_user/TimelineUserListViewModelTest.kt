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
package luci.sixsixsix.powerampache2.presentation.screens_detail.timeline_user

import androidx.lifecycle.SavedStateHandle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowingUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUserProfileUseCase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class TimelineUserListViewModelTest {

    private val getFollowing = mockk<GetTimelineFollowingUseCase>()
    private val getFollowers = mockk<GetTimelineFollowersUseCase>()
    private val getUserProfile = mockk<GetTimelineUserProfileUseCase>()

    @Before
    fun setup() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theFollowingListLoadsWhoTheUserFollows() = runTest {
        coEvery { getFollowing("bob") } returns flowOf(Resource.Success(listOf(TimelineUser("3", "ann"))))
        val viewModel = TimelineUserListViewModel(
            SavedStateHandle(mapOf("username" to "bob", "listType" to "following")), getFollowing, getFollowers, getUserProfile
        )
        assertEquals(listOf("ann"), viewModel.users.value.map { it.username })
        coVerify(exactly = 0) { getFollowers(any()) }
    }

    @Test
    fun theFollowersListLoadsWhoFollowsTheUser() = runTest {
        coEvery { getFollowers("bob") } returns flowOf(Resource.Success(listOf(TimelineUser("4", "bo"))))
        val viewModel = TimelineUserListViewModel(
            SavedStateHandle(mapOf("username" to "bob", "listType" to "followers")), getFollowing, getFollowers, getUserProfile
        )
        assertEquals(listOf("bo"), viewModel.users.value.map { it.username })
        coVerify(exactly = 0) { getFollowing(any()) }
    }

    @Test
    fun thePictureOfEachUserIsAskedForOnce() = runTest {
        coEvery { getFollowing("bob") } returns flowOf(Resource.Success(listOf(TimelineUser("3", "ann"))))
        coEvery { getUserProfile("ann") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "3", username = "ann", art = "https://server/ann")))
        val viewModel = TimelineUserListViewModel(
            SavedStateHandle(mapOf("username" to "bob", "listType" to "following")), getFollowing, getFollowers, getUserProfile
        )
        viewModel.loadPicture("3", "ann")
        viewModel.loadPicture("3", "ann")
        assertEquals("https://server/ann", viewModel.pictures.value["3"])
        coVerify(exactly = 1) { getUserProfile("ann") }
    }

    @Test
    fun aUserWithoutAPictureIsNotAskedForAgain() = runTest {
        coEvery { getFollowers("bob") } returns flowOf(Resource.Success(listOf(TimelineUser("4", "bo"))))
        coEvery { getUserProfile("bo") } returns flowOf(Resource.Success(User(serverUrl = "https://ampache.example.com", id = "4", username = "bo")))
        val viewModel = TimelineUserListViewModel(
            SavedStateHandle(mapOf("username" to "bob", "listType" to "followers")), getFollowing, getFollowers, getUserProfile
        )
        assertNull(viewModel.pictures.value["4"])
        viewModel.loadPicture("4", "bo")
        viewModel.loadPicture("4", "bo")
        assertEquals("", viewModel.pictures.value["4"])
        coVerify(exactly = 1) { getUserProfile("bo") }
    }
}
