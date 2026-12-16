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
package luci.sixsixsix.powerampache2.data

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.domain.LiveStreamsRepository
import luci.sixsixsix.powerampache2.domain.datasource.LiveStreamsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicError
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** The radio stations of the server. They are read from the server every time: the list is small. */
class LiveStreamsRepositoryImpl @Inject constructor(
    api: MainNetwork,
    db: MusicDatabase,
    private val errorHandler: ErrorHandler,
    private val remote: LiveStreamsRemoteDataSource,
) : BaseAmpacheRepository(api, db, errorHandler), LiveStreamsRepository {

    override suspend fun getLiveStreams(filter: String?, exact: Boolean): Flow<Resource<List<LiveStream>>> = flow {
        emit(Resource.Loading(true))
        emit(Resource.Success(data = remote.getLiveStreams(authToken(), filter, exact)))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getLiveStreams()", e, this) }

    override suspend fun getLiveStream(id: String): Flow<Resource<LiveStream>> = flow {
        emit(Resource.Loading(true))
        val stream = remote.getLiveStream(authToken(), id)
        if (stream == null) {
            // the id of a station the server does not have any more
            emit(
                Resource.Error(
                    message = "Not Found: $id",
                    exception = MusicException(
                        MusicError(errorAction = "live_stream", errorCode = "4704", errorMessage = "Not Found: $id", errorType = "empty")
                    )
                )
            )
        } else {
            emit(Resource.Success(data = stream))
        }
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getLiveStream()", e, this) }
}
