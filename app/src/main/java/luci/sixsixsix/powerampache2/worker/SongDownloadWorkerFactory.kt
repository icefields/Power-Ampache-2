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
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import luci.sixsixsix.powerampache2.domain.usecase.DownloadSongUseCase
import luci.sixsixsix.powerampache2.domain.usecase.podcasts.DownloadEpisodeUseCase
import javax.inject.Inject

class SongDownloadWorkerFactory @Inject constructor(
    private val downloadSongUseCase: DownloadSongUseCase,
    private val downloadEpisodeUseCase: DownloadEpisodeUseCase
): WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        // a request of another kind of work gets no worker of download: the library builds its own
        if (workerClassName != SongDownloadWorker::class.java.name) return null
        return SongDownloadWorker(
            downloadSongUseCase,
        downloadEpisodeUseCase,
            appContext,
            workerParameters
        )
    }
}
