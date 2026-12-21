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

package luci.sixsixsix.powerampache2.data.remote.dto

import com.google.gson.annotations.SerializedName
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_LONG
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser

/**
 * The user attached to each entry of a timeline: the api only returns id and user name.
 */
data class UserSummaryDto(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("username")
    val username: String? = null,
)

/**
 * One entry of a timeline: what a user did to an object, and when. The object is only
 * named by its type and id; its name and image are fetched separately.
 */
data class TimelineActivityDto(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("date")
    val date: String? = null,
    @SerializedName("object_type")
    val objectType: String? = null,
    @SerializedName("object_id")
    val objectId: String? = null,
    @SerializedName("action")
    val action: String? = null,
    @SerializedName("user")
    val user: UserSummaryDto? = null,
)

data class TimelineResponse(
    @SerializedName("activity")
    val activity: List<TimelineActivityDto>? = null,
) : AmpacheBaseResponse()

/** the answer of the followers and following calls */
data class FollowResponse(
    @SerializedName("user")
    val users: List<UserSummaryDto>? = null,
) : AmpacheBaseResponse()

fun UserSummaryDto.toTimelineUser() = TimelineUser(
    id = id,
    username = username ?: "",
)

fun TimelineActivityDto.toTimelineActivity() = TimelineActivity(
    id = id,
    date = date?.trim()?.toLongOrNull() ?: ERROR_LONG,
    action = action ?: "",
    objectType = objectType ?: "",
    objectId = objectId ?: "",
    user = user?.toTimelineUser() ?: TimelineUser(),
)

fun TimelineResponse.toTimelineActivities() =
    activity?.map { it.toTimelineActivity() } ?: listOf()

fun FollowResponse.toTimelineUsers() =
    users?.map { it.toTimelineUser() } ?: listOf()
