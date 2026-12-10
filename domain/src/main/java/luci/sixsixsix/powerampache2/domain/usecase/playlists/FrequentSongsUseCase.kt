package luci.sixsixsix.powerampache2.domain.usecase.playlists

import luci.sixsixsix.powerampache2.domain.SongsRepository
import javax.inject.Inject

class FrequentSongsUseCase @Inject constructor(private val repository: SongsRepository) {
    suspend operator fun invoke() = repository.getFrequentSongs()
}
