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

import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_INT
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** what tapping the object of an entry does */
sealed interface TimelineOpenTarget {
    data class PlaySong(val song: SongUI) : TimelineOpenTarget
    data class OpenAlbum(val albumId: String) : TimelineOpenTarget
    data class OpenArtist(val artistId: String) : TimelineOpenTarget
    data class OpenUser(val username: String) : TimelineOpenTarget
    data object None : TimelineOpenTarget
}

/** the song of an entry, when the entry is about a song and its name is known */
fun TimelineActivity.toSongUI(): SongUI? {
    if (TimelineObjectType.fromRaw(objectType) != TimelineObjectType.SONG) return null
    val name = objectTitle.trim()
    if (name.isEmpty()) return null
    return Song(
        mediaId = objectId,
        title = name,
        artist = MusicAttribute(id = "", name = objectSubtitle),
        album = MusicAttribute(id = albumId, name = albumName),
        imageUrl = imageUrl,
        year = year,
        rating = 0f,
        preciseRating = 0f,
        averageRating = 0f
    ).toSongUI()
}

/** the songs of a wall in wall order: what a tap plays and what it queues after it */
fun List<TimelineActivity>.songsOfWall(): List<SongUI> = mapNotNull { it.toSongUI() }

/**
 * Songs, albums, artists and a named user open; a follow names its user by id only, so
 * it opens once the name of that user is known.
 */
fun TimelineActivity.openTarget(): TimelineOpenTarget {
    if (TimelineAction.fromRaw(action) == TimelineAction.FOLLOW ||
        TimelineObjectType.fromRaw(objectType) == TimelineObjectType.USER
    ) {
        return if (objectTitle.isBlank()) TimelineOpenTarget.None else TimelineOpenTarget.OpenUser(objectTitle)
    }
    return when (TimelineObjectType.fromRaw(objectType)) {
        TimelineObjectType.SONG -> toSongUI()?.let { TimelineOpenTarget.PlaySong(it) } ?: TimelineOpenTarget.None
        TimelineObjectType.ALBUM -> TimelineOpenTarget.OpenAlbum(objectId)
        TimelineObjectType.ARTIST -> TimelineOpenTarget.OpenArtist(objectId)
        else -> TimelineOpenTarget.None
    }
}

/** a date of the server, given in seconds, in the format of the device; null when the date is unknown */
fun formatTimelineDate(epochSeconds: Int): String? {
    if (epochSeconds <= 0 || epochSeconds == ERROR_INT) return null
    return try {
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(epochSeconds * 1_000L))
    } catch (e: Exception) {
        null
    }
}
