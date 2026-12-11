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
package luci.sixsixsix.powerampache2.data.utils

import java.io.File
import java.net.URI

/**
 * Turns a stored local path into a URI the player can open.
 *
 * Raw filesystem paths must be percent-encoded before they reach the player:
 * MediaItem.Builder.setUri(String) runs Uri.parse on the value, and characters
 * like '#' or '?' are URI delimiters there - the path is amputated at the first
 * '#' and media3's FileDataSource then fails with FileNotFound on the truncated
 * path. File.toURI() encodes '#', '?', '%', spaces and quotes, so the whole
 * path survives the round trip.
 *
 * Downloads to a custom SAF location store an already-encoded content:// URI,
 * which passes through untouched.
 */
object PlayUri {
    fun fromLocalPath(storedPath: String): String = when {
        storedPath.startsWith("content://") || storedPath.startsWith("file://") -> storedPath
        else -> File(storedPath).toURI().toString()
            // File.toURI() emits the RFC-legal single-slash "file:/" form;
            // normalize to the canonical "file:///" of Uri.fromFile.
            .replaceFirst(Regex("^file:/"), "file:///")
    }

    /**
     * The file a stored local path or the `file://` URI [fromLocalPath] built from it points to,
     * or null when the value is anything else (a `content://` URI of a custom download folder, a
     * remote address).
     */
    fun toFileOrNull(storedPathOrUri: String): File? = when {
        storedPathOrUri.startsWith("content://") -> null
        storedPathOrUri.startsWith("http://") || storedPathOrUri.startsWith("https://") -> null
        storedPathOrUri.startsWith("file:") -> try {
            File(URI(storedPathOrUri))
        } catch (e: Exception) {
            // not a well-formed file URI
            null
        }
        else -> File(storedPathOrUri)
    }
}
