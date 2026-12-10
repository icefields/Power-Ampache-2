package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import luci.sixsixsix.powerampache2.domain.models.Song
import javax.inject.Inject

class CreateNewPlaylistAddSongsUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(name: String, playlistType: PlaylistType, songsToAdd: List<Song>) =
        repository.createNewPlaylistAddSongs(name = name, playlistType = playlistType, songsToAdd = songsToAdd)
}
