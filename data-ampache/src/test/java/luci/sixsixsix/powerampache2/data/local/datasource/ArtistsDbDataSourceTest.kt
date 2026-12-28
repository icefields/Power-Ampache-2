package luci.sixsixsix.powerampache2.data.local.datasource

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.ModelFixtures
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.ArtistEntity
import luci.sixsixsix.powerampache2.data.local.multiuserDbKey
import luci.sixsixsix.powerampache2.domain.common.normalizeForSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ArtistsDbDataSourceTest {

    private val dao = mockk<MusicDao>()
    private val db = mockk<MusicDatabase>()
    private lateinit var dataSource: ArtistsDbDataSourceImpl

    private val key = multiuserDbKey("tester", "https://ampache.example.com")

    @Before
    fun setup() {
        every { db.dao } returns dao
        // the data source starts the flow of the recommended artists in its constructor: answer it first
        every { dao.getRecommendedArtists() } returns flowOf(emptyList())
        // the data source reads db.dao in its constructor: stub first, then build
        dataSource = ArtistsDbDataSourceImpl(db)
    }

    @Test
    fun `the songs of an artist come from the query that knows the album artist`() = runTest {
        coEvery { dao.getSongsOfArtist("9") } returns listOf(ModelFixtures.songEntity("a1"), ModelFixtures.songEntity("b1"))
        assertEquals(listOf("a1", "b1"), dataSource.getSongsFromArtist("9").map { it.mediaId })
        // the old query, which misses the songs of the album artist, is not read any more
        coVerify(exactly = 0) { dao.getSongsFromArtist(any()) }
    }

    @Test
    fun `an artist without songs gives an empty list`() = runTest {
        coEvery { dao.getSongsOfArtist("9") } returns listOf()
        assertEquals(emptyList<String>(), dataSource.getSongsFromArtist("9").map { it.mediaId })
    }

    @Test
    fun `the artist is read by its id and mapped`() = runTest {
        coEvery { dao.getArtist("9") } returns ArtistEntity(id = "9", name = "Game", multiUserId = key)
        assertEquals("9", dataSource.getArtist("9")?.id)
        coEvery { dao.getArtist("8") } returns null
        assertNull(dataSource.getArtist("8"))
    }

    @Test
    fun `the search reads the text prepared for the search`() = runTest {
        coEvery { dao.searchArtist("game".normalizeForSearch()) } returns listOf(ArtistEntity(id = "9", name = "Game", multiUserId = key))
        assertEquals(listOf("9"), dataSource.getArtists("game").map { it.id })
    }
}
