package luci.sixsixsix.powerampache2.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.local.entities.CREDENTIALS_PRIMARY_KEY
import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.domain.models.MusicAttribute
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The songs of an artist (issue #580): the artist whose name is on the song and the artist named
 * as album artist of its albums. The album artist is looked for by its id in the text kept in
 * `albumArtist`, so the queries run on every version of Android.
 */
@RunWith(AndroidJUnit4::class)
class ArtistSongsQueryTest {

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

        // the album "Game" is credited to the album artist 1; its songs are signed by 300 and 301
        listOf(
            song("t1", artistId = "300", albumArtistId = "1", track = 1),
            song("t2", artistId = "301", albumArtistId = "1", track = 2),
            // the artist 1 has a song of its own on the same album
            song("g1", artistId = "1", albumArtistId = "1", track = 3),
            // another album, credited to the album artist 12
            song("o1", artistId = "2", albumArtistId = "12", album = "Other", year = 2020),
            // an album artist left empty
            song("n1", artistId = "300", albumArtistId = "", album = "Solo", year = 2021),
            // an album credited to another album artist: nothing to do with the artist 1
            song("z1", artistId = "300", albumArtistId = "3", album = "Zeta", year = 2021)
        ).forEach { dao.insertSongs(listOf(it.copy(multiUserId = currentKey))) }

        listOf(
            downloaded("t1", artistId = "300", albumArtistId = "1"),
            downloaded("t2", artistId = "301", albumArtistId = "1"),
            downloaded("g1", artistId = "1", albumArtistId = "1"),
            downloaded("o1", artistId = "2", albumArtistId = "12"),
            downloaded("n1", artistId = "300", albumArtistId = ""),
            // a download recorded under another account: never listed for this one
            downloaded("x1", artistId = "5", albumArtistId = "1").copy(multiUserId = otherKey)
        ).forEach { dao.addDownloadedSong(it) }
        Unit
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun song(
        id: String,
        artistId: String,
        albumArtistId: String,
        album: String = "Game",
        year: Int = 2019,
        track: Int
    ) = SongEntity(
        mediaId = id, title = id, albumId = album, albumName = album,
        artistId = artistId, artistName = "Artist $artistId",
        albumArtist = MusicAttribute(id = albumArtistId, name = "Album artist $albumArtistId"),
        songUrl = "", imageUrl = "",
        bitrate = 0, streamBitrate = 0, catalog = 0, channels = 0, composer = "",
        filename = "$id.mp3", playCount = 0, playlistTrackNumber = 0, rateHz = 0,
        size = 0, time = null, trackNumber = track, year = year, name = id, disk = 0,
        diskSubtitle = "", mbId = "", comment = "", language = "", lyrics = "",
        albumMbId = "", artistMbId = "", albumArtistMbId = "",
        averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f,
        multiUserId = currentKey
    )

    private fun downloaded(id: String, artistId: String, albumArtistId: String) = DownloadedSongEntity(
        mediaId = id, title = id, albumId = "Game", albumName = "Game",
        artistId = artistId, artistName = "Artist $artistId",
        albumArtist = MusicAttribute(id = albumArtistId, name = "Album artist $albumArtistId"),
        songUri = "/tmp/$id.mp3",
        bitrate = 0, channels = 0, name = id, disk = 1, averageRating = 0f,
        preciseRating = 0f, rating = 0f, relativePath = "", owner = "tester",
        flag = false, multiUserId = currentKey,
        searchTitle = id, searchAlbum = "game", searchArtist = "artist $artistId"
    )

    @Test
    fun theAlbumArtistGetsTheSongsOfItsAlbums() = runTest {
        assertEquals(listOf("t1", "t2", "g1"), dao.getSongsOfArtist("1").map { it.mediaId })
    }

    @Test
    fun aSongSignedByTheArtistAndByItsAlbumArtistIsListedOnce() = runTest {
        assertEquals(1, dao.getSongsOfArtist("1").count { it.mediaId == "g1" })
    }

    @Test
    fun theArtistOfTheSongsKeepsItsOwnSongs() = runTest {
        assertEquals(listOf("t1", "n1", "z1"), dao.getSongsOfArtist("300").map { it.mediaId })
    }

    @Test
    fun theIdIsReadBetweenItsQuotes() = runTest {
        // the artist 12 owns the song o1; the artist 1 must not take it
        assertEquals(listOf("o1"), dao.getSongsOfArtist("12").map { it.mediaId })
        assertEquals(listOf("g1"), dao.getSongsFromArtist("1").map { it.mediaId })
    }

    @Test
    fun anArtistWithoutSongsStaysEmpty() = runTest {
        assertEquals(emptyList<SongEntity>(), dao.getSongsOfArtist("9"))
    }

    @Test
    fun offlineTheAlbumArtistGetsItsDownloadedSongs() = runTest {
        assertEquals(listOf("t1", "t2", "g1"), dao.getOfflineSongsOfArtist("1").map { it.mediaId })
    }

    @Test
    fun offlineAnotherAccountIsNeverListed() = runTest {
        assertEquals(0, dao.getOfflineSongsOfArtist("1").count { it.mediaId == "x1" })
        assertEquals(listOf("t1", "n1"), dao.getOfflineSongsOfArtist("300").map { it.mediaId })
    }

    @Test
    fun offlineTheIdIsReadBetweenItsQuotes() = runTest {
        assertEquals(listOf("o1"), dao.getOfflineSongsOfArtist("12").map { it.mediaId })
        assertEquals(listOf("g1"), dao.getOfflineSongsFromArtist("1").map { it.mediaId })
    }
}
