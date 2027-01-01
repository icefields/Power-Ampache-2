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
package luci.sixsixsix.powerampache2.presentation.screens.timeline

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.presentation.screens.timeline.components.TimelineUserRow
import androidx.compose.runtime.remember
import luci.sixsixsix.powerampache2.presentation.destinations.AlbumDetailScreenDestination
import luci.sixsixsix.powerampache2.presentation.dialogs.AddToPlaylistOrQueueDialog
import luci.sixsixsix.powerampache2.presentation.dialogs.AddToPlaylistOrQueueDialogOpen
import luci.sixsixsix.powerampache2.presentation.dialogs.AddToPlaylistOrQueueDialogViewModel
import luci.sixsixsix.powerampache2.presentation.dialogs.info.InfoDialogSong
import luci.sixsixsix.powerampache2.presentation.dialogs.info.ShowSongInfoDialogOpen
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.presentation.common.songitem.SongItemEvent
import luci.sixsixsix.powerampache2.presentation.models.TimelineOpenTarget
import luci.sixsixsix.powerampache2.presentation.models.openTarget
import luci.sixsixsix.powerampache2.presentation.models.songsOfWall
import luci.sixsixsix.powerampache2.presentation.models.toSongUI
import luci.sixsixsix.powerampache2.presentation.navigation.Ampache2NavGraphs
import luci.sixsixsix.powerampache2.presentation.screens.timeline.components.TimelineActivityItem
import luci.sixsixsix.powerampache2.presentation.screens.timeline.components.TimelineHeader
import luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel.MainEvent
import luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel.MainViewModel
import luci.sixsixsix.powerampache2.presentation.destinations.TimelineUserListScreenDestination
import luci.sixsixsix.powerampache2.presentation.destinations.TimelineUserScreenDestination

/** the wall of the current user, reached from the side menu */
@Composable
fun TimelineScreen(
    navigator: DestinationsNavigator,
    mainViewModel: MainViewModel,
    viewModel: TimelineViewModel = hiltViewModel()
) = TimelineContent(state = viewModel.state, navigator = navigator, mainViewModel = mainViewModel, onEvent = viewModel::onEvent)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineContent(
    state: TimelineState,
    navigator: DestinationsNavigator,
    mainViewModel: MainViewModel,
    onEvent: (TimelineEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    // the wall loads again when the page is shown and is polled while it stays on screen
    val lifecycleOwner = LocalLifecycleOwner.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, lifecycleOwner) { onEvent(TimelineEvent.PageShown) }
    LaunchedEffect(state.pollingIntervalSecs, lifecycleOwner) {
        val intervalMillis = state.pollingIntervalSecs * 1_000L
        if (intervalMillis > 0L) lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            pollEvery(intervalMillis) { onEvent(TimelineEvent.Poll) }
        }
    }
    // the page of another user has no users list: only their wall
    if (!state.isOwnPage) {
        TimelineWall(state = state, navigator = navigator, mainViewModel = mainViewModel, onEvent = onEvent, modifier = modifier)
        return
    }
    var tab by rememberSaveable { mutableStateOf(TIMELINE_TAB_WALL) }
    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == TIMELINE_TAB_WALL,
                onClick = { tab = TIMELINE_TAB_WALL },
                text = { Text(text = stringResource(R.string.timeline_tab_wall)) }
            )
            Tab(
                selected = tab == TIMELINE_TAB_USERS,
                onClick = { tab = TIMELINE_TAB_USERS },
                text = { Text(text = stringResource(R.string.timeline_tab_users)) }
            )
        }
        if (tab == TIMELINE_TAB_USERS) {
            TimelineUsers(state = state, onEvent = onEvent, navigator = navigator, modifier = Modifier.fillMaxSize())
        } else {
            TimelineWall(state = state, navigator = navigator, mainViewModel = mainViewModel, onEvent = onEvent, modifier = Modifier.fillMaxSize())
        }
    }
}

