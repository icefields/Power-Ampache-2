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
package luci.sixsixsix.powerampache2.presentation.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.isUserOwner
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.domain.models.isSmartPlaylist
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.AddSongToPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.AddSongsToPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.CreateNewPlaylistAddSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.CreateNewPlaylistUseCase
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsFlow
import luci.sixsixsix.powerampache2.domain.usecase.playlists.PlaylistsUseCase
import luci.sixsixsix.powerampache2.presentation.models.SongUI
import luci.sixsixsix.powerampache2.player.MusicPlaylistManager
import luci.sixsixsix.powerampache2.presentation.models.toSong
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AddToPlaylistOrQueueDialogViewModel @Inject constructor(
    private val createNewPlaylistUseCase: CreateNewPlaylistUseCase,
    private val createNewPlaylistAddSongsUseCase: CreateNewPlaylistAddSongsUseCase,
    private val addSongToPlaylistUseCase: AddSongToPlaylistUseCase,
    private val addSongsToPlaylistUseCase: AddSongsToPlaylistUseCase,
    userFlowUseCase: UserFlowUseCase,
    playlistsFlow: PlaylistsFlow,
    private val playlistsUseCase: PlaylistsUseCase,
    private val playlistManager: MusicPlaylistManager,
    private val errorHandler: ErrorHandler
) : ViewModel() {
    var state by mutableStateOf(AddToPlaylistOrQueueDialogState())
    private var isEndOfDataReached: Boolean = false

    val playlistsStateFlow: StateFlow<List<Playlist>> =
        playlistsFlow().filterNotNull().distinctUntilChanged()
            .combine(userFlowUseCase().filterNotNull().distinctUntilChanged()) { playlists, user ->
                filterPlaylists(playlists, user)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), listOf())

    fun onEvent(event: AddToPlaylistOrQueueDialogEvent) {
        when (event) {
            is AddToPlaylistOrQueueDialogEvent.AddSongToPlaylist ->
                addSongToPlaylist(playlistId = event.playlistId, songId = event.song.mediaId)
            is AddToPlaylistOrQueueDialogEvent.CreatePlaylistAndAddSong ->
                createPlaylistAddSong(
                    playlistName = event.playlistName.ifBlank { UUID.randomUUID().toString() },
                    playlistType = event.playlistType,
                    songId = event.song.mediaId
                )
            is AddToPlaylistOrQueueDialogEvent.OnAddAlbumToQueue ->
                playlistManager.addToCurrentQueue(event.songs)
            is AddToPlaylistOrQueueDialogEvent.AddSongsToPlaylist ->
                addSongsToPlaylist(songs = event.songs, playlist =  event.playlist)
            is AddToPlaylistOrQueueDialogEvent.CreatePlaylistAndAddSongs ->
                createPlaylistAndAddSongs(event.playlistName, event.playlistType, event.songs)
        }
    }

    private fun getPlaylists(
        fetchRemote: Boolean = true,
        offset: Int = 0
    ) {
        viewModelScope.launch {
            playlistsUseCase(fetchRemote = fetchRemote, query = "", offset = offset)
                .collect { result ->
                    when (result) {
                        is Resource.Success -> {
                            result.data?.let {
                                L("viewmodel.getPlaylists playlists:", it.size)
                            }
                            isEndOfDataReached = (result.networkData?.isEmpty() == true && offset > 0)
                            L("viewmodel.getPlaylists is bottom reached?", isEndOfDataReached, "offset", offset, "size of new array", result.networkData?.size)
                        }
                        is Resource.Error -> {
                            L("ERROR PlaylistsViewModel", result.exception)
                        }
                        is Resource.Loading -> {
                            state = state.copy(isLoading = result.isLoading)
                        }
                    }
                }
        }
    }

    private fun filterPlaylists(playlists: List<Playlist>, user: User): List<Playlist> {
        val filteredList = mutableListOf<Playlist>()

        playlists.filterNot { it.isSmartPlaylist() }.forEach { playlist ->
            if (playlist.isUserOwner(user)) {
                filteredList.add(playlist)
            }
        }

        return filteredList
    }

    private fun createPlaylistAddSong(
        playlistName: String,
        playlistType: PlaylistType = PlaylistType.private,
        songId: String
    ) = viewModelScope.launch {
        createNewPlaylistUseCase(name = playlistName, playlistType = playlistType).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let {
                            addSongToPlaylist(playlistId = it.id, songId = songId)} }
                    is Resource.Error ->
                        state = state.copy(isPlaylistEditLoading = false)
                    is Resource.Loading ->
                        state = state.copy(isPlaylistEditLoading = result.isLoading)
                }
            }
    }

    private fun createPlaylistAndAddSongs(
        playlistName: String,
        playlistType: PlaylistType,
        songsToAdd: List<SongUI>
    ) = viewModelScope.launch {
        createNewPlaylistAddSongsUseCase(
            name = playlistName,
            playlistType = playlistType,
            songsToAdd = songsToAdd.map { it.toSong() }
        ).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let {
                            getPlaylists()
                            errorHandler.updateUserMessage("Playlist $playlistName created and songs added")
                        }
                    }
                    is Resource.Error ->
                        state = state.copy(isPlaylistEditLoading = false)
                    is Resource.Loading ->
                        state = state.copy(isPlaylistEditLoading = result.isLoading)
                }
            }
    }

    private fun addSongToPlaylist(playlistId: String, songId: String) = viewModelScope.launch {
        addSongToPlaylistUseCase(playlistId = playlistId, songId = songId).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let {
                            getPlaylists()
                            errorHandler.updateUserMessage("Song added to playlist")
                        }
                    }
                    is Resource.Error ->
                        state = state.copy(isPlaylistEditLoading = false)
                    is Resource.Loading ->
                        state = state.copy(isPlaylistEditLoading = result.isLoading)
                }
            }
    }

    private fun addSongsToPlaylist(playlist: Playlist, songs: List<SongUI>) = viewModelScope.launch {
        addSongsToPlaylistUseCase(
            playlist = playlist,
            songsToAdd = songs.map { it.toSong() }
        ).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let {
                            getPlaylists()
                            errorHandler.updateUserMessage("Songs added to playlist ${playlist.name}")
                        }
                    }
                    is Resource.Error ->
                        state = state.copy(isPlaylistEditLoading = false)
                    is Resource.Loading ->
                        state = state.copy(isPlaylistEditLoading = result.isLoading)
                }
            }
    }
}

data class AddToPlaylistOrQueueDialogState (
    val isLoading: Boolean = false,
    val isPlaylistEditLoading: Boolean = false,
)

sealed class AddToPlaylistOrQueueDialogEvent {
    data class OnAddAlbumToQueue(val songs: List<SongUI>): AddToPlaylistOrQueueDialogEvent()
    data class AddSongsToPlaylist(
        val songs: List<SongUI>, val playlist: Playlist
    ): AddToPlaylistOrQueueDialogEvent()
    data class CreatePlaylistAndAddSongs(
        val songs: List<SongUI>, val playlistName: String, val playlistType: PlaylistType
    ): AddToPlaylistOrQueueDialogEvent()
    data class AddSongToPlaylist(
        val song: SongUI, val playlistId: String
    ): AddToPlaylistOrQueueDialogEvent()
    data class CreatePlaylistAndAddSong(
        val song: SongUI, val playlistName: String, val playlistType: PlaylistType
    ): AddToPlaylistOrQueueDialogEvent()
}
