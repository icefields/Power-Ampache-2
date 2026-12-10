package luci.sixsixsix.powerampache2.data

import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.SessionEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.remote.dto.SongDto
import luci.sixsixsix.powerampache2.data.remote.dto.SongsResponse
import luci.sixsixsix.powerampache2.domain.models.Song
import java.time.LocalDateTime

/**
 * REAL model instances for the playlist repository tests. Mocking final
 * data-class properties (every { ... } on an entity/DTO getter) is not
 * reliable under mockk in this setup ("Missing mocked calls"), so entities
 * and DTOs are constructed for real; only interfaces are mocked.
 */
internal object ModelFixtures {

    fun song(id: String) = Song(
        mediaId = id,
        title = id,
        averageRating = -1.0f,
        preciseRating = -1.0f,
        rating = -1.0f
    )

    fun songEntity(id: String) = SongEntity(
        mediaId = id, title = id, albumId = "al1", albumName = "Album",
        artistId = "ar1", artistName = "Artist", songUrl = "", imageUrl = "",
        bitrate = 0, streamBitrate = 0, catalog = 0, channels = 0, composer = "",
        filename = "$id.mp3", playCount = 0, playlistTrackNumber = 0, rateHz = 0,
        size = 0, time = null, trackNumber = 0, year = 0, name = id, disk = 0,
        diskSubtitle = "", mbId = "", comment = "", language = "", lyrics = "",
        albumMbId = "", artistMbId = "", albumArtistMbId = "",
        averageRating = -1.0f, preciseRating = -1.0f, rating = -1.0f,
        multiUserId = ""
    )

    fun songDto(id: String) = SongDto(
        album = null, albumartist = null, art = null, artist = null, bitrate = null,
        catalog = null, channels = null, composer = null, filename = null,
        genre = null, id = id,
        mime = null, mode = null, name = null, playcount = null, playlisttrack = null,
        r128AlbumGain = "", r128TrackGain = "", rate = null, size = null, time = null,
        title = id, track = null, url = null, year = null
    )

    fun songsResponse(vararg ids: String) = SongsResponse(songs = ids.map { songDto(it) })

    fun session(auth: String = "token1") = SessionEntity(
        add = LocalDateTime.MIN, albums = 0, api = "", artists = 0, auth = auth,
        catalogs = 0, clean = LocalDateTime.MIN, genres = 0, labels = 0, licenses = 0,
        liveStreams = 0, playlists = 0, playlistsSearches = 0, podcastEpisodes = 0,
        podcasts = 0, searches = 0, sessionExpire = LocalDateTime.MAX, shares = 0,
        songs = 0, update = LocalDateTime.MIN, users = 0, videos = 0
    )

    fun credentials() = CredentialsEntity(
        username = "tester", password = "", authToken = "",
        serverUrl = "https://ampache.example.com"
    )
}
