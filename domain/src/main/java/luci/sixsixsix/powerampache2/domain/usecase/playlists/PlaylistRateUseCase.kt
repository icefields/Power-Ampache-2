package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import javax.inject.Inject

class PlaylistRateUseCase @Inject constructor(private val repository: PlaylistsRepository) {
    suspend operator fun invoke(playlistId: String, rating: Int) =
        repository.ratePlaylist(playlistId, rating)
}
