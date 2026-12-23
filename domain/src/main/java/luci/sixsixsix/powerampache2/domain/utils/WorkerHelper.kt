package luci.sixsixsix.powerampache2.domain.utils

import luci.sixsixsix.powerampache2.domain.models.Song
import java.util.UUID

import kotlinx.coroutines.flow.Flow
import luci.sixsixsix.powerampache2.domain.models.SyncMode
interface WorkerHelper {
    /** Starts a synchronisation in the background; a second request of the same kind is ignored while one runs */
    suspend fun startSyncWorker(mode: SyncMode): UUID

    /** The synchronisations running or waiting for the network. */
    fun runningSyncs(): Flow<Set<SyncMode>>

    suspend fun startSongDownloadWorker(authToken: String, username: String, song: Song): UUID
    suspend fun startEpisodeDownloadWorker(
        multiUserId: String,
        episodeId: String,
        podcastId: String,
        podcastName: String
    ): UUID
}
