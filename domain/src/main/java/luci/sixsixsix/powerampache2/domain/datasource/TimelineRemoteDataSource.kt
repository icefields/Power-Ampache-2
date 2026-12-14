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
package luci.sixsixsix.powerampache2.domain.datasource

import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User

/** the timeline calls of the server */
interface TimelineRemoteDataSource {
    /** the activity of one user; [since] asks for entries older than that date */
    suspend fun getTimeline(authToken: String, username: String, limit: Int, since: Long): List<TimelineActivity>
    /** the activity of the users the current user follows */
    suspend fun getFriendsTimeline(authToken: String, limit: Int, since: Long): List<TimelineActivity>
    suspend fun getFollowers(authToken: String, username: String): List<TimelineUser>
    suspend fun getFollowing(authToken: String, username: String): List<TimelineUser>

    /** the users of the server, a page of them */
    suspend fun getUsers(authToken: String, offset: Int, limit: Int): List<TimelineUser>
    suspend fun toggleFollow(authToken: String, username: String)
    /** a user by user name, the current user when [username] is blank */
    suspend fun getUser(authToken: String, username: String): User
    /** name, subtitle and image of the object of an activity, null when the server has no such object */
    suspend fun getObject(authToken: String, type: TimelineObjectType, id: String): TimelineObject?
}
