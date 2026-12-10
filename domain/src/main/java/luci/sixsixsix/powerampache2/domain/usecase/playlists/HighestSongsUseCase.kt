package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.SongsRepository
import javax.inject.Inject

class HighestSongsUseCase @Inject constructor(private val repository: SongsRepository) {
    suspend operator fun invoke() = repository.getHighestSongs()
}
