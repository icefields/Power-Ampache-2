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
package luci.sixsixsix.powerampache2.domain.models

import luci.sixsixsix.powerampache2.domain.common.sanitizeSortTerm

enum class AlbumSortOrder(val columnName: String) {
    NAME("name"),
    YEAR("year"),
    ARTIST("artist"),
    RATING("rating"),
    AVERAGE_RATING("averagerating"),
    LIKED("flag"),
    LIKED_RATING("flag");

    /**
     * Single source of truth for album ordering (online TreeSet, offline
     * in-memory sort). LIKED variants keep liked albums on top regardless of
     * direction; the direction applies to the secondary key. Ties break on id.
     */
    fun comparator(order: SortOrder): Comparator<Album> = when (this) {
        NAME -> order.directed<Album, String> { sanitizeSortTerm(it.name) }
        YEAR -> order.directed { it.year }
        ARTIST -> order.directed { sanitizeSortTerm(it.artist.name.lowercase()) }
        RATING -> order.directed { it.rating }
        AVERAGE_RATING -> order.directed { it.averageRating }
        LIKED -> compareByDescending<Album> { it.flag > 0 }
            .then(order.directed { sanitizeSortTerm(it.name) })
        LIKED_RATING -> compareByDescending<Album> { it.flag > 0 }
            .then(order.directed { it.rating })
    }.thenBy { it.id }
}
