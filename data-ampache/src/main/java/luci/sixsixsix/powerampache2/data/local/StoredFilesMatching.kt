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
package luci.sixsixsix.powerampache2.data.local

import luci.sixsixsix.powerampache2.data.local.entities.SongFilenameRow
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile

/** a stored file with the song of the cache whose file name on the server it has */
data class StoredSongFileMatch(val file: StoredSongFile, val mediaId: String)

/**
 * A path of a file as a key of comparison: lower case, with slashes as separators and without
 * the slashes at its ends. A card ignores the case of names, so must the comparison.
 */
fun fileKey(path: String): String = path.trim().trim('/').replace('\\', '/').lowercase()

/** The path of a file kept under the custom download location, after the chosen folder. */
fun customLocationPath(parentPath: String, name: String): String =
    if (parentPath.isBlank()) name else parentPath + "/" + name

/** How many stored files have a song in the cache, downloaded or not. */
fun filesWithSong(files: List<StoredSongFile>, songFilenames: List<SongFilenameRow>): Int {
    val keys = songFilenames.map { fileKey(it.filename) }.filter { it.isNotBlank() }.toHashSet()
    return files.count { fileKey(it.relativePath) in keys }
}

/**
 * For every stored file, the cached song whose file name on the server is exactly its path after
 * the folder of the account.
 *
 * A song already downloaded is left out: its file is already known. A file without a song in the
 * cache is left alone. A path names one file: of two files with the same path only the first one
 * is kept. A song is matched with one file only.
 */
fun matchStoredFiles(
    files: List<StoredSongFile>,
    songFilenames: List<SongFilenameRow>,
    alreadyDownloaded: Set<String>
): List<StoredSongFileMatch> {
    val downloaded = alreadyDownloaded.map { it.lowercase() }.toHashSet()
    val songsByPath = HashMap<String, MutableList<String>>()
    for (row in songFilenames) {
        val key = fileKey(row.filename)
        val mediaId = row.mediaId.lowercase()
        // an empty file name on the server, or an empty id, names no file
        if (key.isBlank() || mediaId.isBlank() || mediaId in downloaded) continue
        songsByPath.getOrPut(key) { mutableListOf() }.add(row.mediaId)
    }
    val taken = HashSet<String>()
    val matchedPaths = HashSet<String>()
    val matches = ArrayList<StoredSongFileMatch>()
    for (file in files) {
        val key = fileKey(file.relativePath)
        // a path names one file: a second file with the same path is a copy and is left alone
        if (key in matchedPaths) continue
        val mediaId = songsByPath[key]?.firstOrNull { it.lowercase() !in taken } ?: continue
        taken.add(mediaId.lowercase())
        matchedPaths.add(key)
        matches.add(StoredSongFileMatch(file = file, mediaId = mediaId))
    }
    return matches
}
