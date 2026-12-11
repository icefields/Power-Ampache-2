/**
 * Copyright (C) 2026  Antonio Tari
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

import luci.sixsixsix.powerampache2.domain.common.sanitizeSortTerm

enum class ArtistSortOrder(val columnName: String) {
    NAME("name"),
    ALBUM_COUNT("albumcount"),
    SONG_COUNT("songcount"),
    YEAR_FORMED("yearformed"),
    LIKED("flag");

    /**
     * Single source of truth for artist ordering. LIKED keeps liked artists on
     * top regardless of direction; the direction applies to the secondary key.
     * Ties break on id.
     */
    fun comparator(order: SortOrder): Comparator<Artist> = when (this) {
        NAME -> order.directed<Artist, String> { sanitizeSortTerm(it.name) }
        ALBUM_COUNT -> order.directed { it.albumCount }
        SONG_COUNT -> order.directed { it.songCount }
        YEAR_FORMED -> order.directed { it.yearFormed }
        LIKED -> compareByDescending<Artist> { it.flag > 0 }
            .then(order.directed { sanitizeSortTerm(it.name) })
    }.thenBy { it.id }
}
