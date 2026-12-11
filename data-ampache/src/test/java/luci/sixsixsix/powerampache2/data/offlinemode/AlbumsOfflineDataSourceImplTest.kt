package luci.sixsixsix.powerampache2.data.offlinemode

import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.AlbumEntity
import luci.sixsixsix.powerampache2.domain.models.AlbumSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AlbumsOfflineDataSourceImplTest {

    private val dao = mockk<MusicDao>()
    private val db = mockk<MusicDatabase>()
    private lateinit var dataSource: AlbumsOfflineDataSourceImpl

    private fun albumEntity(
        id: String,
        name: String,
        artistName: String = "Cynic",
        year: Int = 0,
        artUrl: String = "art-$id",
        rating: Int = 0,
        flag: Int = 0
    ) = AlbumEntity(
        id = id,
        name = name,
        artistName = artistName,
        year = year,
        artUrl = artUrl,
        rating = rating,
        flag = flag,
        genre = emptyList(),
        multiUserId = "u1"
    )

    // generated rows carry the offline art and placeholder metadata
    private val generatedFocus = albumEntity("a1", "Focus", year = -1, artUrl = "offline-art-a1")
    private val generatedTraced = albumEntity("a2", "Traced in Air", year = -1, artUrl = "offline-art-a2")
    private val generatedOther = albumEntity("a3", "Human", artistName = "Death", year = -1)

    @Before
    fun setup() {
        every { db.dao } returns dao
        // the data source reads db.dao in its constructor: stub first, then build
        dataSource = AlbumsOfflineDataSourceImpl(db)

        coEvery { dao.getOfflineAlbums() } returns listOf(
            // cached album: real metadata, but the offline art must win
            albumEntity("a1", "Focus", year = 1993, artUrl = "cached-art-a1", rating = 5, flag = 1)
        )
        coEvery { dao.generateOfflineAlbums(any()) } returns listOf(
            generatedFocus, generatedTraced, generatedOther
        )
    }

    private suspend fun getAlbums(
        query: String = "",
        sort: AlbumSortOrder = AlbumSortOrder.NAME,
        order: SortOrder = SortOrder.ASC
    ) = dataSource.getAlbums("tester", query, sort, order)

    @Test
    fun `blank query returns every generated album`() = runTest {
        assertEquals(3, getAlbums().size)
    }

    @Test
    fun `query filters by album name`() = runTest {
        val result = getAlbums(query = "focus")
        assertEquals(listOf("a1"), result.map { it.id })
    }

    @Test
    fun `query filters by artist name`() = runTest {
        val result = getAlbums(query = "death")
        assertEquals(listOf("a3"), result.map { it.id })
    }

    @Test
    fun `query is case insensitive`() = runTest {
        assertEquals(listOf("a2"), getAlbums(query = "TRACED").map { it.id })
        assertEquals(listOf("a2"), getAlbums(query = "traced").map { it.id })
    }

    @Test
    fun `query with no matches returns an empty list`() = runTest {
        assertTrue(getAlbums(query = "meshuggah").isEmpty())
    }

    @Test
    fun `filtering and sorting compose`() = runTest {
        // both Cynic albums match "cynic"; year DESC must order the cached real
        // year (1993) ahead of the uncached placeholder (-1)
        val result = getAlbums(query = "cynic", sort = AlbumSortOrder.YEAR, order = SortOrder.DESC)
        assertEquals(listOf("a1", "a2"), result.map { it.id })
    }

    @Test
    fun `cached album keeps its real metadata but uses the offline art`() = runTest {
        val focus = getAlbums(query = "focus").first()
        assertEquals(1993, focus.year)
        assertEquals(5, focus.rating)
        assertEquals(1, focus.flag)
        assertEquals("offline-art-a1", focus.artUrl)
    }

    @Test
    fun `uncached album uses the generated entity as-is`() = runTest {
        val traced = getAlbums(query = "traced").first()
        assertEquals(-1, traced.year)
        assertEquals("offline-art-a2", traced.artUrl)
    }

    @Test
    fun `liked sort puts the cached liked album first offline`() = runTest {
        val result = getAlbums(sort = AlbumSortOrder.LIKED)
        assertEquals("a1", result.first().id)
    }

    @Test
    fun `empty offline library returns empty without crashing`() = runTest {
        coEvery { dao.getOfflineAlbums() } returns emptyList()
        coEvery { dao.generateOfflineAlbums(any()) } returns emptyList()

        assertTrue(getAlbums().isEmpty())
        assertTrue(getAlbums(query = "anything").isEmpty())
    }
}
