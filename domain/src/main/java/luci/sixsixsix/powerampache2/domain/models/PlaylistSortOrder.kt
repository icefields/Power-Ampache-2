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

enum class PlaylistSortOrder(val columnName: String) {
    DEFAULT("flag"),
    NAME("name"),
    OWNER("owner"),
    ITEMS("items"),
    TYPE("type"),
    RATING("rating"),
    LIKED("flag"),
    LIKED_RATING("flag"),
    OWNED("owned");

    /**
     * Single source of truth for playlist ordering. LIKED and OWNED variants
     * keep their group on top regardless of direction; the direction applies
     * to the secondary key. Ties break on id.
     *
     * OWNED mirrors Playlist.isUserOwner: admins own every playlist, otherwise
     * ownership is the username matching the playlist owner, case-insensitive.
     *
     * DEFAULT is the order the list had before the sort menu existed (the
     * database order): liked first, then rating from high to none, then the
     * current user's playlists, then name. The direction applies to the name.
     */
    fun comparator(
        order: SortOrder,
        username: String? = null,
        isAdmin: Boolean = false
    ): Comparator<Playlist> {
        val owned: (Playlist) -> Boolean = { playlist ->
            isAdmin || (username != null && username.equals(playlist.owner, ignoreCase = true))
        }
        return when (this) {
            DEFAULT -> compareByDescending<Playlist> { it.flag > 0 }
                .thenByDescending { it.rating }
                .thenByDescending { owned(it) }
                .then(order.directed { sanitizeSortTerm(it.name) })
            NAME -> order.directed<Playlist, String> { sanitizeSortTerm(it.name) }
            OWNER -> order.directed { it.owner?.lowercase() ?: "" }
            ITEMS -> order.directed { it.items }
            TYPE -> order.directed { it.type?.name ?: "" }
            RATING -> order.directed { it.rating }
            LIKED -> compareByDescending<Playlist> { it.flag > 0 }
                .then(order.directed { sanitizeSortTerm(it.name) })
            LIKED_RATING -> compareByDescending<Playlist> { it.flag > 0 }
                .then(order.directed { it.rating })
            OWNED -> compareByDescending<Playlist> { owned(it) }
                .then(order.directed { sanitizeSortTerm(it.name) })
        }.thenBy { it.id }
    }
}
