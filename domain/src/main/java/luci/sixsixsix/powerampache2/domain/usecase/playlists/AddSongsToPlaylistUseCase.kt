package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.Song
import javax.inject.Inject

class AddSongsToPlaylistUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(playlist: Playlist, songsToAdd: List<Song>) =
        repository.addSongsToPlaylist(playlist = playlist, songsToAdd = songsToAdd)
}
