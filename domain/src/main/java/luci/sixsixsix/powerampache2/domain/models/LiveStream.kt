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
package luci.sixsixsix.powerampache2.domain.models

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * A radio station the server knows. Its address is an audio stream that is played where it
 * is, there is no file of it on the server. It travels inside a [luci.sixsixsix.powerampache2.presentation.models.LiveStreamUI],
 * so it is parcelable like the other models.
 */
@Parcelize
data class LiveStream(
    val id: String,
    val name: String = "",
    /** the address of the audio stream */
    val url: String = "",
    /** the codec of the stream, for example mp3 or ogg */
    val codec: String = "",
    /** the page of the station on the web */
    val siteUrl: String = "",
    /** the catalog of the server the stream belongs to, empty when the server gives none */
    val catalog: String = "",
) : Parcelable {
    /** identifies the stream in the queue and in the player; it never passes for a song with the same id */
    val key: MediaKey get() = MediaKey(MediaType.LIVE_STREAM, id)
}
