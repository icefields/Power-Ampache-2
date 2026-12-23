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
package luci.sixsixsix.powerampache2.domain.usecase.settings

import luci.sixsixsix.powerampache2.domain.AlbumsRepository
import luci.sixsixsix.powerampache2.domain.ArtistsRepository
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.SongsRepository
import javax.inject.Inject

/**
 * Reads the whole library of the server into the local cache: every song, every artist, every
 * album, and every playlist with all its songs. Returns how many songs were read.
 */
class SyncLibraryUseCase @Inject constructor(
    private val songsRepository: SongsRepository,
    private val artistsRepository: ArtistsRepository,
    private val albumsRepository: AlbumsRepository,
    private val playlistsRepository: PlaylistsRepository,
) {
    @Throws(Exception::class)
    suspend operator fun invoke(): Int {
        val songs = songsRepository.syncLibrary()
        artistsRepository.syncArtists()
        albumsRepository.syncAlbums()
        playlistsRepository.syncPlaylists()
        return songs
    }
}
