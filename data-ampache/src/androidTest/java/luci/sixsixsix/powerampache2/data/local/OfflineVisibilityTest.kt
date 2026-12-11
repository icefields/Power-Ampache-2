package luci.sixsixsix.powerampache2.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.local.entities.AlbumEntity
import luci.sixsixsix.powerampache2.data.local.entities.ArtistEntity
import luci.sixsixsix.powerampache2.data.local.entities.CREDENTIALS_PRIMARY_KEY
import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistSongEntity
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Offline visibility consistency: the album/artist LISTS and the album/artist
 * DETAIL must agree on which downloaded songs are visible (the current
 * credentials' multiUserId). Regression suite for the phantom-album bug:
 * albums/artists appeared offline with a nonzero song count but opened empty,
 * because the list queries lacked the multiUserCondition the detail applies.
 */
@RunWith(AndroidJUnit4::class)
class OfflineVisibilityTest {

    private lateinit var db: MusicDatabase
    private lateinit var dao: MusicDao

    private val currentKey = multiuserDbKey("tester", "https://ampache.example.com")
    private val staleKey = "stale-key-from-an-old-install"

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            MusicDatabase::class.java
        ).build()
        dao = db.dao

        dao.updateCredentials(
            CredentialsEntity(
                username = "tester", password = "", authToken = "",
                serverUrl = "https://ampache.example.com", primaryKey = CREDENTIALS_PRIMARY_KEY
            )
        )

        // visible library: album a1 (1994) and a2 (2008), artist ar1 - all current key
        insertSong("s1", albumId = "a1", key = currentKey)
        insertSong("s2", albumId = "a1", key = currentKey)
        insertSong("s3", albumId = "a2", key = currentKey)
        // orphan rows: a stale multiUserId (e.g. downloads from an old install).
        // These must NOT produce phantom albums/artists or inflate counts.
        insertSong("x1", albumId = "a3", artistId = "ar9", key = staleKey)
        insertSong("x2", albumId = "a3", artistId = "ar9", key = staleKey)
        insertSong("x3", albumId = "a3", artistId = "ar9", key = staleKey)

        listOf(
            AlbumEntity(id = "a1", name = "Focus", artistName = "Cynic", year = 1994, artistId = "ar1", genre = emptyList(), multiUserId = currentKey),
            AlbumEntity(id = "a2", name = "Traced in Air", artistName = "Cynic", year = 2008, artistId = "ar1", genre = emptyList(), multiUserId = currentKey),
            // cached album with NO downloaded songs at all: must never appear offline
            AlbumEntity(id = "a4", name = "Never Downloaded", artistName = "Cynic", year = 2020, artistId = "ar1", genre = emptyList(), multiUserId = currentKey),
            // the stale rows' album, cached too: still must not appear (its songs are invisible)
            AlbumEntity(id = "a3", name = "Ghost Album", artistName = "Ghost", year = 2001, artistId = "ar9", genre = emptyList(), multiUserId = currentKey)
        ).forEach { dao.insertAlbums(listOf(it)) }
        listOf(
            ArtistEntity(id = "ar1", name = "Cynic", multiUserId = currentKey),
            ArtistEntity(id = "ar9", name = "Ghost", multiUserId = currentKey)
        ).forEach { dao.insertArtists(listOf(it)) }

        // playlists: p1 holds an openable song (s1) and an invisible one (x1),
        // p2 holds only the invisible one
        listOf(
            PlaylistEntity(id = "p1", name = "Mix", owner = "tester", multiUserId = currentKey),
            PlaylistEntity(id = "p2", name = "Ghost Mix", owner = "tester", multiUserId = currentKey)
        ).forEach { dao.insertPlaylists(listOf(it)) }
        listOf(
            PlaylistSongEntity(id = "ps1", songId = "s1", playlistId = "p1", position = 1, multiUserId = currentKey),
            PlaylistSongEntity(id = "ps2", songId = "x1", playlistId = "p1", position = 2, multiUserId = currentKey),
            PlaylistSongEntity(id = "ps3", songId = "x1", playlistId = "p2", position = 1, multiUserId = currentKey)
        ).forEach { dao.insertPlaylistSongs(listOf(it)) }
        Unit
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertSong(
        id: String,
        albumId: String,
        artistId: String = "ar1",
        key: String
    ) = dao.addDownloadedSong(
        DownloadedSongEntity(
            mediaId = id, title = id, albumId = albumId, albumName = "Album $albumId",
            artistId = artistId, artistName = "Artist $artistId", songUri = "/tmp/$id.mp3",
            bitrate = 0, channels = 0, name = id, disk = 1, averageRating = 0f,
            preciseRating = 0f, rating = 0f, relativePath = "", owner = "tester",
            flag = false, multiUserId = key,
            searchTitle = id, searchAlbum = "album $albumId", searchArtist = "artist $artistId"
        )
    )

    @Test
    fun offlineAlbumsContainOnlyAlbumsWhoseSongsAreVisibleToTheCurrentUser() = runTest {
        val ids = dao.generateOfflineAlbums("tester").map { it.id }
        assertEquals(setOf("a1", "a2"), ids.toSet())
    }

    @Test
    fun everyListedOfflineAlbumOpensWithItsSongs() = runTest {
        // list/detail consistency: the exact phantom-album regression
        dao.generateOfflineAlbums("tester").forEach { album ->
            val songs = dao.getOfflineSongsFromAlbum(album.id)
            assertTrue("album ${album.id} (${album.name}) lists but opens empty", songs.isNotEmpty())
            assertEquals("song count of album ${album.id}", songs.size, album.songCount)
        }
    }

    @Test
    fun generatedOfflineAlbumsExcludeStaleKeyRows() = runTest {
        val ids = dao.generateOfflineAlbums("tester").map { it.id }
        assertEquals(setOf("a1", "a2"), ids.toSet())
    }

    @Test
    fun offlineAlbumsByArtistExcludeStaleKeyRows() = runTest {
        val ids = dao.getOfflineAlbumsByArtist("ar1").map { it.id }
        assertEquals(setOf("a1", "a2"), ids.toSet())
        // ar9 has ONLY stale rows: it must have no offline albums at all
        assertTrue(dao.getOfflineAlbumsByArtist("ar9").isEmpty())
    }

    @Test
    fun generatedArtistSongCountsCountOnlyVisibleSongs() = runTest {
        // the reported bug: a nonzero count with an empty artist page
        val artists = dao.generateOfflineArtists("tester", "")
        assertEquals(listOf("ar1"), artists.map { it.id })
        assertEquals(3, artists.first().songCount)
        assertTrue(dao.generateOfflineArtists("tester", "ghost").isEmpty())
    }

    @Test
    fun artistPageCountsOnlyTheSongsItOpens() = runTest {
        assertEquals(3, dao.generateOfflineArtist("ar1")?.songCount)
        // ar9 has downloads, but none this user can open: no artist page data
        assertNull(dao.generateOfflineArtist("ar9"))
    }

    @Test
    fun artistPageAlbumsListNewestFirstOffline() = runTest {
        // same order as the online artist page: newest album first (a2 is 2008, a1 is 1994)
        assertEquals(listOf("a2", "a1"), dao.getOfflineAlbumsByArtist("ar1").map { it.id })
    }

    @Test
    fun songCountsMatchTheVisibleDetailSize() = runTest {
        dao.generateOfflineAlbums("tester").forEach { album ->
            assertEquals(
                "songCount mismatch on ${album.id}",
                dao.getOfflineSongsFromAlbum(album.id).size,
                album.songCount
            )
        }
    }

    @Test
    fun offlinePlaylistShowsOnlyTheSongsThisUserCanOpen() = runTest {
        // x1 has a download row this user cannot open: it must not be in the playlist
        assertEquals(listOf("s1"), dao.getOfflineSongsFromPlaylist("p1").map { it.mediaId })
        assertTrue(dao.getOfflineSongsFromPlaylist("p2").isEmpty())
    }

    @Test
    fun playlistWithoutSongsThisUserCanOpenIsNotListedOffline() = runTest {
        assertEquals(listOf("p1"), dao.searchOfflinePlaylists("").map { it.id })
        assertEquals(listOf("p1"), dao.playlistsOfflineFlow().first().map { it.id })
    }
}
