package luci.sixsixsix.powerampache2.presentation.screens.artists

import luci.sixsixsix.powerampache2.domain.models.Artist
import luci.sixsixsix.powerampache2.domain.models.ArtistSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder

data class ArtistsState (
    val artists: List<Artist> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val searchQuery: String = "",
    val isFetchingMore: Boolean = false,
    val sort: ArtistSortOrder = ArtistSortOrder.NAME,
    val order: SortOrder = SortOrder.ASC
)
