package luci.sixsixsix.powerampache2.data.offlinemode

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.local.MusicDao
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.entities.ArtistEntity
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.multiuserDbKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ArtistsOfflineDataSourceTest {

    private val dao = mockk<MusicDao>()
    private val db = mockk<MusicDatabase>()
    private lateinit var dataSource: ArtistsOfflineDataSourceImpl

    private val key = multiuserDbKey("tester", "https://ampache.example.com")

    @Before
    fun setup() {
        every { db.dao } returns dao
        // the data source reads db.dao in its constructor: stub first, then build
        dataSource = ArtistsOfflineDataSourceImpl(db)
    }

    private fun downloaded(id: String) = DownloadedSongEntity(
        mediaId = id, title = id, albumId = "Game", albumName = "Game",
        artistId = "9", artistName = "Game", songUri = "/tmp/$id.mp3",
        bitrate = 0, channels = 0, name = id, disk = 1, averageRating = 0f,
        preciseRating = 0f, rating = 0f, relativePath = "", owner = "tester",
        flag = false, multiUserId = key, searchTitle = id, searchAlbum = "game", searchArtist = "game"
    )

    @Test
    fun `the downloaded songs of an artist come from the query that knows the album artist`() = runTest {
        coEvery { dao.getOfflineSongsOfArtist("9") } returns listOf(downloaded("a1"), downloaded("b1"))
        assertEquals(listOf("a1", "b1"), dataSource.getSongsFromArtist("9").map { it.mediaId })
        // the old query, which misses the songs of the album artist, is not read any more
        coVerify(exactly = 0) { dao.getOfflineSongsFromArtist(any()) }
    }

    @Test
    fun `an artist without downloaded songs gives an empty list`() = runTest {
        coEvery { dao.getOfflineSongsOfArtist("9") } returns listOf()
        assertEquals(emptyList<String>(), dataSource.getSongsFromArtist("9").map { it.mediaId })
    }

    @Test
    fun `the artist page is read from the downloads and mapped`() = runTest {
        coEvery { dao.generateOfflineArtist("9") } returns ArtistEntity(id = "9", name = "Game", multiUserId = key)
        assertEquals("9", dataSource.getArtist("9")?.id)
        coEvery { dao.generateOfflineArtist("8") } returns null
        assertNull(dataSource.getArtist("8"))
    }

    @Test
    fun `the list of the account is read from the downloads`() = runTest {
        coEvery { dao.generateOfflineArtists("tester", "") } returns listOf(ArtistEntity(id = "9", name = "Game", multiUserId = key))
        assertEquals(listOf("9"), dataSource.getArtists("tester", "").map { it.id })
    }
}
