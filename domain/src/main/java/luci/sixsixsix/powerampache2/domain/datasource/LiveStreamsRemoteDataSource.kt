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
package luci.sixsixsix.powerampache2.domain.datasource

import luci.sixsixsix.powerampache2.domain.models.LiveStream

/** The calls of the server for the radio stations. */
interface LiveStreamsRemoteDataSource {
    /**
     * The stations of the server. With [filter] only those whose name matches it; [exact] makes
     * the name match exactly instead of in part.
     */
    suspend fun getLiveStreams(
        authToken: String,
        filter: String? = null,
        exact: Boolean = false,
        offset: Int = 0,
        limit: Int = 0
    ): List<LiveStream>

    /** One station by its id, or null when the server has none with that id */
    suspend fun getLiveStream(authToken: String, id: String): LiveStream?
}
