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
 *
 */

package luci.sixsixsix.powerampache2.presentation.screens.timeline.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.TimelineUser

/** draw a line between two users: off for now, set it to true to have the lines back */
private const val SHOW_SEPARATOR = false

/**
 * One user in the list of the users of the server: who they are, a button to follow
 * them or to stop following them, and their page on a tap.
 */
@Composable
fun TimelineUserRow(
    user: TimelineUser,
    isFollowed: Boolean,
    isLoading: Boolean,
    onToggleFollow: () -> Unit,
    /** false for the user of the session, who cannot follow themselves */
    showFollowButton: Boolean = true,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    pictureUrl: String? = null,
    pictureKnown: Boolean = true,
    onLoadPicture: () -> Unit = {}
) {
    LaunchedEffect(user.id) {
        if (!pictureKnown && user.username.isNotBlank()) onLoadPicture()
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            InitialAvatar(name = user.username, imageUrl = pictureUrl, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = user.username,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            if (showFollowButton) {
                if (isFollowed) {
                    TextButton(onClick = onToggleFollow, enabled = !isLoading) {
                        Text(text = stringResource(R.string.timeline_unfollow))
                    }
                } else {
                    Button(onClick = onToggleFollow, enabled = !isLoading) {
                        Text(text = stringResource(R.string.timeline_follow))
                    }
                }
            }
            if (SHOW_SEPARATOR) HorizontalDivider(modifier = Modifier.padding(start = 68.dp))
        }
    }
}