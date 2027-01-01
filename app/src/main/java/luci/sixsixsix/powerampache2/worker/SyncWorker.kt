/**
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.UUID
import androidx.work.WorkerParameters
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dagger.hilt.EntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.data.SYNC_LOG
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.SyncMode
import luci.sixsixsix.powerampache2.domain.usecase.settings.SyncDownloadedSongsUseCase
import luci.sixsixsix.powerampache2.domain.usecase.settings.SyncLibraryUseCase

/**
 * Gives the worker of the synchronisation what it needs. The library of work builds this
 * worker by itself, so the factory of the downloads stays alone with the downloads.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncWorkerEntryPoint {
    fun syncLibrary(): SyncLibraryUseCase
    fun syncDownloadedSongs(): SyncDownloadedSongsUseCase
    fun errorHandler(): ErrorHandler
}

/**
 * A synchronisation in the background: the whole library of the server, or the music files
 * already present in the custom download location. The job keeps the network while it runs,
 * with the screen off. At the end one message goes to the snackbar and to the view of the
 * notifications.
 */
class SyncWorker(
    context: Context,
    private val params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val needs = EntryPointAccessors.fromApplication(applicationContext, SyncWorkerEntryPoint::class.java)
            .let { entry -> SyncNeeds(entry.syncLibrary(), entry.syncDownloadedSongs(), entry.errorHandler()) }
        val mode = params.inputData.getString(KEY_MODE)?.let { name -> SyncMode.entries.firstOrNull { it.name == name } }
            ?: return@withContext failedForUnknownMode(needs)
        Log.i(SYNC_LOG, "sync started: ${mode.name.lowercase()}")
        val message = try {
            val count = if (mode == SyncMode.LIBRARY) needs.syncLibrary() else needs.syncDownloadedSongs()
            applicationContext.getString(syncDoneMessage(mode), count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.i(SYNC_LOG, "sync failed: ${e.javaClass.simpleName} ${e.message}")
            needs.errorHandler.logError(e)
            applicationContext.getString(R.string.settings_sync_fail)
        }
        Log.i(SYNC_LOG, "sync finished: $message")
        // the same message reaches the snackbar and the view of the notifications
        needs.errorHandler.updateUserMessage(message)
        Result.success()
    }

    /** a request without a kind of sync: the person is told, nothing stays silent */
    private suspend fun failedForUnknownMode(needs: SyncNeeds): Result {
        needs.errorHandler.logError("sync started without a kind of sync")
        needs.errorHandler.updateUserMessage(applicationContext.getString(R.string.settings_sync_fail))
        return Result.failure()
    }

    companion object {
        private const val KEY_MODE = "mode"

        /** the name of the work of a synchronisation: a same one runs only once at a time */
        fun workName(mode: SyncMode) = "sync_" + mode.name.lowercase()

        /** Starts a synchronisation. A request of the same kind made while one runs is ignored. */
        fun start(context: Context, mode: SyncMode): UUID {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInputData(workDataOf(KEY_MODE to mode.name))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(workName(mode), ExistingWorkPolicy.KEEP, request)
            return request.id
        }
    }
}

/** What the worker of the synchronisation needs, read once from the graph of the application. */
private class SyncNeeds(
    val syncLibrary: SyncLibraryUseCase,
    val syncDownloadedSongs: SyncDownloadedSongsUseCase,
    val errorHandler: ErrorHandler
)

/** the message shown at the end of a synchronisation, with its count */
fun syncDoneMessage(mode: SyncMode): Int =
    if (mode == SyncMode.LIBRARY) R.string.settings_sync_library_done else R.string.settings_sync_downloads_done

/** Whether a synchronisation runs or waits for the network. */
fun isSyncRunning(workInfos: List<WorkInfo>): Boolean =
    workInfos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