/** the wall itself: the profile on top, the entries below */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimelineWall(
    state: TimelineState,
    navigator: DestinationsNavigator,
    mainViewModel: MainViewModel,
    onEvent: (TimelineEvent) -> Unit,
    modifier: Modifier = Modifier
) {

    // what a song row of the wall can open: its information, and the choice of a playlist
    var songInfo by remember { mutableStateOf(ShowSongInfoDialogOpen(false)) }
    var playlistsDialogOpen by remember { mutableStateOf(AddToPlaylistOrQueueDialogOpen(false)) }
    val playlistDialogViewModel: AddToPlaylistOrQueueDialogViewModel = hiltViewModel()
    val onSongMenuEvent = { event: SongItemEvent, song: luci.sixsixsix.powerampache2.presentation.models.SongUI? ->
        if (song != null) when (event) {
            SongItemEvent.PLAY_NEXT -> mainViewModel.onEvent(MainEvent.OnAddSongToQueueNext(song))
            SongItemEvent.SHARE_SONG -> mainViewModel.onEvent(MainEvent.OnShareSong(song))
            SongItemEvent.SHOW_SONG_INFO -> songInfo = ShowSongInfoDialogOpen(isOpen = true, song = song)
            SongItemEvent.DOWNLOAD_SONG -> mainViewModel.onEvent(MainEvent.OnDownloadSong(song))
            SongItemEvent.EXPORT_DOWNLOADED_SONG -> mainViewModel.onEvent(MainEvent.OnExportDownloadedSong(song))
            SongItemEvent.ADD_SONG_TO_QUEUE -> mainViewModel.onEvent(MainEvent.OnAddSongToQueue(song))
            SongItemEvent.ADD_SONG_TO_PLAYLIST -> playlistsDialogOpen = AddToPlaylistOrQueueDialogOpen(true, listOf(song))
            // the album and the artist of the song are known once the object of the entry was looked up
            SongItemEvent.GO_TO_ALBUM -> song.album.id.takeIf { it.isNotBlank() }?.let { albumId ->
                navigator.navigate(AlbumDetailScreenDestination(albumId = albumId, album = null))
            }
            SongItemEvent.GO_TO_ARTIST -> song.artist.id.takeIf { it.isNotBlank() }?.let { artistId ->
                Ampache2NavGraphs.navigateToArtist(navigator, artistId = artistId, artist = null)
            }
            // the wall does not say whether a song is downloaded, so it cannot offer to delete it
            SongItemEvent.DELETE_DOWNLOADED_SONG -> Unit
        }
    }
    val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    PullToRefreshBox(
        isRefreshing = state.isLoading,
        onRefresh = { onEvent(TimelineEvent.Refresh) },
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item(key = "header") {
                TimelineHeader(
                    user = state.user,
                    isOwnPage = state.isOwnPage,
                    canFollow = state.canFollowOnThisPage(),
                    isFollowing = state.isFollowing,
                    isFollowLoading = state.isFollowLoading,
                    followingCount = state.following.size,
                    followersCount = state.followers.size,
                    onFollowingClick = {
                        navigator.navigate(
                            TimelineUserListScreenDestination(
                                username = state.user?.username.orEmpty(),
                                listType = LIST_FOLLOWING
                            )
                        )
                    },
                    onFollowersClick = {
                        navigator.navigate(
                            TimelineUserListScreenDestination(
                                username = state.user?.username.orEmpty(),
                                listType = LIST_FOLLOWERS
                            )
                        )
                    },
                    onToggleFollow = { onEvent(TimelineEvent.ToggleFollow) }
                )
            }
            if (state.activities.isEmpty() && !state.isLoading) {
                item(key = "empty") {
                    Text(
                        text = state.errorMessage.ifBlank { stringResource(R.string.timeline_empty) },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            }
            items(state.activities, key = { it.id }) { activity ->
                TimelineActivityItem(
                    activity = activity,
                    avatarUrl = state.pictureOf(activity.user),
                    pictureKnown = activity.user.id in state.userPictures || activity.user.id == state.user?.id,
                    onLoadPicture = { onEvent(TimelineEvent.LoadPicture(activity.user.id, activity.user.username)) },
                    objectPictureUrl = state.pictureOf(TimelineUser(activity.objectId, activity.objectTitle)),
                    objectPictureKnown = activity.objectId in state.userPictures || activity.objectId == state.user?.id,
                    onLoadObjectPicture = { onEvent(TimelineEvent.LoadPicture(activity.objectId, activity.objectTitle)) },
                    onCompleteObject = { onEvent(TimelineEvent.CompleteObject(activity)) },
                    isLandscape = isLandscape,
                    onUserClick = { user -> userPage(user.username, navigator) },
                    onObjectClick = { entry -> openObject(entry, state, navigator, mainViewModel) },
                    onSongEvent = { event -> onSongMenuEvent(event, activity.toSongUI()) }
                )
            }
            if (state.activities.isNotEmpty() && !state.isEndReached) {
                item(key = "more") {
                    TextButton(
                        onClick = { onEvent(TimelineEvent.LoadMore) },
                        enabled = !state.isFetchingMore,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                if (state.isFetchingMore) R.string.timeline_loading_more else R.string.timeline_load_more
                            )
                        )
                    }
                }
            }
        }
    }

    if (songInfo.isOpen) {
        songInfo.song?.let { song ->
            InfoDialogSong(song, songInfo.songPlugin) { songInfo = ShowSongInfoDialogOpen(false) }
        }
    }
    if (playlistsDialogOpen.isOpen && playlistsDialogOpen.songs.isNotEmpty()) {
        AddToPlaylistOrQueueDialog(
            songs = playlistsDialogOpen.songs,
            onDismissRequest = { playlistsDialogOpen = AddToPlaylistOrQueueDialogOpen(false) },
            mainViewModel = mainViewModel,
            viewModel = playlistDialogViewModel,
            onCreatePlaylistRequest = { playlistsDialogOpen = AddToPlaylistOrQueueDialogOpen(false) }
        )
    }
}

