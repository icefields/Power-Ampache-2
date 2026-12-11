package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSortOrderTest {

    private fun artist(
        id: String,
        name: String = id,
        albumCount: Int = 0,
        songCount: Int = 0,
        yearFormed: Int = 0,
        flag: Int = 0
    ) = Artist(
        id = id, name = name, albumCount = albumCount,
        songCount = songCount, yearFormed = yearFormed, flag = flag
    )

    private fun sorted(
        artists: List<Artist>,
        sort: ArtistSortOrder,
        order: SortOrder = SortOrder.ASC
    ): List<String> = artists.sortedWith(sort.comparator(order)).map { it.id }

    @Test
    fun `every option produces a comparator for both directions`() {
        val sample = listOf(artist("a"), artist("b"))
        ArtistSortOrder.entries.forEach { sort ->
            SortOrder.entries.forEach { order ->
                assertEquals(2, sample.sortedWith(sort.comparator(order)).size)
            }
        }
    }

    @Test
    fun `name sorting honours direction`() {
        val artists = listOf(artist("1", "Ulcerate"), artist("2", "Anaal Nathrakh"))
        assertEquals(listOf("2", "1"), sorted(artists, ArtistSortOrder.NAME))
        assertEquals(listOf("1", "2"), sorted(artists, ArtistSortOrder.NAME, SortOrder.DESC))
    }

    @Test
    fun `album count sorting honours direction`() {
        val artists = listOf(artist("few", albumCount = 2), artist("many", albumCount = 11))
        assertEquals(listOf("few", "many"), sorted(artists, ArtistSortOrder.ALBUM_COUNT))
        assertEquals(listOf("many", "few"), sorted(artists, ArtistSortOrder.ALBUM_COUNT, SortOrder.DESC))
    }

    @Test
    fun `song count sorting honours direction`() {
        val artists = listOf(artist("few", songCount = 20), artist("many", songCount = 300))
        assertEquals(listOf("few", "many"), sorted(artists, ArtistSortOrder.SONG_COUNT))
        assertEquals(listOf("many", "few"), sorted(artists, ArtistSortOrder.SONG_COUNT, SortOrder.DESC))
    }

    @Test
    fun `year formed sorting honours direction`() {
        val artists = listOf(artist("old", yearFormed = 1988), artist("new", yearFormed = 2015))
        assertEquals(listOf("old", "new"), sorted(artists, ArtistSortOrder.YEAR_FORMED))
        assertEquals(listOf("new", "old"), sorted(artists, ArtistSortOrder.YEAR_FORMED, SortOrder.DESC))
    }

    @Test
    fun `liked keeps liked artists on top in both directions, secondary key follows direction`() {
        val artists = listOf(
            artist("plainA", name = "Alpha"),
            artist("likedZ", name = "Zeta", flag = 1),
            artist("likedB", name = "Beta", flag = 1)
        )
        assertEquals(listOf("likedB", "likedZ", "plainA"), sorted(artists, ArtistSortOrder.LIKED))
        assertEquals(listOf("likedZ", "likedB", "plainA"), sorted(artists, ArtistSortOrder.LIKED, SortOrder.DESC))
    }

    @Test
    fun `ties break deterministically on id`() {
        val artists = listOf(artist("b", name = "Same"), artist("a", name = "Same"))
        assertEquals(listOf("a", "b"), sorted(artists, ArtistSortOrder.NAME))
        assertEquals(sorted(artists, ArtistSortOrder.NAME), sorted(artists.reversed(), ArtistSortOrder.NAME))
    }
}
