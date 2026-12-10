package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import javax.inject.Inject

class PlaylistRemoveSongUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(playlistId: String, songId: String) =
        repository.removeSongFromPlaylist(playlistId = playlistId, songId = songId)
}
