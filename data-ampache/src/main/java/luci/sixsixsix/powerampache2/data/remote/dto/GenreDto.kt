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
package luci.sixsixsix.powerampache2.data.remote.dto


import com.google.gson.annotations.SerializedName
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_INT
import luci.sixsixsix.powerampache2.domain.models.Genre

data class GenreDto(
    @SerializedName("id")
    val id: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("albums")
    val albums: Int? = null,
    @SerializedName("artists")
    val artists: Int? = null,
    @SerializedName("songs")
    val songs: Int? = null,
    @SerializedName("videos")
    val videos: Int? = null,
    @SerializedName("playlists")
    val playlists: Int? = null,
    @SerializedName("live_streams")
    val liveStreams: Int? = null
)

data class GenresResponse(
    @SerializedName("genre") val genres: List<GenreDto>?,
    @SerializedName("tag") val tags: List<GenreDto>?, // for servers 3 and 4
) : AmpacheBaseResponse()

/**
 * The genres of the answer: `genre` on servers 5 and newer, `tag` on servers 3 and 4.
 * A server that answers without a list has none.
 */
fun GenresResponse.genreList(): List<GenreDto> = genres ?: tags ?: listOf()

fun GenreDto.toGenre() = Genre(
    id = id,
    name = name,
    albums = albums ?: ERROR_INT,
    artists = artists ?: ERROR_INT,
    songs = songs ?: ERROR_INT,
    playlists = playlists ?: ERROR_INT
)
