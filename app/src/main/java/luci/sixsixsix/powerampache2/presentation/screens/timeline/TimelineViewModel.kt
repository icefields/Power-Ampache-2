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
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineFeed
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.usecase.timeline.CompleteTimelineObjectUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.GetTimelineActivitiesUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.TimelineActivitiesFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.timeline.TimelineSessionUsernameUseCase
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
    private val completeObject: CompleteTimelineObjectUseCase,
    private val getSessionUsername: TimelineSessionUsernameUseCase,
    private val getActivitiesFlow: TimelineActivitiesFlowUseCase,
    private val getUserProfile: GetTimelineUserProfileUseCase,
    private val getFollowing: GetTimelineFollowingUseCase,
    private val getFollowers: GetTimelineFollowersUseCase,
    private val toggleFollow: ToggleTimelineFollowUseCase,
    private val getUsers: GetTimelineUsersUseCase,
) : ViewModel() {

    private val username: String = savedStateHandle.get<String>(USERNAME_KEY).orEmpty()
    private val isOwnPage = username.isBlank()

    /** the time of the clock, replaced in the tests */
    internal var now: () -> Long = System::currentTimeMillis
    private var lastLoadAtMillis = 0L
    /** whether "show more" added entries to the wall since it was last read from the start */
    private var isWallExtended = false
    private var isWallLoading = false

    var state by mutableStateOf(
        TimelineState(scope = if (isOwnPage) TIMELINE_HOME_SCOPE else username.lowercase(), isOwnPage = isOwnPage)
    )
        private set

    init {
        loadProfile()
        loadLists()
        loadSessionUsername()
        observeWall()
        loadTimelineSettings()
        loadWall(since = 0L)
        loadUsers(offset = 0)
    }

    fun onEvent(event: TimelineEvent) {
        when (event) {
        TimelineEvent.Refresh -> loadWall(since = 0L)
        TimelineEvent.PageShown -> if (shouldRefreshOnOpen(lastLoadAtMillis, now())) refreshQuietly()
        TimelineEvent.Poll -> refreshQuietly()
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
        is TimelineEvent.LoadPicture -> loadPicture(event.userId, event.username)
        is TimelineEvent.CompleteObject -> lookUpObject(event.activity)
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

    /** the lists of the page: who the user of the page follows and who follows them */
    private fun loadLists() {
        loadMyFollowing()
        loadPageLists()
    }

    private fun loadPageLists() {
        // on the page of the current user, who they follow is the list below
        if (!isOwnPage) {
            viewModelScope.launch {
                getFollowing(username).collect { result ->
                    if (result is Resource.Success) {
                        state = state.copy(following = result.data.orEmpty())
                        nameFollowedUsers()
                    }
                }
            }
        }
        loadPageFollowers()
    }

    private fun loadPageFollowers() = viewModelScope.launch {
        getFollowers(username).collect { result ->
            if (result is Resource.Success) {
                state = state.copy(followers = result.data.orEmpty())
                nameFollowedUsers()
            }
        }
    }

    /**
     * Who the current user follows. On their own page it is also the list of the page, and
     * it says whether the user of another page is followed.
     */
    private fun loadMyFollowing() = viewModelScope.launch {
        getFollowing("").collect { result ->
            if (result is Resource.Success) {
                val following = result.data.orEmpty()
                state = state.copy(myFollowing = following, following = if (isOwnPage) following else state.following)
                nameFollowedUsers()
            }
        }
    }

    /**
     * The wall is the cache of the phone, read live. Every change of the cache shows at
     * once: a refresh, an older page, the name or the image of an object, and the activity
     * of a user who was just followed.
     */
    private fun observeWall() = viewModelScope.launch {
        getActivitiesFlow(state.scope).collect { wall ->
            state = state.copy(activities = wall)
            nameFollowedUsers()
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

    /** how often the page is polled and how many entries a page holds come from the configuration of the app */
    private fun loadTimelineSettings() = viewModelScope.launch {
        val config = Constants.getConfig()
        state = state.copy(pollingIntervalSecs = pollingIntervalSecsOf(config), pageSize = timelinePageSizeOf(config))
    }

    /** a refresh that keeps the wall in place: nothing is shown while it runs and a failure is kept silent */
    private fun refreshQuietly() {
        if (isWallLoading || state.isFetchingMore) return
        // a wall read with "show more" is left alone: a silent refresh keeps its first page only, and the
        // entries loaded with "show more" would vanish while they are being read
        if (isWallExtended) return
        loadWall(since = 0L, quiet = true)
    }

    private fun loadWall(since: Long, quiet: Boolean = false) = viewModelScope.launch {
        val sizeBefore = state.activities.size
        isWallLoading = true
        if (since > 0L) state = state.copy(isFetchingMore = true)
        try {
            getActivities(state.scope, username, fetchRemote = true, since = since, limit = state.pageSize).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        lastLoadAtMillis = now()
                        // "show more" that adds entries makes a wall of several pages; a reading from the start makes one page again
                        if (since > 0L) isWallExtended = isWallExtended || (result.data?.size ?: 0) != sizeBefore
                        else isWallExtended = false
                        // a page that adds nothing is the end of the wall
                        state = state.copy(
                            isLoading = false,
                            isFetchingMore = false,
                            isEndReached = since > 0L && (result.data?.size ?: 0) == sizeBefore,
                            errorMessage = ""
                        )
                    }
                    is Resource.Error -> {
                        lastLoadAtMillis = now()
                        if (!quiet) state = state.copy(
                            isLoading = false, isFetchingMore = false, errorMessage = result.message.orEmpty()
                        )
                    }
                    is Resource.Loading -> if (since == 0L && !quiet) state = state.copy(isLoading = result.isLoading)
                }
            }
        } finally {
            isWallLoading = false
        }
    }

    private fun followOrUnfollow(username: String) = viewModelScope.launch {
        // the server would accept it: a user cannot follow themselves from the app
        if (username.isBlank() || state.isMe(username)) return@launch
        state = state.copy(isFollowLoading = true, userFollowLoading = username)
        toggleFollow(username).collect { result ->
            when (result) {
                is Resource.Success -> {
                    // the server only confirms the switch, so the current state comes from the lists
                    state = state.copy(isFollowLoading = false, userFollowLoading = "")
                    loadMyFollowing()
                    // the user of the page gains a follower, or loses one
                    loadPageFollowers()
                    // the wall of the current user is made of the activity of the followed users
                    if (isOwnPage) loadWall(since = 0L)
                }
                is Resource.Error -> state = state.copy(
                    isFollowLoading = false, userFollowLoading = "", errorMessage = result.message.orEmpty()
                )
                is Resource.Loading -> Unit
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

    /** who the user of the session is: nobody follows themselves, on their wall or on their page */
    private fun loadSessionUsername() = viewModelScope.launch {
        val name = getSessionUsername()
        state = state.copy(sessionUsername = name)
    }

    private val picturesAsked = mutableSetOf<String>()
    private val objectsAsked = mutableSetOf<String>()

    /**
     * The object of an entry that came on screen without a name is looked up once. What is
     * learned is written to the cache, so the wall shows it by itself.
     */
    private fun lookUpObject(activity: TimelineActivity) = viewModelScope.launch {
        if (objectsAsked.add(activity.id)) completeObject(state.scope, activity)
    }

    /**
     * The picture of a user. The server sends the picture with the profile only, not with
     * the entries of the wall or the lists, so every user on screen is asked for once.
     */
    private fun loadPicture(userId: String, username: String) = viewModelScope.launch {
        if (userId.isBlank() || username.isBlank()) return@launch
        if (state.userPictures.containsKey(userId) || !picturesAsked.add(userId)) return@launch
        getUserProfile(username).collect { result ->
            when (result) {
                is Resource.Success -> result.data?.let { user ->
                    state = state.copy(userPictures = state.userPictures + (userId to user.art))
                }
                // a failed request may be asked for again
                is Resource.Error -> picturesAsked.remove(userId)
                is Resource.Loading -> Unit
            }
        }
    }

    private companion object {
        const val USERNAME_KEY = "username"
        const val USERS_PAGE_SIZE = 50
    }
}
