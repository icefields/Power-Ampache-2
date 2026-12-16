/**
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
package luci.sixsixsix.powerampache2.presentation.screens.livestreams

import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.presentation.common.EmptyListView
import luci.sixsixsix.powerampache2.presentation.common.ErrorView
import luci.sixsixsix.powerampache2.presentation.common.LoadingScreen
import luci.sixsixsix.powerampache2.presentation.common.streamitem.LiveStreamItem
import luci.sixsixsix.powerampache2.presentation.dialogs.info.InfoDialogLiveStream
import luci.sixsixsix.powerampache2.presentation.models.LiveStreamUI
import luci.sixsixsix.powerampache2.presentation.models.toLiveStreamUI
import luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel.MainEvent
import luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel.MainViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * true: a tap on a row opens the details of the station and the play button plays it.
 * false: a tap on a row plays it.
 * Holding a row always opens the details.
 */
internal const val TAP_OPENS_DETAILS = false

/** the page of the radio stations of the server */
@Composable
fun LiveStreamsScreen(
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier,
    viewModel: LiveStreamsViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val codecLabel = stringResource(id = R.string.live_stream_codec)
    val addressLabel = stringResource(id = R.string.live_stream_address)
    val catalogLabel = stringResource(id = R.string.live_stream_catalog)
    var detailsOf by remember { mutableStateOf<LiveStreamUI?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.isLoading && state.streams.isEmpty() -> LoadingScreen()
            state.error != null -> ErrorView(errorString = state.error ?: "")
            state.streams.isEmpty() -> EmptyListView(
                title = stringResource(id = R.string.live_streams_empty_title),
                subtitle = stringResource(id = R.string.live_streams_empty),
                padding = 32.dp,
                titleStyle = MaterialTheme.typography.titleMedium,
                subtitleStyle = MaterialTheme.typography.bodyMedium.copy(
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.streams, key = { it.id }) { stream ->
                val item = stream.toLiveStreamUI()
                LiveStreamItem(
                    stream = item,
                    onClick = {
                        if (TAP_OPENS_DETAILS) detailsOf = item
                        else mainViewModel.onEvent(MainEvent.PlaySong(item))
                    },
                    // holding a row always shows the details
                    onLongClick = { detailsOf = item }
                )
            }
        }
        detailsOf?.let { item ->
            InfoDialogLiveStream(stream = item, onDismissRequest = { detailsOf = null })
        }
    }
}
