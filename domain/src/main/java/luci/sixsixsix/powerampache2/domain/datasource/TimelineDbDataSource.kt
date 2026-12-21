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

import kotlinx.coroutines.flow.Flow
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject

/** the cached walls of the timeline, one wall per scope and account */
interface TimelineDbDataSource {
    fun activitiesFlow(scope: String): Flow<List<TimelineActivity>>
    suspend fun getActivities(scope: String): List<TimelineActivity>

    /**
     * Adds [activities] to the wall. With [replace] the wall starts over. [multiUserId]
     * is the key of the account the wall belongs to.
     */
    suspend fun saveActivities(
        scope: String,
        activities: List<TimelineActivity>,
        multiUserId: String,
        replace: Boolean
    )

    /** stores what was learned about the object of an entry */
    suspend fun updateObject(scope: String, activityId: String, obj: TimelineObject)
}
