package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.Playlist
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.Song
import javax.inject.Inject

class PlaylistEditUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(
        playlist: Playlist,
        newList: List<Song>
    ) = repository.editPlaylist(
            playlistId = playlist.id,
            playlistName = playlist.name,
            items = newList,
            owner = playlist.owner,
            playlistType = playlist.type ?: PlaylistType.private
        )

}
