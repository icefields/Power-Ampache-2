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
import luci.sixsixsix.powerampache2.data.local.entities.HistoryEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clearing the cache keeps what the downloaded songs need: a downloaded song, its album, its
 * artist and its album artist, the playlists holding it with their downloaded entries, and the
 * lines of the history of a downloaded song. The downloads themselves are never touched.
 */
@RunWith(AndroidJUnit4::class)
class ClearCacheKeepsDownloadsTest {

    private lateinit var db: MusicDatabase
    private lateinit var dao: MusicDao

    private val currentKey = multiuserDbKey("tester", "https://ampache.example.com")
    private val otherKey = "another-account"

    @Before
    fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            MusicDatabase::class.java
        ).build()
        dao = db.dao
        dao.updateCredentials(
            CredentialsEntity(
                username = "tester", password = "***", authToken = "",
                serverUrl = "https://ampache.example.com", primaryKey = CREDENTIALS_PRIMARY_KEY
            )
        )
        // downloads of this account: s1 by ar1 on al1, s2 by ar2 on al1 (album artist ar9); one of another account
        listOf(
            downloaded("s1", "ar1", "al1", "ar1"), downloaded("s2", "ar2", "al1", "ar9"),
            downloaded("x1", "ar5", "al5", "ar5").copy(multiUserId = otherKey)
        ).forEach { dao.addDownloadedSong(it) }
        // the cache of this account: the downloaded songs, a song never downloaded; and a row of another account
        listOf(
            song("s1", "ar1", "al1"), song("s2", "ar2", "al1"), song("n1", "ar7", "al7"),
            song("x1", "ar5", "al5").copy(multiUserId = otherKey)
        ).forEach { dao.insertSongs(listOf(it)) }
        listOf(
            AlbumEntity(id = "al1", name = "Game", artistName = "Artist", year = 0, artistId = "ar1", genre = emptyList(), multiUserId = currentKey),
            AlbumEntity(id = "al7", name = "Solo", artistName = "Artist", year = 0, artistId = "ar7", genre = emptyList(), multiUserId = currentKey)
        ).forEach { dao.insertAlbums(listOf(it)) }
        listOf("ar1", "ar2", "ar7", "ar9").forEach { dao.insertArtists(listOf(ArtistEntity(id = it, name = "Artist $it", multiUserId = currentKey))) }
        // p1 holds a downloaded song and another one; p2 holds only a song never downloaded
        listOf(
            PlaylistEntity(id = "p1", name = "Mix", owner = "tester", multiUserId = currentKey),
            PlaylistEntity(id = "p2", name = "None", owner = "tester", multiUserId = currentKey)
        ).forEach { dao.insertPlaylists(listOf(it)) }
        listOf(
            PlaylistSongEntity(id = "p1-s1", songId = "s1", playlistId = "p1", position = 1, multiUserId = currentKey),
            PlaylistSongEntity(id = "p1-n1", songId = "n1", playlistId = "p1", position = 2, multiUserId = currentKey),
            PlaylistSongEntity(id = "p2-n1", songId = "n1", playlistId = "p2", position = 1, multiUserId = currentKey)
        ).forEach { dao.insertPlaylistSongs(listOf(it)) }
        dao.addSongsToHistory(
            listOf(
                HistoryEntity(mediaId = "s1", playCount = 1, multiUserId = currentKey),
                HistoryEntity(mediaId = "n1", playCount = 1, multiUserId = currentKey)
            )
        )
        Unit
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun song(id: String, artistId: String, albumId: String) = SongEntity(
        mediaId = id, title = id, albumId = albumId, albumName = "Album",
        artistId = artistId, artistName = "Artist $artistId",
        songUrl = "", imageUrl = "",
        bitrate = 0, streamBitrate = 0, catalog = 0, channels = 0, composer = "",
        filename = "$id.mp3", playCount = 0, playlistTrackNumber = 0, rateHz = 0,
        size = 0, time = null, trackNumber = 0, year = 0, name = id, disk = 0,
        diskSubtitle = "", mbId = "", comment = "", language = "", lyrics = "",
        albumMbId = "", artistMbId = "", albumArtistMbId = "",
        averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f,
        multiUserId = currentKey
    )

    private fun downloaded(id: String, artistId: String, albumId: String, albumArtistId: String) = DownloadedSongEntity(
        mediaId = id, title = id, albumId = albumId, albumName = "Album",
        artistId = artistId, artistName = "Artist $artistId",
        albumArtist = MusicAttribute(id = albumArtistId, name = "Artist $albumArtistId"),
        songUri = "/tmp/$id.mp3",
        bitrate = 0, channels = 0, name = id, disk = 1, averageRating = 0f,
        preciseRating = 0f, rating = 0f, relativePath = "", owner = "tester",
        flag = false, multiUserId = currentKey,
        searchTitle = id, searchAlbum = "album", searchArtist = "artist $artistId"
    )

    /** a raw read of the database, to check a table without depending on a reader of the application */
    private fun rowsOf(sql: String): Set<String> = db.openHelper.readableDatabase.query(sql).use { cursor ->
        buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    @Test
    fun clearingTheSongsKeepsTheDownloadedOnes() = runTest {
        dao.clearSongs()
        // kept: the two downloaded songs of this account and the row of another account whose song is downloaded there
        assertEquals(setOf("s1", "s2", "x1"), rowsOf("SELECT mediaId FROM songentity"))
    }

    @Test
    fun clearingTheAlbumsKeepsTheOnesWithADownloadedSong() = runTest {
        dao.clearAlbums()
        assertEquals(setOf("al1"), rowsOf("SELECT id FROM albumentity"))
    }

    @Test
    fun clearingTheArtistsKeepsTheArtistAndTheAlbumArtistOfDownloadedSongs() = runTest {
        dao.clearArtists()
        assertEquals(setOf("ar1", "ar2", "ar9"), rowsOf("SELECT id FROM artistentity"))
    }

    @Test
    fun clearingThePlaylistsKeepsTheOnesWithADownloadedSongAndTheirDownloadedEntries() = runTest {
        dao.clearPlaylists()
        dao.clearPlaylistSongs()
        assertEquals(setOf("p1"), rowsOf("SELECT id FROM playlistentity"))
        assertEquals(setOf("s1"), rowsOf("SELECT songId FROM playlistsongentity WHERE playlistId = 'p1'"))
    }

    @Test
    fun clearingTheHistoryKeepsTheLinesOfDownloadedSongs() = runTest {
        dao.clearHistory()
        assertEquals(listOf("s1"), dao.getSongHistory(50).map { it.mediaId })
    }

    @Test
    fun clearingTheWholeCacheNeverTouchesTheDownloads() = runTest {
        dao.clearCachedData()
        assertEquals(setOf("s1", "s2", "x1"), rowsOf("SELECT mediaId FROM downloadedsongentity"))
    }

    @Test
    fun thePlaylistsAreClearedOnlyWhileTheLoginOfTheAccountIsStillKnown() = runTest {
        // the clearing of the playlists looks for the login: once it is forgotten, the playlist without a download stays
        dao.clearCredentials()
        dao.clearCachedData()
        assertEquals(setOf("p1", "p2"), rowsOf("SELECT id FROM playlistentity"))
    }
}
