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
package luci.sixsixsix.powerampache2.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.Genre
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.plugin.info.PluginSongData
import luci.sixsixsix.powerampache2.domain.plugin.lyrics.PluginSongLyrics

interface SongsRepository {
    val offlineSongsFlow: StateFlow<List<Song>>

    suspend fun getSongs(fetchRemote: Boolean = true, query: String = "", offset: Int = 0): Flow<Resource<List<Song>>>
    suspend fun getSongFromId(songId: String, forceRemote: Boolean = false): Song?
    suspend fun getSongsFromAlbum(albumId: String, fetchRemote: Boolean = true): Flow<Resource<List<Song>>>
    suspend fun getRecentSongs(fetchRemote: Boolean = true): Flow<Resource<List<Song>>>
    suspend fun getNewestSongs(): Flow<Resource<List<Song>>>
    suspend fun getHighestSongs(): Flow<Resource<List<Song>>>
    suspend fun getFrequentSongs(): Flow<Resource<List<Song>>>
    suspend fun getFlaggedSongs(): Flow<Resource<List<Song>>>
    suspend fun getRandomSongs(): Flow<Resource<List<Song>>>
    suspend fun getSongsForQuickPlay(): Flow<Resource<List<Song>>>
    suspend fun getSongUri(song: Song): String
    suspend fun downloadSong(song: Song): Flow<Resource<Any>>
    suspend fun downloadSongs(songs: List<Song>)
    suspend fun getDownloadedSongById(songId: String): Song?
    suspend fun downloadSongAndAddToDb(songId: String): Song?
    suspend fun deleteDownloadedSong(song: Song): Flow<Resource<Any>>
    suspend fun isSongAvailableOffline(song: Song): Boolean
    suspend fun getSongShareLink(song: Song): Flow<Resource<String>>
    suspend fun rateSong(songId: String, rate: Int): Flow<Resource<Any>>
    suspend fun likeSong(id: String, like: Boolean): Flow<Resource<Any>>
    suspend fun scrobble(song: Song): Flow<Resource<Any>>
    suspend fun addToHistory(song: Song): Boolean
    suspend fun getSongsByGenre(genreId: Genre, fetchRemote: Boolean = true, offset: Int = 0): Flow<Resource<List<Song>>>

    /**
     * Reads every song of the server, page after page, and keeps them in the local cache.
     * @return how many songs were read
     */
    @Throws(Exception::class) suspend fun syncLibrary(): Int

    /**
     * Adds to the downloaded songs every music file of the custom download location whose
     * song is known: the songs already downloaded are skipped, the files without a song are left
     * alone. The whole library is read first when a file has no song in the cache.
     * @return how many files were added
     */
    @Throws(Exception::class) suspend fun syncDownloadedSongs(): Int

    suspend fun getPluginSongLyrics(songTitle: String, albumTitle: String, artistName: String): PluginSongLyrics
    suspend fun getPluginSongData(songId: String, songMbId: String, songTitle: String, albumTitle: String, artistName: String): PluginSongData
}
