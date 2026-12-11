package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import javax.inject.Inject

class AddSongToPlaylistUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(playlistId: String, songId: String) =
        repository.addSongToPlaylist(playlistId = playlistId, songId = songId)
}
