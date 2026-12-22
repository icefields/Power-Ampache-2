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

import luci.sixsixsix.powerampache2.common.TIMELINE_POLLING_INTERVAL_SECS
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User

/** the state of one timeline page: the wall of the current user, or of one user */
data class TimelineState(
    val scope: String = TIMELINE_HOME_SCOPE,
    val isOwnPage: Boolean = true,
    val user: User? = null,
    /** the name of the user of the session, read from the phone: on the page of another user [user] is that other user */
    val sessionUsername: String = "",
    val activities: List<TimelineActivity> = emptyList(),
    val isLoading: Boolean = false,
    val isFetchingMore: Boolean = false,
    val isEndReached: Boolean = false,
    val following: List<TimelineUser> = emptyList(),
    val followers: List<TimelineUser> = emptyList(),
    /** the users the current user follows: says whether the user of this page is followed */
    val myFollowing: List<TimelineUser> = emptyList(),
    val isFollowLoading: Boolean = false,
    /** the users of the server: the Users tab of the wall of the current user */
    val users: List<TimelineUser> = emptyList(),
    val isUsersLoading: Boolean = false,
    val isUsersEndReached: Boolean = false,
    /** the name of the user whose follow switch is running on the Users tab, blank for none */
    val userFollowLoading: String = "",
    /** the picture of a user by their id: the wall and the lists only carry the name. Blank = no picture */
    val userPictures: Map<String, String> = emptyMap(),
    val errorMessage: String = "",

    // seconds between two refreshes while the page is on screen; 0 or less: none
    val pollingIntervalSecs: Int = TIMELINE_POLLING_INTERVAL_SECS,
    // entries in a page of the wall
    val pageSize: Int = TIMELINE_PAGE_SIZE,
) {
    /** whether the current user follows the user of this page; not asked on the page of the current user */
    val isFollowing: Boolean?
        get() = if (isOwnPage || user == null) null else
            myFollowing.any { it.id == user.id || it.username.equals(user.username, ignoreCase = true) }

    /**
     * The picture of a user: the one learned for them, or the picture of the profile when
     * the user is the one of this page. Null when there is no picture.
     */
    fun pictureOf(who: TimelineUser): String? {
        val learned = userPictures[who.id]?.takeIf { it.isNotBlank() }
        val own = this.user
        return learned ?: own?.art?.takeIf { it.isNotBlank() && own.id == who.id }
    }

    /** whether this page offers to follow its user: never on the wall of the current user, nor on the page of that same user */
    fun canFollowOnThisPage(): Boolean = !isOwnPage && !isMe(user?.username.orEmpty())

    /** whether [username] is the user of this session: nobody follows themselves */
    fun isMe(username: String): Boolean =
        username.isNotBlank() && sessionUsername.equals(username, ignoreCase = true)

    fun isFollowed(user: TimelineUser): Boolean = myFollowing.any {
        it.id == user.id || it.username.equals(user.username, ignoreCase = true)
    }
}
