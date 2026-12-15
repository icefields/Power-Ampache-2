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
package luci.sixsixsix.powerampache2.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_INT
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser

/**
 * One entry of a timeline wall, cached per account and per wall.
 *
 * [id] is the wall scope and the activity id together, so the same activity can sit in
 * the wall of the current user and in a user page without clashing. [scope] is
 * [luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE] for the wall of the current user,
 * otherwise the lower-case name of the user whose page shows the entry.
 */
@Entity(
    primaryKeys = ["id", "multiUserId"],
    indices = [Index(value = ["multiUserId", "scope", "date"])]
)
data class TimelineActivityEntity(
    val id: String,
    val activityId: String,
    val scope: String,
    val date: Long,
    val action: String,
    val objectType: String,
    val objectId: String,
    val userId: String,
    val username: String,
    val objectTitle: String,
    val objectSubtitle: String,
    val artUrl: String,
    val albumId: String,
    val albumName: String,
    val year: Int,
    @ColumnInfo(name = "artistId", defaultValue = "")
    val artistId: String,
    @ColumnInfo(name = "multiUserId", defaultValue = "")
    val multiUserId: String,
)

fun TimelineActivityEntity.toTimelineActivity() = TimelineActivity(
    id = activityId,
    date = date,
    action = action,
    objectType = objectType,
    objectId = objectId,
    user = TimelineUser(id = userId, username = username),
    objectTitle = objectTitle,
    objectSubtitle = objectSubtitle,
    imageUrl = artUrl,
    albumId = albumId,
    albumName = albumName,
    year = year,
    artistId = artistId,
)

fun TimelineActivity.toTimelineActivityEntity(scope: String, multiUserId: String) = TimelineActivityEntity(
    id = "$scope#$id",
    activityId = id,
    scope = scope,
    date = date,
    action = action,
    objectType = objectType,
    objectId = objectId,
    userId = user.id,
    username = user.username,
    objectTitle = objectTitle,
    objectSubtitle = objectSubtitle,
    artUrl = imageUrl,
    albumId = albumId,
    albumName = albumName,
    year = year,
    artistId = artistId,
    multiUserId = multiUserId,
)
