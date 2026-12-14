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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowingUseCase
import javax.inject.Inject

/** loads the list of a user page once: who they follow, or who follows them */
@HiltViewModel
class TimelineUserListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getFollowing: GetTimelineFollowingUseCase,
    private val getFollowers: GetTimelineFollowersUseCase,
) : ViewModel() {
    private val _users = MutableStateFlow<List<TimelineUser>>(emptyList())
    val users: StateFlow<List<TimelineUser>> = _users.asStateFlow()

    init {
        val username = savedStateHandle.get<String>(USERNAME_KEY).orEmpty()
        val listType = savedStateHandle.get<String>(LIST_TYPE_KEY)
        viewModelScope.launch {
            val useCase = if (listType == LIST_FOLLOWERS) getFollowers(username) else getFollowing(username)
            useCase.collect { result ->
                if (result is Resource.Success) _users.value = result.data.orEmpty()
            }
        }
    }

    private companion object {
        const val USERNAME_KEY = "username"
        const val LIST_TYPE_KEY = "listType"
        const val LIST_FOLLOWERS = "followers"
    }
}
