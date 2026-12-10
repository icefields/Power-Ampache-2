package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import javax.inject.Inject

class PlaylistLikeUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(playlistId: String, isLike: Boolean) =
        repository.likePlaylist(playlistId, isLike)
}
