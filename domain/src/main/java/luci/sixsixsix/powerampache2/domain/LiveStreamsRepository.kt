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
package luci.sixsixsix.powerampache2.domain

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import kotlinx.coroutines.flow.Flow

/** The radio stations of the server. Kept apart from the other repositories. */
interface LiveStreamsRepository {
    /** The stations of the server, all of them or only those whose name matches [filter] */
    suspend fun getLiveStreams(filter: String? = null, exact: Boolean = false): Flow<Resource<List<LiveStream>>>

    /** One station by its id */
    suspend fun getLiveStream(id: String): Flow<Resource<LiveStream>>
}
