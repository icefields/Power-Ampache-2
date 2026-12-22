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
package luci.sixsixsix.powerampache2.presentation.screens.livestreams

import luci.sixsixsix.powerampache2.domain.models.LiveStream

/** the list of the stations of the server, as the page shows it */
data class LiveStreamsState(
    val streams: List<LiveStream> = listOf(),
    val isLoading: Boolean = false,
    /** the message of the last error, null when there was none */
    val error: String? = null,
    /** true: a tap on a station opens its details; false: a tap plays it. A long press always opens them */
    val stationTapOpensDetails: Boolean = false,
)
