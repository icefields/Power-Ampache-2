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

import android.annotation.SuppressLint
import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_STRING
import luci.sixsixsix.powerampache2.domain.models.MediaType
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.usecase.DownloadSongUseCase
import luci.sixsixsix.powerampache2.domain.usecase.podcasts.DownloadEpisodeUseCase
import java.time.Duration
import java.util.UUID

@HiltWorker
class SongDownloadWorker @AssistedInject constructor(
    private val downloadSongUseCase: DownloadSongUseCase,
    private val downloadEpisodeUseCase: DownloadEpisodeUseCase,
    @Assisted val context: Context,
    @Assisted private val params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (params.inputData.getString(KEY_MEDIA_TYPE) == MediaType.PODCAST_EPISODE.name) {
            return@withContext downloadEpisode()
        }
        val authKey = params.inputData.getString(KEY_AUTH_TOKEN)
        //val username = params.inputData.getString(KEY_USERNAME)
        val songId = params.inputData.getString(KEY_SONG) ?: ERROR_STRING // this will make the following query return null

        //val firstUpdate = workDataOf(KEY_PROGRESS to 0, KEY_SONG to "${song.artist.name} - ${song.name}")
        try {
            downloadSongUseCase(songId)?.let { song ->
                val lastUpdate = workDataOf(KEY_PROGRESS to 100, KEY_SONG to "${song.artist.name} - ${song.name}")
                setProgress(lastUpdate)
                Result.success(workDataOf(KEY_RESULT_SONG to songId))
            } ?: run {
                Result.failure(
                    workDataOf(
                        KEY_RESULT_ERROR to "Song.mediaId, or Song, is null!, songId:$songId"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
//            Result.failure(
//                workDataOf(
//                    KEY_RESULT_ERROR to "cannot download/save file, " +
//                            "body or input stream NULL: ${e.printStackTrace()}"))
        }

//
//        dbDataSource.getSongById(songId)?.let { song ->
//            //val song = db.dao.getSongById(songId).toSong()
//
//            val firstUpdate = workDataOf(KEY_PROGRESS to 0, KEY_SONG to "${song.artist.name} - ${song.name}")
//            val lastUpdate = workDataOf(KEY_PROGRESS to 100, KEY_SONG to "${song.artist.name} - ${song.name}")
//
//            setProgress(firstUpdate)
//
//            try {
//                val inputStream = api.downloadSong(authKey = authKey!!, songId = songId)
//                val filepath = storageManager.saveSong(song, inputStream)
//                dbDataSource.addDownloadedSong(song, filepath)
//                setProgress(lastUpdate)
//                Result.success(workDataOf(KEY_RESULT_SONG to songId))
//            } catch (e: Exception) {
//                Result.failure(
//                    workDataOf(
//                        KEY_RESULT_ERROR to "cannot download/save file, " +
//                                "body or input stream NULL: ${e.printStackTrace()}"))
//            }
//        } ?: run {
//            Result.failure(
//                workDataOf(
//                    KEY_RESULT_ERROR to "Song.mediaId, or Song, is null!, songId:$songId"))
//        }
    }

    private suspend fun downloadEpisode(): Result {
        val episodeId = params.inputData.getString(KEY_SONG) ?: ERROR_STRING
        val multiUserId = params.inputData.getString(KEY_MULTI_USER_ID)
        // Nextcloud Music omits the podcast field of an episode: the enqueue site carried it here
        val podcastId = params.inputData.getString(KEY_PODCAST_ID)
        val podcastName = params.inputData.getString(KEY_PODCAST_NAME)
        return try {
            downloadEpisodeUseCase(episodeId, multiUserId, podcastId, podcastName)?.let { episode ->
                setProgress(workDataOf(KEY_PROGRESS to 100, KEY_SONG to episode.title))
                Result.success(workDataOf(KEY_RESULT_EPISODE to episodeId))
            } ?: Result.failure(
                workDataOf(KEY_RESULT_ERROR to "PodcastEpisode is null or not playable, episodeId:$episodeId"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
            // Result.failure(workDataOf(KEY_RESULT_ERROR to "cannot download/save episode: ${e.localizedMessage}"))
        }
    }

    companion object {
        private const val prefix = "luci.sixsixsix.powerampache2.worker."

        const val KEY_USERNAME = "${prefix}KEY_USERNAME"
        const val KEY_AUTH_TOKEN = "${prefix}KEY_AUTH_TOKEN"
        const val KEY_SONG = "${prefix}KEY_SONG"
        const val KEY_RESULT_SONG = "${prefix}KEY_RESULT_SONG"
        const val KEY_MEDIA_TYPE = "${prefix}KEY_MEDIA_TYPE"
        const val KEY_MULTI_USER_ID = "${prefix}KEY_MULTI_USER_ID"
        const val KEY_PODCAST_ID = "${prefix}KEY_PODCAST_ID"
        const val KEY_PODCAST_NAME = "${prefix}KEY_PODCAST_NAME"
        const val KEY_RESULT_EPISODE = "${prefix}KEY_RESULT_EPISODE"
        const val KEY_RESULT_ERROR = "${prefix}KEY_RESULT_ERROR"
        const val KEY_PROGRESS = "${prefix}KEY_PROGRESS"

        private const val KEY_WORKER_PREFERENCE = "${prefix}KEY_WORKER_PREFERENCE"
        private const val KEY_WORKER_PREFERENCE_ID = "${prefix}downloadWorkerId"

        suspend fun getDownloadWorkerId(context: Context):String = context
            .getSharedPreferences(KEY_WORKER_PREFERENCE, Context.MODE_PRIVATE)
            .getString(KEY_WORKER_PREFERENCE_ID, null) ?: run {
            // if not existent create one now
            L("resetting worker id")
            resetDownloadWorkerId(context)
        }

        suspend fun resetDownloadWorkerId(context: Context) =
            writeDownloadWorkerId(context, UUID.randomUUID().toString())

        @SuppressLint("ApplySharedPref")
        private suspend fun writeDownloadWorkerId(context: Context, newWorkerId: String): String = withContext(Dispatchers.IO) {
            val sharedPreferences = context.getSharedPreferences(KEY_WORKER_PREFERENCE, Context.MODE_PRIVATE)
            val editor = sharedPreferences.edit()
            editor.apply {
                putString(KEY_WORKER_PREFERENCE_ID, newWorkerId)
                commit()
            }
            return@withContext newWorkerId
        }

        suspend fun startSongDownloadWorker(
            context: Context,
            authToken: String,
            username: String,
            song: Song
        ): UUID = enqueueDownload(context, workDataOf(
            KEY_SONG to song.mediaId,
            KEY_AUTH_TOKEN to authToken,
            KEY_USERNAME to username))

        suspend fun startEpisodeDownloadWorker(
            context: Context,
            multiUserId: String,
            episodeId: String,
            podcastId: String,
            podcastName: String
        ): UUID = enqueueDownload(context, workDataOf(
            KEY_SONG to episodeId,
            KEY_MEDIA_TYPE to MediaType.PODCAST_EPISODE.name,
            KEY_MULTI_USER_ID to multiUserId,
            KEY_PODCAST_ID to podcastId,
            KEY_PODCAST_NAME to podcastName))

        private suspend fun enqueueDownload(context: Context, inputData: Data): UUID {
            val request = OneTimeWorkRequestBuilder<SongDownloadWorker>()
                .setInputData(inputData)
                .setConstraints(
                    Constraints(
                        requiresStorageNotLow = true,
                        requiredNetworkType = NetworkType.CONNECTED)
                ).setBackoffCriteria(
                    backoffPolicy = BackoffPolicy.LINEAR,
                    Duration.ofSeconds(10L)
                ).build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(getDownloadWorkerId(context), ExistingWorkPolicy.APPEND, request)
            return request.id
        }

        suspend fun stopAllDownloads(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(getDownloadWorkerId(context))
            // change worker name otherwise cannot restart work
            resetDownloadWorkerId(context)
        }
    }
}
