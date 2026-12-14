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
package luci.sixsixsix.powerampache2.presentation.screens.timeline.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.presentation.common.songitem.SongItemEvent
import luci.sixsixsix.powerampache2.presentation.common.songitem.SongItemMain
import luci.sixsixsix.powerampache2.presentation.models.openTarget
import luci.sixsixsix.powerampache2.presentation.models.toSongUI

/**
 * One entry of the wall: who did what, and the object of the action. A song is shown as
 * the usual song row, with its menu of actions; tapping it plays it.
 */
@Composable
fun TimelineActivityItem(
    activity: TimelineActivity,
    avatarUrl: String?,
    isLandscape: Boolean,
    onUserClick: (TimelineUser) -> Unit,
    onObjectClick: (TimelineActivity) -> Unit,
    onSongEvent: (SongItemEvent) -> Unit
) {
    val song = activity.toSongUI()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUserClick(activity.user) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            InitialAvatar(name = activity.user.username, imageUrl = avatarUrl, size = 28.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = sentence(activity),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
        }
        if (song != null) {
            SongItemMain(
                song = song,
                songItemEventListener = onSongEvent,
                modifier = Modifier.clickable { onObjectClick(activity) },
                isLandscape = isLandscape,
                showDownloadedSongMarker = false
            )
        } else {
            val canOpen = activity.openTarget() !is luci.sixsixsix.powerampache2.presentation.models.TimelineOpenTarget.None
            Text(
                text = objectLabel(activity),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 56.dp, vertical = 4.dp)
                    .let { if (canOpen) it.clickable { onObjectClick(activity) } else it }
            )
        }
        // the line that tells where this entry ends and the next begins
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
    }
}

/** the sentence of an entry: the user, what they did, and the object of the action */
@Composable
internal fun sentence(activity: TimelineActivity): String {
    val name = activity.objectTitle.ifBlank {
        stringResource(R.string.timeline_unnamed_object, objectTypeName(activity.objectType), activity.objectId)
    }
    val action = TimelineAction.fromRaw(activity.action)
    val format = when (action) {
        TimelineAction.PLAY -> R.string.timeline_action_play
        TimelineAction.RATING -> R.string.timeline_action_rating
        TimelineAction.LIKE -> R.string.timeline_action_like
        TimelineAction.FOLLOW -> R.string.timeline_action_follow
        TimelineAction.SHOUT -> R.string.timeline_action_shout
        TimelineAction.UPLOAD -> R.string.timeline_action_upload
        TimelineAction.UNKNOWN -> R.string.timeline_action_unknown
    }
    return if (action == TimelineAction.UNKNOWN) {
        stringResource(format, activity.user.username, name, activity.action)
    } else {
        stringResource(format, activity.user.username, name)
    }
}

@Composable
private fun objectLabel(activity: TimelineActivity): String =
    activity.objectTitle.ifBlank {
        stringResource(R.string.timeline_unnamed_object, objectTypeName(activity.objectType), activity.objectId)
    }

@Composable
private fun objectTypeName(objectType: String): String = stringResource(
    when (TimelineObjectType.fromRaw(objectType)) {
        TimelineObjectType.SONG -> R.string.timeline_type_song
        TimelineObjectType.ALBUM -> R.string.timeline_type_album
        TimelineObjectType.ARTIST -> R.string.timeline_type_artist
        TimelineObjectType.VIDEO -> R.string.timeline_type_video
        TimelineObjectType.PODCAST_EPISODE -> R.string.timeline_type_podcast_episode
        TimelineObjectType.USER -> R.string.timeline_type_user
        TimelineObjectType.OTHER -> R.string.timeline_type_object
    }
)
