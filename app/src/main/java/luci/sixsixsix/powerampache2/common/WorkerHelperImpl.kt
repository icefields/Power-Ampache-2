package luci.sixsixsix.powerampache2.common

import android.content.Context
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.models.SyncMode
import luci.sixsixsix.powerampache2.domain.utils.WorkerHelper
import luci.sixsixsix.powerampache2.worker.SongDownloadWorker
import luci.sixsixsix.powerampache2.worker.SyncWorker
import luci.sixsixsix.powerampache2.worker.isSyncRunning
import java.util.UUID
import javax.inject.Inject

class WorkerHelperImpl @Inject constructor(
    @ApplicationContext private val context: Context
): WorkerHelper {
    override suspend fun startSyncWorker(mode: SyncMode): UUID = SyncWorker.start(context, mode)

    override fun runningSyncs(): Flow<Set<SyncMode>> {
        val manager = WorkManager.getInstance(context)
        val flows = SyncMode.entries.map { mode ->
            manager.getWorkInfosForUniqueWorkFlow(SyncWorker.workName(mode)).map { infos -> mode to infos }
        }
        return combine(flows) { states -> states.filter { (_, infos) -> isSyncRunning(infos) }.map { it.first }.toSet() }
    }

    override suspend fun startSongDownloadWorker(
        authToken: String,
        username: String,
        song: Song
    ): UUID = SongDownloadWorker.startSongDownloadWorker(context, authToken, username, song)

    override suspend fun startEpisodeDownloadWorker(
        multiUserId: String,
        episodeId: String,
        podcastId: String,
        podcastName: String
    ): UUID = SongDownloadWorker.startEpisodeDownloadWorker(
        context = context,
        multiUserId = multiUserId,
        episodeId = episodeId,
        podcastId = podcastId,
        podcastName = podcastName
    )
}
