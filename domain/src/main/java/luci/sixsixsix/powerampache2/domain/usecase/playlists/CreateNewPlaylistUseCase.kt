package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.models.PlaylistType
import javax.inject.Inject

class CreateNewPlaylistUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(name: String, playlistType: PlaylistType) =
        repository.createNewPlaylist(name = name, playlistType = playlistType)
}
