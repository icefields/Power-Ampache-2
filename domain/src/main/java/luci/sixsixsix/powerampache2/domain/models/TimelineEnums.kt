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

/**
 * What the user did, as the server names it. A value the app does not know is kept as
 * [UNKNOWN] and shown with the raw name, so a new action of a newer server still appears.
 */
enum class TimelineAction(val raw: String) {
    PLAY("play"),
    RATING("rating"),
    LIKE("userflag"),
    FOLLOW("follow"),
    SHOUT("shout"),
    UPLOAD("upload"),
    UNKNOWN("");

    companion object {
        fun fromRaw(raw: String?): TimelineAction =
            entries.firstOrNull { it.raw.isNotEmpty() && it.raw == raw?.lowercase()?.trim() } ?: UNKNOWN
    }
}

/** the kind of object an entry of the timeline refers to */
enum class TimelineObjectType(val raw: String) {
    SONG("song"),
    ALBUM("album"),
    ARTIST("artist"),
    VIDEO("video"),
    PODCAST_EPISODE("podcast_episode"),
    USER("user"),
    OTHER("");

    companion object {
        fun fromRaw(raw: String?): TimelineObjectType =
            entries.firstOrNull { it.raw.isNotEmpty() && it.raw == raw?.lowercase()?.trim() } ?: OTHER
    }
}
