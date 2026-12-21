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
package luci.sixsixsix.powerampache2.presentation.screens_detail.timeline_user

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.presentation.common.CircleBackButton
import luci.sixsixsix.powerampache2.presentation.destinations.TimelineUserScreenDestination
import luci.sixsixsix.powerampache2.presentation.screens.timeline.components.InitialAvatar

/** the users a user follows, or the users who follow them */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Destination<RootGraph>
fun TimelineUserListScreen(
    navigator: DestinationsNavigator,
    username: String,
    listType: String,
    viewModel: TimelineUserListViewModel = hiltViewModel()
) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val pictures by viewModel.pictures.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (listType == "following") R.string.timeline_following else R.string.timeline_followers,
                            users.size
                        )
                    )
                },
                navigationIcon = {
                    CircleBackButton(onClick = { navigator.popBackStack() })
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxWidth().padding(padding)) {
            items(users, key = { it.id + it.username }) { user ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { navigator.navigate(TimelineUserScreenDestination(username = user.username)) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    LaunchedEffect(user.id) {
                        if (user.id !in pictures && user.username.isNotBlank()) {
                            viewModel.loadPicture(user.id, user.username)
                        }
                    }
                    InitialAvatar(
                        name = user.username,
                        imageUrl = pictures[user.id]?.takeIf { it.isNotBlank() },
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = user.username, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
