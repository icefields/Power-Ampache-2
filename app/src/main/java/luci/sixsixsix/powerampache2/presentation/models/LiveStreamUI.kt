/*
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
package luci.sixsixsix.powerampache2.presentation.models

import luci.sixsixsix.powerampache2.domain.models.LiveStream
import luci.sixsixsix.powerampache2.domain.models.MediaKey
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/** A radio station as an item of the queue: it plays from its address, there is no file. */
@Parcelize
data class LiveStreamUI(
    val stream: LiveStream,
) : PlayableUI {
    override val key: MediaKey get() = stream.key
    override val title: String get() = stream.name.ifBlank { stream.siteUrl.ifBlank { stream.url } }
    override val subtitle: String get() = stream.codec.ifBlank { stream.siteUrl }
    /** a station has no picture on the server */
    override val imageUrl: String get() = ""
    /** a live stream has no known length */
    override val durationSec: Int get() = 0
    override val isDownloaded: Boolean get() = false

    val isPlayable: Boolean get() = stream.url.isNotBlank()

    /** the codec and the site of the station, written under its name when they are known */
    val details: String get() = listOf(stream.codec, stream.siteUrl).filter { it.isNotBlank() }.joinToString(" · ")
}

fun LiveStream.toLiveStreamUI() = LiveStreamUI(this)

/** the plain rows of the details window of a station: what is empty on the server is left out. The website is not among them: it is shown as a link. */
fun LiveStreamUI.infoRows(codecLabel: String, addressLabel: String, catalogLabel: String): List<Pair<String, String>> =
    listOf(
        codecLabel to stream.codec,
        addressLabel to stream.url,
        catalogLabel to stream.catalog
    ).filter { it.second.isNotBlank() }

/**
 * The type of the stream as the player needs it, from the codec the server gives. Null when the
 * codec is not one of those, so that the player finds the type out itself from the data.
 */
fun LiveStreamUI.mimeType(): String? = when (stream.codec.trim().lowercase()) {
    "mp3" -> "audio/mpeg"
    "ogg", "vorbis" -> "application/ogg"
    "opus" -> "audio/ogg"
    "aac" -> "audio/aac"
    "flac" -> "audio/flac"
    "alac" -> "audio/mp4"
    else -> null
}
