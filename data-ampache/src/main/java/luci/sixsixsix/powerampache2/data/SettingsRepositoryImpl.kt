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
package luci.sixsixsix.powerampache2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.toLocalSettings
import luci.sixsixsix.powerampache2.data.local.entities.toLocalSettingsEntity
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.SettingsRepository
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.settings.LocalSettings
import luci.sixsixsix.powerampache2.domain.models.settings.SortMode
import luci.sixsixsix.powerampache2.domain.utils.StorageManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    api: MainNetwork,
    private val db: MusicDatabase,
    private val errorHandler: ErrorHandler,
    private val storageManager: StorageManager
): BaseAmpacheRepository(api, db, errorHandler), SettingsRepository {

    override suspend fun getLocalSettings(username: String?) =
        dao.getSettings()?.toLocalSettings()
            ?: LocalSettings.defaultSettings(username)

    override suspend fun saveLocalSettings(localSettings: LocalSettings) =
        dao.writeSettings(localSettings.toLocalSettingsEntity())

    override suspend fun changeSortMode(sortMode: SortMode) {
        getUsername()?.let { username ->
            saveLocalSettings(getLocalSettings(username).copy(playlistSongsSorting = sortMode))
        }
    }

    override suspend fun toggleGlobalShuffle() =
        getUsername()?.let { username ->
            getLocalSettings(username).apply {
                val newValue = !isGlobalShuffleEnabled
                saveLocalSettings(copy(isGlobalShuffleEnabled = newValue))
            }.isGlobalShuffleEnabled
        } ?: throw Exception("toggleGlobalShuffle, error saving global shuffle")

    override suspend fun toggleOfflineMode() =
        getUsername()?.let { username ->
            getLocalSettings(username).apply {
                val newValue = !isOfflineModeEnabled
                saveLocalSettings(copy(isOfflineModeEnabled = newValue))
            }.isOfflineModeEnabled
        } ?: throw Exception("toggleOfflineMode, error ")

    override suspend fun deleteAllDownloadedSongs() = flow {
        L("deleteAllDownloadedSongs")
        emit(Resource.Loading(true))

        // delete every recorded episode file first, on all storage backends (app folders
        // and SAF): a row may only go when its file is verifiably gone, and every path
        // that survives deletion keeps its record for another try
        val failedEpisodePaths = db.podcastDao.getAllDownloadedEpisodePaths()
            .filterNot { path ->
                try {
                    storageManager.deleteEpisodeFile(path)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errorHandler.logError(e)
                    false
                }
            }
        // the folder wipe removes song files, artwork and leftovers. Its result decides
        // whether the song rows may go: a failed wipe keeps the records for a retry.
        val wipedAllStorage = storageManager.deleteAll()
        if (wipedAllStorage) {
            dao.deleteAllDownloadedSong()
        }
        db.podcastDao.deleteAllDownloadedEpisodes(keepPaths = failedEpisodePaths)
        L("after deleteAllDownloadedSongs db")

        if (failedEpisodePaths.isNotEmpty() || !wipedAllStorage) {
            // rows of surviving files stay: the settings screen reports the failure
            val reason = buildString {
                append("deleteAllDownloadedSongs incomplete: ")
                if (failedEpisodePaths.isNotEmpty()) append("${failedEpisodePaths.size} episode file(s) kept, ")
                if (!wipedAllStorage) append("folder wipe failed")
            }.trimEnd(',', ' ')
            emit(Resource.Error(data = Any(), exception = Exception(reason)))
        } else {
            emit(Resource.Success(data = Any(), networkData = Any()))
        }
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("deleteAllDownloadedSongs()", e, this) }
}
