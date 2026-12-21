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
package luci.sixsixsix.powerampache2.data.remote.datasource

import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.toLiveStream
import luci.sixsixsix.powerampache2.data.remote.dto.toLiveStreams
import luci.sixsixsix.powerampache2.data.remote.dto.validated
import luci.sixsixsix.powerampache2.domain.datasource.LiveStreamsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import javax.inject.Inject

/** The calls of the server for the radio stations. */
class LiveStreamsRemoteDataSourceImpl @Inject constructor(
    private val api: MainNetwork
) : LiveStreamsRemoteDataSource {

    override suspend fun getLiveStreams(
        authToken: String,
        filter: String?,
        exact: Boolean,
        offset: Int,
        limit: Int
    ): List<LiveStream> = api.getLiveStreams(
        authKey = authToken,
        filter = filter,
        exact = if (exact) 1 else 0,
        offset = offset,
        limit = limit
    ).validated().toLiveStreams()

    override suspend fun getLiveStream(authToken: String, id: String): LiveStream? = api.getLiveStream(
        authKey = authToken,
        filter = id
    ).validated().toLiveStream()
}
