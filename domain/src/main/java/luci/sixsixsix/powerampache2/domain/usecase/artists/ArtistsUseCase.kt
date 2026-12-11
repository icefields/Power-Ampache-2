/**
 * Copyright (C) 2025  Antonio Tari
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
package luci.sixsixsix.powerampache2.domain.usecase.artists

import luci.sixsixsix.powerampache2.domain.ArtistsRepository
import luci.sixsixsix.powerampache2.domain.models.ArtistSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import javax.inject.Inject

class ArtistsUseCase @Inject constructor(private val artistsRepository: ArtistsRepository) {
    suspend operator fun invoke(
        query: String,
        offset: Int = 0,
        fetchRemote: Boolean = true,
        sort: ArtistSortOrder = ArtistSortOrder.NAME,
        order: SortOrder = SortOrder.ASC
    ) = artistsRepository.getArtists(query = query, fetchRemote = fetchRemote, offset = offset, sort = sort, order = order)
}
