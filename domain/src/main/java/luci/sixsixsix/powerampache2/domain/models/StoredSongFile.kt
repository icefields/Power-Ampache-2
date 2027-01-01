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
package luci.sixsixsix.powerampache2.domain.models

/**
 * A music file already present in the custom download location.
 *
 * @param relativePath its path after the folder of the account: this is the file name of the song
 * on the server (`filename` of a song), folders included
 * @param uri the address the application reads the file with
 */
data class StoredSongFile(
    val relativePath: String,
    val uri: String
)

/** The two synchronisations the application can run in the background */
enum class SyncMode {
    /** reads every song of the server into the local cache */
    LIBRARY,

    /** adds the files of the custom download location to the downloaded songs */
    DOWNLOADS
}
