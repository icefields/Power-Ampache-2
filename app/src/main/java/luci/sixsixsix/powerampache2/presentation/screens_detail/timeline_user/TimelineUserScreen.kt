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

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.ramcosta.composedestinations.annotation.Destination
import luci.sixsixsix.powerampache2.presentation.common.CircleBackButton
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel.MainViewModel
import luci.sixsixsix.powerampache2.presentation.screens.timeline.TimelineContent
import luci.sixsixsix.powerampache2.presentation.screens.timeline.TimelineViewModel

/** the page of one user: their profile, a button to follow them, and their wall */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Destination<RootGraph>
fun TimelineUserScreen(
    navigator: DestinationsNavigator,
    username: String,
    mainViewModel: MainViewModel,
    viewModel: TimelineViewModel = hiltViewModel()
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(text = viewModel.state.user?.username?.takeIf { it.isNotBlank() } ?: username) },
                navigationIcon = { CircleBackButton(onClick = { navigator.popBackStack() }) }
            )
        }
    ) { padding ->
        TimelineContent(
            state = viewModel.state,
            navigator = navigator,
            mainViewModel = mainViewModel,
            onEvent = viewModel::onEvent,
            modifier = Modifier.padding(padding)
        )
    }
}
