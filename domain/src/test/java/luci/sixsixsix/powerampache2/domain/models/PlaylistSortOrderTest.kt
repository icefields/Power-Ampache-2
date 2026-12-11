package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistSortOrderTest {

    private fun playlist(
        id: String,
        name: String = id,
        owner: String? = null,
        items: Int = 0,
        type: PlaylistType? = null,
        rating: Int = 0,
        flag: Int = 0
    ) = Playlist(
        id = id, name = name, owner = owner, items = items,
        type = type, rating = rating, flag = flag
    )

    private fun sorted(
        playlists: List<Playlist>,
        sort: PlaylistSortOrder,
        order: SortOrder = SortOrder.ASC,
        username: String? = null,
        isAdmin: Boolean = false
    ): List<String> = playlists
        .sortedWith(sort.comparator(order, username = username, isAdmin = isAdmin))
        .map { it.id }

    @Test
    fun `every option produces a comparator for both directions`() {
        val sample = listOf(playlist("a"), playlist("b"))
        PlaylistSortOrder.entries.forEach { sort ->
            SortOrder.entries.forEach { order ->
                assertEquals(2, sample.sortedWith(sort.comparator(order)).size)
            }
        }
    }

    @Test
    fun `name sorting honours direction`() {
        val playlists = listOf(playlist("1", "Roadburn"), playlist("2", "Brutal"))
        assertEquals(listOf("2", "1"), sorted(playlists, PlaylistSortOrder.NAME))
        assertEquals(listOf("1", "2"), sorted(playlists, PlaylistSortOrder.NAME, SortOrder.DESC))
    }

    @Test
    fun `owner sorting uses the owner name, null owners sort as empty`() {
        val playlists = listOf(
            playlist("1", owner = "zack"),
            playlist("2", owner = "admin"),
            playlist("3", owner = null)
        )
        assertEquals(listOf("3", "2", "1"), sorted(playlists, PlaylistSortOrder.OWNER))
        assertEquals(listOf("1", "2", "3"), sorted(playlists, PlaylistSortOrder.OWNER, SortOrder.DESC))
    }

    @Test
    fun `items sorting uses the song amount`() {
        val playlists = listOf(playlist("small", items = 5), playlist("big", items = 195))
        assertEquals(listOf("small", "big"), sorted(playlists, PlaylistSortOrder.ITEMS))
        assertEquals(listOf("big", "small"), sorted(playlists, PlaylistSortOrder.ITEMS, SortOrder.DESC))
    }

    @Test
    fun `type sorting groups public and private deterministically`() {
        val playlists = listOf(
            playlist("pub", type = PlaylistType.public),
            playlist("priv", type = PlaylistType.private)
        )
        // enum name ordering: private before public ascending, reversed descending
        assertEquals(listOf("priv", "pub"), sorted(playlists, PlaylistSortOrder.TYPE))
        assertEquals(listOf("pub", "priv"), sorted(playlists, PlaylistSortOrder.TYPE, SortOrder.DESC))
    }

    @Test
    fun `rating sorting honours direction`() {
        val playlists = listOf(playlist("low", rating = 1), playlist("high", rating = 5))
        assertEquals(listOf("low", "high"), sorted(playlists, PlaylistSortOrder.RATING))
        assertEquals(listOf("high", "low"), sorted(playlists, PlaylistSortOrder.RATING, SortOrder.DESC))
    }

    @Test
    fun `liked keeps liked playlists on top in both directions`() {
        val playlists = listOf(
            playlist("plainA", name = "Alpha"),
            playlist("likedZ", name = "Zeta", flag = 1),
            playlist("likedB", name = "Beta", flag = 1)
        )
        assertEquals(listOf("likedB", "likedZ", "plainA"), sorted(playlists, PlaylistSortOrder.LIKED))
        assertEquals(listOf("likedZ", "likedB", "plainA"), sorted(playlists, PlaylistSortOrder.LIKED, SortOrder.DESC))
    }

    @Test
    fun `liked rating keeps liked on top and sorts by rating within groups`() {
        val playlists = listOf(
            playlist("plainHigh", rating = 5),
            playlist("likedLow", rating = 1, flag = 1),
            playlist("likedHigh", rating = 4, flag = 1)
        )
        assertEquals(listOf("likedLow", "likedHigh", "plainHigh"), sorted(playlists, PlaylistSortOrder.LIKED_RATING))
        assertEquals(
            listOf("likedHigh", "likedLow", "plainHigh"),
            sorted(playlists, PlaylistSortOrder.LIKED_RATING, SortOrder.DESC)
        )
    }

    @Test
    fun `owned puts the current user's playlists first, then by name`() {
        val playlists = listOf(
            playlist("otherA", name = "Alpha", owner = "someoneelse"),
            playlist("mineZ", name = "Zeta", owner = "tester"),
            playlist("mineB", name = "Beta", owner = "TESTER") // case-insensitive ownership
        )
        assertEquals(
            listOf("mineB", "mineZ", "otherA"),
            sorted(playlists, PlaylistSortOrder.OWNED, username = "tester")
        )
    }

    @Test
    fun `owned treats admins as owner of every playlist`() {
        val playlists = listOf(
            playlist("b", name = "Beta", owner = "someoneelse"),
            playlist("a", name = "Alpha", owner = "tester")
        )
        // admin owns all, so the ordering falls back to name only
        assertEquals(
            listOf("a", "b"),
            sorted(playlists, PlaylistSortOrder.OWNED, username = "admin", isAdmin = true)
        )
    }

    @Test
    fun `owned with no username owns nothing`() {
        val playlists = listOf(
            playlist("b", name = "Beta", owner = "tester"),
            playlist("a", name = "Alpha", owner = "tester")
        )
        assertEquals(listOf("a", "b"), sorted(playlists, PlaylistSortOrder.OWNED, username = null))
    }

    @Test
    fun `default keeps the order the list had before the sort menu`() {
        val playlists = listOf(
            playlist("plainOther", name = "Alpha", owner = "someoneelse"),
            playlist("likedZ", name = "Zeta", flag = 1),
            playlist("ratedOther", rating = 5, owner = "someoneelse"),
            playlist("minePlain", name = "Theta", owner = "tester"),
            playlist("likedB", name = "Beta", rating = 3, flag = 1),
            playlist("ratedMine", rating = 5, owner = "tester")
        )
        // liked first (by rating inside), then rating from high to none (own
        // playlists first on equal rating), then name
        assertEquals(
            listOf("likedB", "likedZ", "ratedMine", "ratedOther", "minePlain", "plainOther"),
            sorted(playlists, PlaylistSortOrder.DEFAULT, username = "tester")
        )
    }

    @Test
    fun `default direction flips the name order inside a group only`() {
        val playlists = listOf(
            playlist("mineB", name = "Beta", owner = "tester"),
            playlist("mineA", name = "Alpha", owner = "tester"),
            playlist("otherA", name = "Alpha", owner = "someoneelse")
        )
        assertEquals(
            listOf("mineA", "mineB", "otherA"),
            sorted(playlists, PlaylistSortOrder.DEFAULT, username = "tester")
        )
        assertEquals(
            listOf("mineB", "mineA", "otherA"),
            sorted(playlists, PlaylistSortOrder.DEFAULT, SortOrder.DESC, username = "tester")
        )
    }

    @Test
    fun `ties break deterministically on id`() {
        val playlists = listOf(playlist("b", name = "Same"), playlist("a", name = "Same"))
        assertEquals(listOf("a", "b"), sorted(playlists, PlaylistSortOrder.NAME))
        assertEquals(
            sorted(playlists, PlaylistSortOrder.NAME),
            sorted(playlists.reversed(), PlaylistSortOrder.NAME)
        )
    }
}
