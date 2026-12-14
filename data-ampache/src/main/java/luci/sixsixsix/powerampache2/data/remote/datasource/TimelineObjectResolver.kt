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
package luci.sixsixsix.powerampache2.data.remote.datasource

import luci.sixsixsix.powerampache2.domain.datasource.TimelineRemoteDataSource
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import javax.inject.Inject

/**
 * Loads the name and the image of the objects the timeline entries point to.
 *
 * An entry only names its object by type and id. Songs, albums and artists can be
 * loaded from the server; the other types are shown as they are. A wall can hold many
 * new entries at once, so at most [maxRequests] objects are loaded per wall: the rest
 * is named at the next refresh, because a named object stays named in the cache.
 */
class TimelineObjectResolver @Inject constructor(
    private val remote: TimelineRemoteDataSource
) {
    suspend fun resolve(
        authToken: String,
        activities: List<TimelineActivity>,
        maxRequests: Int = MAX_REQUESTS_PER_WALL
    ): Map<String, TimelineObject> {
        val resolved = mutableMapOf<String, TimelineObject>()
        val loaded = mutableMapOf<String, TimelineObject?>()
        var requests = 0
        for (activity in activities) {
            if (requests >= maxRequests) break
            if (activity.isObjectResolved()) continue
            val type = TimelineObjectType.fromRaw(activity.objectType)
            if (type !in RESOLVABLE_TYPES) continue
            val objectKey = "${type.raw}:${activity.objectId}"
            if (objectKey !in loaded) {
                requests++
                loaded[objectKey] = remote.getObject(authToken, type, activity.objectId)
            }
            loaded[objectKey]?.let { resolved[activity.id] = it }
        }
        return resolved
    }

    private companion object {
        const val MAX_REQUESTS_PER_WALL = 15
        val RESOLVABLE_TYPES = setOf(TimelineObjectType.SONG, TimelineObjectType.ALBUM, TimelineObjectType.ARTIST)
    }
}
