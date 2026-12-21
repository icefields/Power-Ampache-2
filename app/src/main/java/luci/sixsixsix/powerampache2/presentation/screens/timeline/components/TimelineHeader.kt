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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.presentation.models.formatTimelineDate
import luci.sixsixsix.powerampache2.ui.theme.additionalColours

/**
 * The head of a timeline page: the user and what the server tells about them, a button
 * to follow them or to stop following them, and the two lists of users.
 */
@Composable
fun TimelineHeader(
    user: User?,
    isOwnPage: Boolean,
    /** false on the page of the user of the session: nobody follows themselves */
    canFollow: Boolean = true,
    isFollowing: Boolean?,
    isFollowLoading: Boolean,
    followingCount: Int,
    followersCount: Int,
    onFollowingClick: () -> Unit,
    onFollowersClick: () -> Unit,
    onToggleFollow: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {

        val username = user?.username.orEmpty()
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialAvatar(name = username, imageUrl = user?.art, size = 72.dp)
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.fullName?.takeIf { it.isNotBlank() && it != username }
                            ?: username,
                        style = MaterialTheme.typography.titleMedium,
                        fontStyle = FontStyle.Normal,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (user?.fullName?.takeIf { it.isNotBlank() && it != username } != null) {
                        Text(text = username, style = MaterialTheme.typography.bodySmall)
                    }
                    val location = listOfNotNull(
                        user?.state?.takeIf { it.isNotBlank() },
                        user?.city?.takeIf { it.isNotBlank() })
                        .joinToString(", ")
                    if (location.isNotBlank()) {
                        Text(text = location, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (canFollow && user != null) {
                    Button(onClick = onToggleFollow, enabled = !isFollowLoading) {
                        Text(
                            text = stringResource(if (isFollowing == true) R.string.timeline_unfollow else R.string.timeline_follow)
                        )
                    }
                }
            }
            user?.website?.takeIf { it.isNotBlank() }?.let { site ->
                Text(
                    text = stringResource(R.string.timeline_website, site),
                    style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            val lastSeen = formatTimelineDate(user?.lastSeen ?: 0)
            if (lastSeen != null) {
                Text(
                    text = stringResource(R.string.timeline_last_seen, lastSeen),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val memberSince = formatTimelineDate(user?.createDate ?: 0)
            if (memberSince != null) {
                Text(
                    text = stringResource(R.string.timeline_member_since, memberSince),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onFollowingClick,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(text = stringResource(R.string.timeline_following, followingCount))
                }
                FilledTonalButton(
                    onClick = onFollowersClick,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(text = stringResource(R.string.timeline_followers, followersCount))
                }
            }
        }
    }
}
