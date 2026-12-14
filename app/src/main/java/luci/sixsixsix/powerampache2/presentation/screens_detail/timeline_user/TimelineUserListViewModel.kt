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
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUserProfileUseCase
import javax.inject.Inject

/** loads the list of a user page once: who they follow, or who follows them */
@HiltViewModel
class TimelineUserListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getFollowing: GetTimelineFollowingUseCase,
    private val getFollowers: GetTimelineFollowersUseCase,
    private val getUserProfile: GetTimelineUserProfileUseCase,
) : ViewModel() {
    private val _users = MutableStateFlow<List<TimelineUser>>(emptyList())
    val users: StateFlow<List<TimelineUser>> = _users.asStateFlow()

    private val _pictures = MutableStateFlow<Map<String, String>>(emptyMap())
    /** the picture of a user by their id; blank when the user has none */
    val pictures: StateFlow<Map<String, String>> = _pictures.asStateFlow()
    private val picturesAsked = mutableSetOf<String>()

    /**
     * The picture of a user. The server sends it with the profile only, not with a list,
     * so every user shown is asked for once.
     */
    fun loadPicture(userId: String, username: String) = viewModelScope.launch {
        if (userId.isBlank() || username.isBlank()) return@launch
        if (userId in _pictures.value || !picturesAsked.add(userId)) return@launch
        getUserProfile(username).collect { result ->
            when (result) {
                is Resource.Success -> result.data?.let { user ->
                    _pictures.value = _pictures.value + (userId to user.art)
                }
                // a failed request may be asked for again
                is Resource.Error -> picturesAsked.remove(userId)
                is Resource.Loading -> Unit
            }
        }
    }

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
