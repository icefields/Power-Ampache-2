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
package luci.sixsixsix.powerampache2.domain.usecase.livestreams

import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.LiveStreamsRepository
import luci.sixsixsix.powerampache2.domain.models.LiveStream
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** the stations of the server, all of them or those whose name matches a text */
class GetLiveStreamsUseCase @Inject constructor(
    private val liveStreamsRepository: LiveStreamsRepository
) {
    suspend operator fun invoke(filter: String? = null, exact: Boolean = false): Flow<Resource<List<LiveStream>>> =
        liveStreamsRepository.getLiveStreams(filter, exact)
}
