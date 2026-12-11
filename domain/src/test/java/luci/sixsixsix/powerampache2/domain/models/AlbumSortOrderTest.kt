package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumSortOrderTest {

    private fun album(
        id: String,
        name: String = id,
        artistName: String = "artist",
        year: Int = 0,
        rating: Int = 0,
        averageRating: Float = 0f,
        flag: Int = 0
    ) = Album(
        id = id,
        name = name,
        artist = MusicAttribute(id = "ar-$artistName", name = artistName),
        year = year,
        rating = rating,
        averageRating = averageRating,
        flag = flag
    )

    private fun sorted(
        albums: List<Album>,
        sort: AlbumSortOrder,
        order: SortOrder = SortOrder.ASC
    ): List<String> = albums.sortedWith(sort.comparator(order)).map { it.id }

    @Test
    fun `every option produces a comparator for both directions`() {
        val sample = listOf(album("a"), album("b"))
        AlbumSortOrder.entries.forEach { sort ->
            SortOrder.entries.forEach { order ->
                assertEquals(2, sample.sortedWith(sort.comparator(order)).size)
            }
        }
    }

    @Test
    fun `name sorting is ascending and descending`() {
        val albums = listOf(album("1", "Zoom"), album("2", "Alpha"))
        assertEquals(listOf("2", "1"), sorted(albums, AlbumSortOrder.NAME))
        assertEquals(listOf("1", "2"), sorted(albums, AlbumSortOrder.NAME, SortOrder.DESC))
    }

    @Test
    fun `year sorting honours direction`() {
        val albums = listOf(album("old", year = 1994), album("new", year = 2008))
        assertEquals(listOf("old", "new"), sorted(albums, AlbumSortOrder.YEAR))
        assertEquals(listOf("new", "old"), sorted(albums, AlbumSortOrder.YEAR, SortOrder.DESC))
    }

    @Test
    fun `artist sorting uses the artist name`() {
        val albums = listOf(album("1", artistName = "Ulcerate"), album("2", artistName = "Anaal Nathrakh"))
        assertEquals(listOf("2", "1"), sorted(albums, AlbumSortOrder.ARTIST))
        assertEquals(listOf("1", "2"), sorted(albums, AlbumSortOrder.ARTIST, SortOrder.DESC))
    }

    @Test
    fun `rating sorting honours direction`() {
        val albums = listOf(album("low", rating = 1), album("high", rating = 5))
        assertEquals(listOf("low", "high"), sorted(albums, AlbumSortOrder.RATING))
        assertEquals(listOf("high", "low"), sorted(albums, AlbumSortOrder.RATING, SortOrder.DESC))
    }

    @Test
    fun `REGRESSION average rating compares the two albums, not an album with itself`() {
        // the old comparator computed a.rating.compareTo(a.averageRating):
        // these values make the self-comparison disagree with the real ordering
        val lowAverage = album("lowAvg", rating = 5, averageRating = 1.0f)
        val highAverage = album("highAvg", rating = 1, averageRating = 4.0f)
        val albums = listOf(lowAverage, highAverage)

        assertEquals(listOf("lowAvg", "highAvg"), sorted(albums, AlbumSortOrder.AVERAGE_RATING))
        assertEquals(listOf("highAvg", "lowAvg"), sorted(albums, AlbumSortOrder.AVERAGE_RATING, SortOrder.DESC))
    }

    @Test
    fun `comparator is antisymmetric for every option (TreeSet contract)`() {
        val sample = listOf(
            album("a", name = "Same", rating = 3, averageRating = 2.5f, flag = 1),
            album("b", name = "Same", rating = 3, averageRating = 2.5f, flag = 0),
            album("c", name = "Other", rating = 1, averageRating = 4.5f, flag = 0)
        )
        AlbumSortOrder.entries.forEach { sort ->
            SortOrder.entries.forEach { order ->
                val comparator = sort.comparator(order)
                for (x in sample) for (y in sample) {
                    assertEquals(
                        "contract violated for $sort/$order on ${x.id}/${y.id}",
                        Integer.signum(comparator.compare(x, y)),
                        -Integer.signum(comparator.compare(y, x))
                    )
                }
            }
        }
    }

    @Test
    fun `liked keeps liked albums on top in both directions, secondary key follows direction`() {
        val albums = listOf(
            album("plainA", name = "Alpha"),
            album("likedZ", name = "Zeta", flag = 1),
            album("likedB", name = "Beta", flag = 1)
        )
        assertEquals(
            listOf("likedB", "likedZ", "plainA"),
            sorted(albums, AlbumSortOrder.LIKED)
        )
        assertEquals(
            listOf("likedZ", "likedB", "plainA"),
            sorted(albums, AlbumSortOrder.LIKED, SortOrder.DESC)
        )
    }

    @Test
    fun `liked rating keeps liked on top and sorts by rating within groups`() {
        val albums = listOf(
            album("plainHigh", rating = 5),
            album("likedLow", rating = 1, flag = 1),
            album("likedHigh", rating = 4, flag = 1)
        )
        assertEquals(listOf("likedLow", "likedHigh", "plainHigh"), sorted(albums, AlbumSortOrder.LIKED_RATING))
        assertEquals(
            listOf("likedHigh", "likedLow", "plainHigh"),
            sorted(albums, AlbumSortOrder.LIKED_RATING, SortOrder.DESC)
        )
    }

    @Test
    fun `ties break deterministically on id`() {
        val albums = listOf(album("b", name = "Same"), album("a", name = "Same"))
        assertEquals(listOf("a", "b"), sorted(albums, AlbumSortOrder.NAME))
        assertTrue(sorted(albums, AlbumSortOrder.NAME) == sorted(albums.reversed(), AlbumSortOrder.NAME))
    }
}
