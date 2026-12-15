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

import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_INT

/** the user attached to an entry of the timeline: the server sends only these two */
data class TimelineUser(
    val id: String = "",
    val username: String = "",
) {
    companion object {
        fun emptyTimelineUser() = TimelineUser()
    }
}

/** scope of the stored wall entries: the wall of the current user, or of one user page */
const val TIMELINE_HOME_SCOPE = "home"

/**
 * One entry of the timeline: what a user did to an object, and when.
 *
 * The server names the object only by type and id. [objectTitle], [objectSubtitle] and
 * [imageUrl] are filled when the object itself has been loaded; until then the entry
 * shows its type and id.
 */
data class TimelineActivity(
    val id: String,
    val date: Long,
    val action: String,
    val objectType: String,
    val objectId: String,
    val user: TimelineUser,
    val objectTitle: String = "",
    val objectSubtitle: String = "",
    val imageUrl: String = "",
    // the album of the song of the entry: shown in the player and used to open the album
    val albumId: String = "",
    val albumName: String = "",
    val year: Int = ERROR_INT,
    // the artist of the song of the entry: its page opens from the menu of the song row
    val artistId: String = "",
) {
    fun isObjectResolved() = objectTitle.isNotBlank()

    fun withObject(title: String, subtitle: String, imageUrl: String) = copy(
        objectTitle = title,
        objectSubtitle = subtitle,
        imageUrl = imageUrl,
    )

    /** the entry with everything that is known about its object, as another copy of it holds it */
    fun withObjectDetails(
        title: String, subtitle: String, imageUrl: String, albumId: String, albumName: String, year: Int, artistId: String
    ) = copy(
        objectTitle = title,
        objectSubtitle = subtitle,
        imageUrl = imageUrl,
        albumId = albumId,
        albumName = albumName,
        year = year,
        artistId = artistId,
    )
}

/** the name, the image and, for a song, the album and the year of the object of an activity */
data class TimelineObject(
    val title: String,
    val subtitle: String,
    val imageUrl: String,
    val albumId: String = "",
    val albumName: String = "",
    val year: Int = ERROR_INT,
    // the artist of the song of the entry: its page opens from the menu of the song row
    val artistId: String = "",
)

/** how many entries of the timeline are asked from the server at once */
const val TIMELINE_PAGE_SIZE = 50
