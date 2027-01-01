package luci.sixsixsix.powerampache2.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.local.entities.CREDENTIALS_PRIMARY_KEY
import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The songs the current account likes, among the ones saved from the server (the list "Favourite Songs").
 */
@RunWith(AndroidJUnit4::class)
class FlaggedSongsQueryTest {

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
        listOf(
            song("zeta", "Zeta", liked = true),
            song("alpha", "alpha", liked = true),
            song("Beta", "Beta", liked = true),
            song("gamma", "Gamma", liked = false),
            song("other", "Other", liked = true).copy(multiUserId = otherKey)
        ).forEach { dao.insertSongs(listOf(it)) }
        Unit
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun song(id: String, title: String, liked: Boolean) = SongEntity(
        mediaId = id, title = title, albumId = "al", albumName = "Album",
        artistId = "ar", artistName = "Artist",
        songUrl = "", imageUrl = "",
        bitrate = 0, streamBitrate = 0, catalog = 0, channels = 0, composer = "",
        filename = "$id.mp3", playCount = 0, playlistTrackNumber = 0, rateHz = 0,
        size = 0, time = null, trackNumber = 0, year = 0, name = id, disk = 0,
        diskSubtitle = "", mbId = "", comment = "", language = "", lyrics = "",
        albumMbId = "", artistMbId = "", albumArtistMbId = "",
        averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f,
        flag = if (liked) 1 else 0,
        multiUserId = currentKey
    )

    @Test
    fun theLikedSongsOfThisAccountAreReadInAnOrderThatIgnoresTheCase() = runTest {
        // the song of another account and the one not liked are left out
        assertEquals(listOf("alpha", "Beta", "zeta"), dao.getFlaggedSongs().map { it.mediaId })
    }
}