/** the users of the server: where to find people to follow */
@Composable
private fun TimelineUsers(
    state: TimelineState,
    onEvent: (TimelineEvent) -> Unit,
    navigator: DestinationsNavigator,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier.fillMaxSize()) {
        item(key = "usersHint") {
            Text(
                text = stringResource(R.string.timeline_users_hint),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        if (state.users.isEmpty() && !state.isUsersLoading) {
            item(key = "usersEmpty") {
                Text(
                    text = state.errorMessage.ifBlank { stringResource(R.string.timeline_users_empty) },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                )
            }
        }
        items(state.users, key = { it.id.ifBlank { it.username.lowercase() } }) { user ->
            TimelineUserRow(
                user = user,
                isFollowed = state.isFollowed(user),
                showFollowButton = !state.isMe(user.username),
                isLoading = state.userFollowLoading == user.username,
                pictureUrl = state.userPictures[user.id]?.takeIf { it.isNotBlank() },
                pictureKnown = user.id in state.userPictures,
                onLoadPicture = { onEvent(TimelineEvent.LoadPicture(user.id, user.username)) },
                onToggleFollow = { onEvent(TimelineEvent.ToggleFollowFor(user.username)) },
                onOpen = { userPage(user.username, navigator) }
            )
        }
        if (state.users.isNotEmpty() && !state.isUsersEndReached) {
            item(key = "usersMore") {
                TextButton(
                    onClick = { onEvent(TimelineEvent.LoadMoreUsers) },
                    enabled = !state.isUsersLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            if (state.isUsersLoading) R.string.timeline_loading_more else R.string.timeline_load_more
                        )
                    )
                }
            }
        }
    }
}

private const val TIMELINE_TAB_WALL = 0
private const val TIMELINE_TAB_USERS = 1
private const val LIST_FOLLOWING = "following"
private const val LIST_FOLLOWERS = "followers"

/** the page of a user, when the entry names one */
internal fun userPage(username: String, navigator: DestinationsNavigator) {
    if (username.isNotBlank()) navigator.navigate(TimelineUserScreenDestination(username = username))
}

/** what tapping the object of an entry does: play it, open its page, or nothing */
private fun openObject(
    activity: TimelineActivity,
    state: TimelineState,
    navigator: DestinationsNavigator,
    mainViewModel: MainViewModel
) {
    when (val target = activity.openTarget()) {
        is TimelineOpenTarget.PlaySong ->
            mainViewModel.onEvent(MainEvent.AddSongsToQueueAndPlay(target.song, state.activities.songsOfWall()))
        is TimelineOpenTarget.OpenAlbum -> Ampache2NavGraphs.navigateToAlbum(target.albumId)
        is TimelineOpenTarget.OpenArtist -> Ampache2NavGraphs.navigateToArtist(navigator, artistId = target.artistId, artist = null)
        is TimelineOpenTarget.OpenUser -> userPage(target.username, navigator)
        TimelineOpenTarget.None -> Unit
    }
}

/** the usual actions of a song row, as in every song list of the app */
