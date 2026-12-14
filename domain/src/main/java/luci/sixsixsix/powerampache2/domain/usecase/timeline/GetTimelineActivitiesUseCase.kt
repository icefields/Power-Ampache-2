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
package luci.sixsixsix.powerampache2.domain.usecase.timeline

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.TimelineRepository
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** loads a wall of the timeline: the cache first, then the server */
class GetTimelineActivitiesUseCase @Inject constructor(
    private val timelineRepository: TimelineRepository
) {
    suspend operator fun invoke(
        scope: String,
        username: String,
        fetchRemote: Boolean,
        limit: Int = luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE,
        since: Long = 0L
    ): Flow<Resource<List<TimelineActivity>>> = timelineRepository.getActivities(scope, username, fetchRemote, limit, since)
}
