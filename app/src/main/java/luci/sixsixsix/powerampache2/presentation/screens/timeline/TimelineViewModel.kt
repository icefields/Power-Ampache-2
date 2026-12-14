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
package luci.sixsixsix.powerampache2.presentation.screens.timeline

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineFeed
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineActivitiesUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineFollowingUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUserProfileUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineUsersUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.ToggleTimelineFollowUseCase
import javax.inject.Inject

/**
 * The wall of the current user (their activity and the one of the users they follow),
 * or the wall of one user page. The user name comes from the navigation arguments; an
 * empty name is the page of the current user.
 */
@HiltViewModel
class TimelineViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getActivities: GetTimelineActivitiesUseCase,
    private val getUserProfile: GetTimelineUserProfileUseCase,
    private val getFollowing: GetTimelineFollowingUseCase,
    private val getFollowers: GetTimelineFollowersUseCase,
    private val toggleFollow: ToggleTimelineFollowUseCase,
    private val getUsers: GetTimelineUsersUseCase,
) : ViewModel() {

    private val username: String = savedStateHandle.get<String>(USERNAME_KEY).orEmpty()
    private val isOwnPage = username.isBlank()

    var state by mutableStateOf(
        TimelineState(scope = if (isOwnPage) TIMELINE_HOME_SCOPE else username.lowercase(), isOwnPage = isOwnPage)
    )
        private set

    init {
        loadProfile()
        loadLists()
        loadWall(since = 0L)
        loadUsers(offset = 0)
    }

    fun onEvent(event: TimelineEvent) {
        when (event) {
        TimelineEvent.Refresh -> loadWall(since = 0L)
        TimelineEvent.LoadMore -> {
            val since = TimelineFeed.sinceOf(state.activities)
            if (since != null && !state.isEndReached && !state.isFetchingMore) loadWall(since)
        }
        TimelineEvent.ToggleFollow -> state.user?.let { followOrUnfollow(it.username) }
        TimelineEvent.LoadUsers -> loadUsers(offset = 0)
        TimelineEvent.LoadMoreUsers -> if (!state.isUsersLoading && !state.isUsersEndReached) {
            loadUsers(offset = state.users.size)
        }
        is TimelineEvent.ToggleFollowFor -> followOrUnfollow(event.username)
        }
    }

    private fun loadProfile() = viewModelScope.launch {
        getUserProfile(username).collect { result ->
            if (result is Resource.Success) {
                result.data?.let { user -> state = state.copy(user = user) }
            } else if (result is Resource.Error) {
                state = state.copy(errorMessage = result.message.orEmpty())
            }
        }
    }

    /**
     * The lists of the page: who the user follows and who follows them. The list of
     * who the current user follows also says whether the user of this page is followed.
     */
    private fun loadLists() = viewModelScope.launch {
        launch {
            getFollowing(username).collect { result ->
                if (result is Resource.Success) {
                    val following = result.data.orEmpty()
                    state = state.copy(
                        following = following,
                        myFollowing = if (isOwnPage) following else state.myFollowing
                    )
                    nameFollowedUsers()
                }
            }
        }
        launch {
            getFollowers(username).collect { result ->
                if (result is Resource.Success) {
                    state = state.copy(followers = result.data.orEmpty())
                    nameFollowedUsers()
                }
            }
        }
        if (!isOwnPage) {
            launch {
                getFollowing("").collect { result ->
                    if (result is Resource.Success) {
                        state = state.copy(myFollowing = result.data.orEmpty())
                        nameFollowedUsers()
                    }
                }
            }
        }
    }

    /** a follow names the followed user by id only: the name comes from the lists of users */
    private fun nameFollowedUsers() {
        val names = (state.following + state.followers + state.myFollowing)
            .filter { it.username.isNotBlank() }
            .associateBy({ it.id }, { it.username })
        state = state.copy(
            activities = state.activities.map { activity ->
                if (activity.objectTitle.isNotBlank() || TimelineAction.fromRaw(activity.action) != TimelineAction.FOLLOW) activity
                else names[activity.objectId]?.let { name -> activity.withObject(name, "", "") } ?: activity
            }
        )
    }

    private fun loadWall(since: Long) = viewModelScope.launch {
        val sizeBefore = state.activities.size
        if (since > 0L) state = state.copy(isFetchingMore = true)
        getActivities(state.scope, username, fetchRemote = true, since = since).collect { result ->
            when (result) {
                is Resource.Success -> result.data?.let { wall ->
                    // a page that adds nothing is the end of the wall
                    state = state.copy(
                        activities = wall,
                        isLoading = false,
                        isFetchingMore = false,
                        isEndReached = since > 0L && wall.size == sizeBefore,
                        errorMessage = ""
                    )
                    nameFollowedUsers()
                }
                is Resource.Error -> state = state.copy(
                    isLoading = false, isFetchingMore = false, errorMessage = result.message.orEmpty()
                )
                is Resource.Loading -> if (since == 0L) state = state.copy(isLoading = result.isLoading)
            }
        }
    }

    private fun followOrUnfollow(username: String) = viewModelScope.launch {
        if (username.isBlank()) return@launch
        state = state.copy(isFollowLoading = true, userFollowLoading = username)
        toggleFollow(username).collect { result ->
            when (result) {
                is Resource.Success -> {
                    // the server only confirms the switch, so the current state comes from the list
                    state = state.copy(isFollowLoading = false, userFollowLoading = "")
                    loadMyFollowing()
                }
                is Resource.Error -> state = state.copy(
                    isFollowLoading = false, userFollowLoading = "", errorMessage = result.message.orEmpty()
                )
                is Resource.Loading -> Unit
            }
        }
    }

    private fun loadMyFollowing() = viewModelScope.launch {
        getFollowing("").collect { result ->
            if (result is Resource.Success) {
                state = state.copy(myFollowing = result.data.orEmpty())
                nameFollowedUsers()
            }
        }
    }

    /** one page of the users of the server; with an offset greater than zero the page is added to the list */
    private fun loadUsers(offset: Int) = viewModelScope.launch {
        state = state.copy(isUsersLoading = true)
        getUsers(offset, USERS_PAGE_SIZE).collect { result ->
            when (result) {
                is Resource.Success -> {
                    val page = result.data.orEmpty()
                    val known = if (offset == 0) emptyList() else state.users
                    state = state.copy(
                        users = (known + page).distinctBy { it.id.ifBlank { it.username.lowercase() } },
                        isUsersLoading = false,
                        isUsersEndReached = offset > 0 && page.isEmpty(),
                        errorMessage = ""
                    )
                }
                is Resource.Error -> state = state.copy(isUsersLoading = false, errorMessage = result.message.orEmpty())
                is Resource.Loading -> Unit
            }
        }
    }

    private companion object {
        const val USERNAME_KEY = "username"
        const val USERS_PAGE_SIZE = 50
    }
}
