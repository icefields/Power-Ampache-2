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
package luci.sixsixsix.powerampache2.data.local.datasource

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.toTimelineActivity
import luci.sixsixsix.powerampache2.data.local.entities.toTimelineActivityEntity
import luci.sixsixsix.powerampache2.domain.datasource.TimelineDbDataSource
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import javax.inject.Inject

/**
 * The walls cached in the database. Every read is limited to the current account by the
 * multi user condition; the caller names the account key a wall is saved under.
 */
class TimelineDbDataSourceImpl @Inject constructor(
    db: MusicDatabase
) : TimelineDbDataSource {
    private val dao = db.timelineDao

    override fun activitiesFlow(scope: String): Flow<List<TimelineActivity>> =
        dao.activitiesFlow(scope).map { list -> list.map { it.toTimelineActivity() } }

    override suspend fun getActivities(scope: String): List<TimelineActivity> =
        dao.getActivities(scope).map { it.toTimelineActivity() }

    override suspend fun saveActivities(
        scope: String,
        activities: List<TimelineActivity>,
        multiUserId: String,
        replace: Boolean
    ) {
        val entities = activities.map { it.toTimelineActivityEntity(scope, multiUserId) }
        if (replace) {
            // delete and insert in one transaction: the observed list does not go empty in between
            dao.replaceScope(scope, entities)
        } else if (entities.isNotEmpty()) {
            dao.insertActivities(entities)
        }
    }

    override suspend fun updateObject(scope: String, activityId: String, obj: TimelineObject) =
        dao.updateObject(scope, activityId, obj.title, obj.subtitle, obj.imageUrl, obj.albumId, obj.albumName, obj.year, obj.artistId)
}
