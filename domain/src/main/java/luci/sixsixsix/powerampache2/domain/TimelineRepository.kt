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
package luci.sixsixsix.powerampache2.domain

import kotlinx.coroutines.flow.Flow
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User

/**
 * The timeline: what the current user and the users they follow did, and the activity
 * of a single user on their page. Independent of the other repositories.
 */
interface TimelineRepository {
    /** the wall as it is cached, updates itself when the cache changes */
    fun activitiesFlow(scope: String): Flow<List<TimelineActivity>>

    /**
     * Loads a wall. [scope] is the wall to load: [TIMELINE_HOME_SCOPE], or the lower-case
     * name of a user. With [since] greater than zero the older entries are added to the
     * wall instead of replacing it.
     */
    suspend fun getActivities(
        scope: String,
        username: String,
        fetchRemote: Boolean,
        limit: Int = TIMELINE_PAGE_SIZE,
        since: Long = 0L
    ): Flow<Resource<List<TimelineActivity>>>

    /** a user profile; the current user when [username] is blank */
    suspend fun getUserProfile(username: String): Flow<Resource<User>>

    suspend fun getFollowing(username: String): Flow<Resource<List<TimelineUser>>>

    suspend fun getFollowers(username: String): Flow<Resource<List<TimelineUser>>>

    /** a page of the users of the server: where to find people to follow */
    suspend fun getUsers(offset: Int, limit: Int): Flow<Resource<List<TimelineUser>>>

    /** follows the user, or stops following them when they are followed already */
    suspend fun toggleFollow(username: String): Flow<Resource<Boolean>>

    /**
     * Looks up the object of one entry and stores what is learned about it: its name, its image,
     * and for a song its album, its artist and its year. The wall shows it at once, as it is read live.
     */
    suspend fun completeObject(scope: String, activity: TimelineActivity)

    /** the name of the user of the session, as it is stored with the account */
    suspend fun getSessionUsername(): String
}
