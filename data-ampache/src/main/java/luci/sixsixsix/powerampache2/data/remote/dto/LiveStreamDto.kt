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
package luci.sixsixsix.powerampache2.data.remote.dto

import luci.sixsixsix.powerampache2.domain.models.LiveStream
import com.google.gson.annotations.SerializedName

/** A radio station as the server sends it: an address that is played, not a file of the server. */
data class LiveStreamDto(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("url")
    val url: String? = null,
    @SerializedName("codec")
    val codec: String? = null,
    @SerializedName("catalog")
    val catalog: String? = null,
    @SerializedName("site_url")
    val siteUrl: String? = null,
)

/** The answer of the call for the list: the stations under the key `live_stream` */
data class LiveStreamsResponse(
    @SerializedName("live_stream")
    val liveStreams: List<LiveStreamDto>? = null,
) : AmpacheBaseResponse()

/** The answer of the call for one station */
data class LiveStreamResponse(
    @SerializedName("live_stream")
    val liveStream: LiveStreamDto? = null,
) : AmpacheBaseResponse()

fun LiveStreamDto.toLiveStream() = LiveStream(
    id = id,
    name = name ?: "",
    url = url ?: "",
    codec = codec ?: "",
    siteUrl = siteUrl ?: "",
    catalog = catalog ?: "",
)

fun LiveStreamsResponse.toLiveStreams() = liveStreams?.map { it.toLiveStream() } ?: listOf()

fun LiveStreamResponse.toLiveStream() = liveStream?.toLiveStream()
