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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.presentation.common.songitem.SongItemEvent
import luci.sixsixsix.powerampache2.presentation.common.songitem.SongItemMain
import luci.sixsixsix.powerampache2.presentation.models.TimelineActionIcon
import luci.sixsixsix.powerampache2.presentation.models.formatTimelineDateTime
import luci.sixsixsix.powerampache2.presentation.models.actionIcon
import luci.sixsixsix.powerampache2.presentation.models.needsObject
import luci.sixsixsix.powerampache2.presentation.models.openTarget
import luci.sixsixsix.powerampache2.presentation.models.toSongUI
import luci.sixsixsix.powerampache2.ui.theme.additionalColours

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
    onSongEvent: (SongItemEvent) -> Unit,
    pictureKnown: Boolean = true,
    onLoadPicture: () -> Unit = {},
    /** the picture of the followed user of a follow entry */
    objectPictureUrl: String? = null,
    objectPictureKnown: Boolean = true,
    onLoadObjectPicture: () -> Unit = {},
    /** asks for the object of this entry while it has no name, or a song has no artist */
    onCompleteObject: () -> Unit = {}
) {
    val song = activity.toSongUI()
    val type = TimelineObjectType.fromRaw(activity.objectType)
    val canOpen = activity.openTarget() !is luci.sixsixsix.powerampache2.presentation.models.TimelineOpenTarget.None
    LaunchedEffect(activity.user.id) {
        if (!pictureKnown && activity.user.username.isNotBlank()) onLoadPicture()
    }
    LaunchedEffect(activity.id) {
        if (activity.needsObject()) onCompleteObject()
    }
    LaunchedEffect(activity.objectId) {
        if (type == TimelineObjectType.USER && !objectPictureKnown && activity.objectTitle.isNotBlank()) {
            onLoadObjectPicture()
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.additionalColours.surfaceContainer.copy(alpha = 0.7f),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUserClick(activity.user) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                InitialAvatar(name = activity.user.username, imageUrl = avatarUrl, size = 28.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sentence(activity),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                        fontStyle = FontStyle.Normal,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 15.sp
                    )
                    Text(
                        text = entryDate(activity.date),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                        fontStyle = FontStyle.Normal,
                        fontWeight = FontWeight.Light,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                // the kind of action at a glance: a note, a heart, a star, a person with a plus, a speech bubble
                Icon(
                    imageVector = actionImage(activity.actionIcon()),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (song != null) {
                SongItemMain(
                    song = song,
                    songItemEventListener = onSongEvent,
                    modifier = Modifier.padding(start = 6.dp).clickable { onObjectClick(activity) },
                    isLandscape = isLandscape,
                    showDownloadedSongMarker = false
                )
            } else if (type == TimelineObjectType.USER && activity.objectTitle.isNotBlank()) {
                // the user who was followed: their picture or the first letter of their name, and their name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (canOpen) it.clickable { onObjectClick(activity) } else it }
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)
                ) {
                    InitialAvatar(
                        name = activity.objectTitle,
                        imageUrl = objectPictureUrl,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = activity.objectTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (type == TimelineObjectType.ALBUM || type == TimelineObjectType.ARTIST) {
                // the cover of the album or the picture of the artist, the usual image when there is none
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (canOpen) it.clickable { onObjectClick(activity) } else it }
                        .padding(start = 12.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    AsyncImage(
                        model = activity.imageUrl.ifBlank { null },
                        placeholder = painterResource(id = R.drawable.placeholder_album),
                        error = painterResource(id = R.drawable.placeholder_album),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = objectLabel(activity),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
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
            //HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
    }
}

/** the day and the time of an entry, in the language of the device and its choice of 12 or 24 hours */
@Composable
private fun entryDate(epochSeconds: Long): String {
    val is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val locale = LocalConfiguration.current.locales[0]
    return formatTimelineDateTime(epochSeconds, is24Hour, locale)
}

/** the picture of each kind of action */
private fun actionImage(icon: TimelineActionIcon): ImageVector = when (icon) {
    TimelineActionIcon.NOTE -> Icons.Filled.MusicNote
    TimelineActionIcon.HEART -> Icons.Filled.Favorite
    TimelineActionIcon.STAR -> Icons.Filled.Star
    TimelineActionIcon.FOLLOW -> Icons.Filled.PersonAdd
    TimelineActionIcon.COMMENT -> Icons.AutoMirrored.Filled.Comment
    TimelineActionIcon.UPLOAD -> Icons.Filled.FileUpload
    TimelineActionIcon.OTHER -> Icons.Outlined.HelpOutline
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
