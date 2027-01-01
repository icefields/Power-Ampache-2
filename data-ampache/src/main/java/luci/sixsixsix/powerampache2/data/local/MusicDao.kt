/**
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.data.local.entities.AlbumEntity
import luci.sixsixsix.powerampache2.data.local.entities.ArtistEntity
import luci.sixsixsix.powerampache2.data.local.entities.CREDENTIALS_PRIMARY_KEY
import luci.sixsixsix.powerampache2.data.local.entities.CredentialsEntity
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.GenreEntity
import luci.sixsixsix.powerampache2.data.local.entities.HistoryEntity
import luci.sixsixsix.powerampache2.data.local.entities.LocalSettingsEntity
import luci.sixsixsix.powerampache2.data.local.entities.MultiUserCredentialEntity
import luci.sixsixsix.powerampache2.data.local.entities.MultiUserEntity
import luci.sixsixsix.powerampache2.data.local.entities.MultiUserSessionEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistEntity
import luci.sixsixsix.powerampache2.data.local.entities.PlaylistSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.RecommendedArtistEntity
import luci.sixsixsix.powerampache2.data.local.entities.SESSION_PRIMARY_KEY
import luci.sixsixsix.powerampache2.data.local.entities.SessionEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongFilenameRow
import luci.sixsixsix.powerampache2.data.local.entities.UserEntity
import luci.sixsixsix.powerampache2.data.local.models.SongUrl
import luci.sixsixsix.powerampache2.domain.models.AlbumSortOrder
import luci.sixsixsix.powerampache2.domain.models.SortOrder

internal const val multiUserCondition = " LOWER(multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) "

/** The condition of the account, written with the name of the table of the playlists: a statement with a sub-query needs it qualified. */
internal const val multiUserConditionOfPlaylists = " LOWER(playlistentity.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) "

/** The condition of the account, written with the name of the table of the songs of the playlists. */
internal const val multiUserConditionOfPlaylistSongs = " LOWER(playlistsongentity.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) "

@Dao
interface MusicDao {
    // TODO FIXME: this is initially null because the settings table is empty
    @Query("""SELECT session.auth AS authToken, credentials.serverUrl, settings.streamingQuality as bitrate, credentials.username as user FROM
        (SELECT * FROM sessionentity WHERE primaryKey == '$SESSION_PRIMARY_KEY') AS session, 
        (SELECT * FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY') AS credentials,
        (SELECT * FROM localsettingsentity WHERE LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) == LOWER(username)) AS settings""")
    fun getSongUrlData(): Flow<SongUrl?>

// --- SESSION ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateSession(companyListingEntities: SessionEntity)

    @Query("DELETE FROM sessionentity")
    suspend fun clearSession()

    @Query("""SELECT * FROM sessionentity WHERE primaryKey == '$SESSION_PRIMARY_KEY'""")
    suspend fun getSession(): SessionEntity?

    @Query("""SELECT * FROM sessionentity WHERE primaryKey == '$SESSION_PRIMARY_KEY'""")
    fun getSessionLiveData(): Flow<SessionEntity?>

// --- CREDENTIALS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateCredentials(credentialsEntity: CredentialsEntity)

    @Query("DELETE FROM credentialsentity")
    suspend fun clearCredentials()

    @Query("""SELECT * FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'""")
    suspend fun getCredentials(): CredentialsEntity?

// --- USER ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateUser(userEntity: UserEntity)

    @Query("DELETE FROM userentity")
    suspend fun clearUser()

    @Query("""SELECT * FROM userentity WHERE $multiUserCondition""")
    suspend fun getUser(): UserEntity?

    @Query("""SELECT * FROM userentity WHERE LOWER(username) = LOWER(:username) AND $multiUserCondition""")
    suspend fun getUser(username: String): UserEntity?

    @Query("""SELECT * FROM userentity WHERE $multiUserCondition""")
    fun getUserLiveData(): Flow<UserEntity?>

// --- ALBUMS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlbums(albums: List<AlbumEntity>)

    /**
     * Forgets the albums not linked to a downloaded song of the same account: an album with a
     * downloaded song stays, so the lists of the offline mode keep it.
     */
    @Query("""DELETE FROM albumentity WHERE NOT EXISTS (SELECT 1 FROM downloadedsongentity d WHERE LOWER(d.albumId) == LOWER(albumentity.id) AND LOWER(d.multiUserId) == LOWER(albumentity.multiUserId))""")
    suspend fun clearAlbums()

    @Query("DELETE FROM albumentity WHERE LOWER(artistId) == LOWER(:artistId)")
    suspend fun deleteAlbumsFromArtist(artistId: String)

    @Query("DELETE FROM albumentity WHERE LOWER(id) == LOWER(:albumId) AND $multiUserCondition")
    suspend fun deleteAlbum(albumId: String)

    @RawQuery(observedEntities = [AlbumEntity::class])
    fun getAlbums(query: SupportSQLiteQuery): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE (
            LOWER(searchName) LIKE '%' || LOWER(:query) || '%' OR 
            LOWER(:query) == LOWER(searchName) OR 
            LOWER(name) LIKE '%' || LOWER(:query) || '%' OR 
            LOWER(:query) == LOWER(name) OR 
            LOWER(artistName) LIKE '%' || LOWER(:query) || '%' OR 
            LOWER(:query) == LOWER(artistName)
        ) AND $multiUserCondition""")
    suspend fun searchAlbum(query: String): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE (LOWER(artistId) == LOWER(:artistId) OR LOWER(artists) LIKE '%' || '"' || LOWER(:artistId) || '"' || '%' )
        AND $multiUserCondition 
        ORDER BY year DESC""")
    suspend fun getAlbumsFromArtist(artistId: String): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE LOWER(id) == LOWER(:albumId) order by time""")
    suspend fun getAlbum(albumId: String): AlbumEntity?

    @Query("""SELECT * FROM albumentity WHERE LOWER(id) == LOWER(:albumId) order by time""")
    fun getAlbumFlow(albumId: String): Flow<AlbumEntity?>

    @Query("""SELECT * FROM albumentity WHERE year > 1000 order by year DESC LIMIT 66""")
    suspend fun getRecentlyReleasedAlbums(): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE flag == 1 AND $multiUserCondition ORDER BY RANDOM() LIMIT 222""")
    suspend fun getLikedAlbums(): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE flag == 1 AND $multiUserCondition ORDER BY RANDOM() LIMIT 222""")
    fun getLikedAlbumsFlow(): Flow<List<AlbumEntity>>

    @Query("""SELECT * FROM albumentity WHERE rating > 0 AND $multiUserCondition order by rating DESC""")
    suspend fun getHighestRatedAlbums(): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE rating > 0 AND $multiUserCondition order by rating DESC""")
    fun getHighestRatedAlbumsFlow(): Flow<List<AlbumEntity>>

    @Query("""SELECT * FROM albumentity WHERE $multiUserCondition ORDER BY RANDOM() LIMIT 66""")
    suspend fun getRandomAlbums(): List<AlbumEntity>

    @Query("""SELECT * FROM albumentity WHERE $multiUserCondition ORDER BY RANDOM() LIMIT 220""")
    fun getRandomAlbumsFlow(): Flow<List<AlbumEntity>>

    @Query("""SELECT SUM(playCount) AS acount, a.* FROM songentity AS s, albumentity AS a 
        WHERE a.id == s.albumId 
		AND LOWER(s.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
        AND (a.rating >= :hideAlbumsRatedBelow OR a.rating == 0)
        GROUP BY s.albumId ORDER BY acount DESC LIMIT 122""")
    suspend fun getMostPlayedAlbums(hideAlbumsRatedBelow: Float = Constants.config.hideAlbumsRatedBelow): List<AlbumEntity>

    @Query("""SELECT SUM(playCount) AS acount, a.* FROM songentity AS s, albumentity AS a 
        WHERE a.id == s.albumId 
		AND LOWER(s.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
        AND (a.rating >= :hideAlbumsRatedBelow OR a.rating == 0)
        GROUP BY s.albumId ORDER BY acount DESC LIMIT 122""")
    fun getMostPlayedAlbumsFlow(hideAlbumsRatedBelow: Float = Constants.config.hideAlbumsRatedBelow): Flow<List<AlbumEntity>>


    @Query("""SELECT SUM(history.playCount) AS acount, album.*, history.*, song.* FROM historyentity as history, downloadedsongentity as song , albumentity AS album
            WHERE history.mediaId == song.mediaId
			AND album.id == song.albumId
			AND LOWER(album.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')) 
            GROUP BY album.id
            ORDER BY history.playCount DESC LIMIT 666""")
    fun getMostPlayedOfflineAlbumsFlow(): Flow<List<AlbumEntity>>


// --- SONGS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongs(companyListingEntities: List<SongEntity>)

    /**
     * Forgets the songs not downloaded by the same account: a downloaded song keeps its row,
     * which the lists of the offline mode read for its name, its artist and its album.
     */
    @Query("""DELETE FROM songentity WHERE NOT EXISTS (SELECT 1 FROM downloadedsongentity d WHERE LOWER(d.mediaId) == LOWER(songentity.mediaId) AND LOWER(d.multiUserId) == LOWER(songentity.multiUserId))""")
    suspend fun clearSongs()

    @Query("""SELECT * FROM songentity WHERE (
        LOWER(:query) == searchTitle OR
        LOWER(searchTitle) LIKE '%' || LOWER(:query) || '%' OR 
        LOWER(:query) == title OR 
        LOWER(title) LIKE '%' || LOWER(:query) || '%' OR 
        LOWER(:query) == name OR 
        LOWER(name) LIKE '%' || LOWER(:query) || '%' OR 
        LOWER(artistName) LIKE '%' || LOWER(:query) || '%' OR 
        LOWER(:query) == artistName OR 
        LOWER(albumName) LIKE '%' || LOWER(:query) || '%' OR 
        LOWER(:query) == albumName) AND $multiUserCondition
        order by (LOWER(title) LIKE '%' || LOWER(:query) || '%') DESC, flag DESC, rating DESC, playCount DESC LIMIT 666""")
    suspend fun searchSong(query: String): List<SongEntity>

    @Query("""SELECT * FROM songentity""")
    suspend fun getAllSongs(): List<SongEntity>

    @Query("""SELECT * FROM songentity WHERE playCount > 0 AND $multiUserCondition order by playCount DESC, flag DESC, rating DESC LIMIT :limit""")
    suspend fun getMostPlayedSongs(limit: Int = Constants.config.songsFrequentFetchLimit): List<SongEntity>

    @Query("""SELECT history.*, song.* FROM historyentity as history, SongEntity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND song.mediaId == history.mediaId
            GROUP BY song.mediaId
            ORDER BY history.playCount DESC 
            LIMIT :limit""")
    suspend fun getMostPlayedSongsLocal(limit: Int = Constants.config.songsFrequentFetchLimit): List<SongEntity>

    @Query("""SELECT * FROM songentity WHERE LOWER(:songId) == LOWER(mediaId)""")
    suspend fun getSongById(songId: String): SongEntity?

    /** the file name on the server of every cached song, with the song it belongs to */
    @Query("SELECT mediaId, filename FROM songentity")
    suspend fun getSongFilenames(): List<SongFilenameRow>

    @Query("SELECT * FROM songentity WHERE LOWER(mediaId) IN (:songIds)")
    suspend fun getSongsByIds(songIds: List<String>): List<SongEntity>

    @Query("""SELECT * FROM songentity WHERE LOWER(albumId) == LOWER(:albumId) order by disk, trackNumber, flag DESC, rating DESC, playCount DESC""")
    suspend fun getSongFromAlbum(albumId: String): List<SongEntity>

    @Query("""SELECT * FROM songentity WHERE LOWER(artistId) == LOWER(:artistId) order by year, albumName, trackNumber, title""")
    suspend fun getSongsFromArtist(artistId: String): List<SongEntity>

    /**
     * Every song of an artist: the songs whose artist it is and the songs of the albums whose
     * album artist it is (issue #580).
     *
     * The album artist is kept as JSON in `albumArtist`; its id is looked for between the quotes
     * of the key `id`, so the artist 1 does not take the songs of the artist 12. A text search
     * is used and not a JSON function: it works on every version of Android (the JSON functions
     * arrive with Android 14) and never fails on a value that is not JSON, which the converter
     * writes when it cannot write the object.
     */
    @Query("""SELECT * FROM songentity WHERE LOWER(artistId) == LOWER(:artistId) OR albumArtist LIKE '%"id":"' || :artistId || '"%' order by year, albumName, trackNumber, title""")
    suspend fun getSongsOfArtist(artistId: String): List<SongEntity>

// --- ARTISTS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtists(artists: List<ArtistEntity>)

    /**
     * Forgets the artists not linked to a downloaded song of the same account: an artist with a
     * downloaded song stays, as artist of the song or as album artist.
     */
    @Query("""DELETE FROM artistentity WHERE NOT EXISTS (SELECT 1 FROM downloadedsongentity d WHERE (LOWER(d.artistId) == LOWER(artistentity.id) OR d.albumArtist LIKE '%"id":"' || artistentity.id || '"%') AND LOWER(d.multiUserId) == LOWER(artistentity.multiUserId))""")
    suspend fun clearArtists()

    @Query("""SELECT * FROM artistentity WHERE ( 
            LOWER(searchName) LIKE '%' || LOWER(:query) || '%' OR 
            LOWER(:query) == LOWER(searchName) OR 
            LOWER(name) LIKE '%' || LOWER(:query) || '%' OR 
            LOWER(:query) == LOWER(name) 
        ) AND $multiUserCondition order by name""")
    suspend fun searchArtist(query: String): List<ArtistEntity>

    @Query("""SELECT * FROM artistentity WHERE LOWER(genre) LIKE '%' || LOWER(:genre) || '%' OR LOWER(:genre) == LOWER(genre) order by name""")
    suspend fun searchArtistByGenre(genre: String): List<ArtistEntity>

    @Query("""SELECT * FROM songentity WHERE LOWER(genre) LIKE '%' || LOWER(:genre) || '%' OR LOWER(:genre) == LOWER(genre)""")
    suspend fun searchSongByGenre(genre: String): List<SongEntity>

    @Query("""SELECT * FROM artistentity WHERE LOWER(id) == LOWER(:artistId) order by time DESC""")
    suspend fun getArtist(artistId: String): ArtistEntity?

    @Query("""SELECT SUM(playCount) AS acount, a.* FROM songentity AS s, artistentity AS a 
        WHERE a.id == s.artistId 
        AND LOWER(a.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
        GROUP BY s.artistId ORDER BY acount DESC LIMIT 20""")
    suspend fun getMostPlayedArtists(): List<ArtistEntity>


// --- ARTISTS RECOMMENDATIONS ---

    @Query("""SELECT recommended.baseArtistId, artist.* from recommendedartistentity as recommended, artistentity as artist 
            WHERE LOWER(recommended.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND LOWER(:baseArtistId) == LOWER(recommended.baseArtistId)
            AND recommended.recommendedArtistId == artist.id
            GROUP BY artist.id
            order by timestamp DESC LIMIT 66""")
    suspend fun getRecommendedArtists(baseArtistId: String): List<ArtistEntity>

    @Query("""SELECT recommended.baseArtistId, artist.* from recommendedartistentity as recommended, artistentity as artist 
            WHERE LOWER(recommended.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND recommended.recommendedArtistId == artist.id
            GROUP BY artist.id
            order by timestamp DESC LIMIT 166""")
    fun getRecommendedArtists(): Flow<List<ArtistEntity>>

    // TODO move to albums section
    @Query("""SELECT recommended.baseArtistId, album.* from recommendedartistentity as recommended, artistentity as artist , albumentity as album 
            WHERE LOWER(recommended.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND recommended.recommendedArtistId == artist.id
            AND album.artistId == artist.id
            GROUP BY album.artistId
            order by timestamp DESC LIMIT 166""")
    fun getRecommendedAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT COUNT(*) FROM recommendedartistentity")
    suspend fun getRecommendedCount(): Int

    @Query("""DELETE FROM recommendedartistentity WHERE id IN (
        SELECT id FROM recommendedartistentity ORDER BY timestamp ASC LIMIT :rowsToDelete)""")
    suspend fun deleteOldestRecommended(rowsToDelete: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecommendedArtistsDb(artists: List<RecommendedArtistEntity>)

    @Transaction
    suspend fun insertRecommendedArtists(artists: List<RecommendedArtistEntity>) {
        val count = getRecommendedCount()
        val maxRows = 166
        if (count >= maxRows) {
            deleteOldestRecommended(count - maxRows)
        }
        insertRecommendedArtistsDb(artists)
    }


// --- PLAYLISTS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(companyListingEntities: List<PlaylistEntity>)

    @Deprecated("user other method with same name")
    @Query("""SELECT song.*, songIds.position FROM songentity as song, 
        (SELECT * FROM playlistsongentity WHERE LOWER(:playlistId) == LOWER(playlistId)) as songIds 
        WHERE LOWER(song.mediaId) == LOWER(songIds.songId) 
        AND LOWER(song.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))
        GROUP BY LOWER(song.mediaId) ORDER BY songIds.position""")
    suspend fun getSongsFromPlaylistOld(playlistId: String): List<SongEntity>

    @Query("""SELECT song.*, songIds.position FROM songentity as song, 
        (SELECT * FROM playlistsongentity WHERE :playlistId == playlistId) as songIds 
        WHERE song.mediaId == songIds.songId
        AND song.multiUserId == :multiUserId
        GROUP BY song.mediaId ORDER BY songIds.position""")
    suspend fun getSongsFromPlaylist2(multiUserId: String, playlistId: String): List<SongEntity>

    @Query("""SELECT song.*, ps.position FROM songentity AS song
    INNER JOIN playlistsongentity AS ps ON song.mediaId = ps.songId
    WHERE song.multiUserId = :multiUserId AND ps.playlistId = :playlistId
    ORDER BY ps.position""")
    suspend fun getSongsFromPlaylist(multiUserId: String, playlistId: String): List<SongEntity>

    @Transaction
    suspend fun getSongsFromPlaylist(playlistId: String): List<SongEntity> {
        val multiUserId = getCurrentMultiuserId()
        return getSongsFromPlaylist(multiUserId = multiUserId, playlistId = playlistId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistSongs(companyListingEntities: List<PlaylistSongEntity>)

    /**
     * Forgets the playlists of the account without a downloaded song: a playlist with a downloaded
     * song stays, so the offline mode still lists it.
     */
    @Query("""DELETE FROM playlistentity WHERE $multiUserConditionOfPlaylists AND NOT EXISTS (SELECT 1 FROM playlistsongentity ps JOIN downloadedsongentity d ON LOWER(d.mediaId) == LOWER(ps.songId) AND LOWER(d.multiUserId) == LOWER(ps.multiUserId) WHERE LOWER(ps.playlistId) == LOWER(playlistentity.id) AND LOWER(ps.multiUserId) == LOWER(playlistentity.multiUserId))""")
    suspend fun clearPlaylists()

    @Query("DELETE FROM playlistentity WHERE LOWER(id) == LOWER(:playlistId) AND $multiUserCondition")
    suspend fun deletePlaylist(playlistId: String)

    @Delete
    suspend fun deletePlaylists(playlists: List<PlaylistEntity>)

    @Query("""DELETE FROM playlistentity WHERE $multiUserCondition AND LOWER(owner) != LOWER('admin') AND
            LOWER(owner) != LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))""")
    suspend fun deleteNonUserAdminPlaylist()

    /**
     * Forgets the songs of the playlists of the account that are not downloaded: an entry whose
     * song is downloaded stays, so a playlist kept above still opens in the offline mode.
     */
    @Query("""DELETE FROM playlistsongentity WHERE $multiUserConditionOfPlaylistSongs AND NOT EXISTS (SELECT 1 FROM downloadedsongentity d WHERE LOWER(d.mediaId) == LOWER(playlistsongentity.songId) AND LOWER(d.multiUserId) == LOWER(playlistsongentity.multiUserId))""")
    suspend fun clearPlaylistSongs()

    @Query("DELETE FROM playlistsongentity WHERE LOWER(playlistId) == LOWER(:playlistId) AND $multiUserCondition")
    suspend fun clearPlaylistSongs(playlistId: String)

    @Query("DELETE FROM playlistsongentity WHERE LOWER(songId) == LOWER(:songId) AND LOWER(playlistId) == LOWER(:playlistId) AND $multiUserCondition")
    suspend fun deleteSongFromPlaylist(playlistId: String, songId: String)

    @Query("""SELECT * FROM playlistentity WHERE (LOWER(name) LIKE '%' || LOWER(:query) || '%' OR LOWER(:query) == name)
        AND $multiUserCondition
        GROUP BY id
        ORDER BY flag DESC, rating DESC, (LOWER(owner) == LOWER( (SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) ) DESC, name""")
    suspend fun searchPlaylists(query: String): List<PlaylistEntity>

    @Query("""
        SELECT * FROM playlistentity WHERE (LOWER(name) LIKE '%' || LOWER(:query) || '%' OR LOWER(:query) == name)
        AND $multiUserCondition
        AND EXISTS (
            SELECT 1 FROM playlistsongentity ps
            INNER JOIN downloadedsongentity ds ON ds.mediaid = ps.songId
            WHERE ps.playlistId = playlistentity.id
            AND LOWER(ds.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))
        )
    GROUP BY id
    ORDER BY 
        flag DESC, rating DESC,
        (LOWER(owner) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))) DESC,
        name
    """)
    suspend fun searchOfflinePlaylists(query: String): List<PlaylistEntity>

    @Query("""
        SELECT * FROM playlistentity WHERE $multiUserCondition
        AND EXISTS (
            SELECT 1 FROM playlistsongentity ps
            INNER JOIN downloadedsongentity ds ON ds.mediaid = ps.songId
            WHERE ps.playlistId = playlistentity.id
            AND LOWER(ds.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))
        )
    GROUP BY id
    ORDER BY 
        flag DESC, rating DESC,
        (LOWER(owner) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))) DESC,
        name
    """)
    fun playlistsOfflineFlow(): Flow<List<PlaylistEntity>>


    @Query("""SELECT * FROM playlistentity WHERE $multiUserCondition order by flag DESC, rating DESC, (LOWER(owner) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) ) DESC, name""")
    fun playlistsFlow(): Flow<List<PlaylistEntity>>

    @Query("""SELECT * FROM playlistentity WHERE $multiUserCondition order by flag DESC, rating DESC, name""")
    suspend fun getAllPlaylists(): List<PlaylistEntity>

    @Query("""SELECT * FROM playlistentity WHERE id == :playlistId AND $multiUserCondition""")
    fun playlistFlow(playlistId: String): Flow<PlaylistEntity?>

    // get only playlists user owns
    @Query("""SELECT * FROM playlistentity WHERE LOWER(owner) = LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) order by rating DESC, name""")
    suspend fun getMyPlaylists(): List<PlaylistEntity>

    @Query("""SELECT * FROM playlistentity WHERE LOWER(owner) = LOWER('admin') order by rating DESC, name""")
    suspend fun getAdminPlaylists(): List<PlaylistEntity>

// --- OFFLINE SONGS ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addDownloadedSong(downloadedSongEntity: DownloadedSongEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addDownloadedSongs(downloadedSongEntities: List<DownloadedSongEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addDownloadedSongsIgnoreOnConflict(downloadedSongEntities: List<DownloadedSongEntity>)

    @Query("""SELECT * FROM downloadedsongentity WHERE LOWER(mediaId) == LOWER(:songId) AND LOWER(artistId) == LOWER(:artistId) AND LOWER(albumId) == LOWER(:albumId) AND $multiUserCondition""")
    suspend fun getDownloadedSong(songId: String, artistId: String, albumId: String): DownloadedSongEntity?

    @Query("""SELECT * FROM downloadedsongentity WHERE LOWER(mediaId) == LOWER(:songId) AND $multiUserCondition""")
    suspend fun getDownloadedSongById(songId: String): DownloadedSongEntity?

    @Deprecated("USE downloadedSongsFlow()")
    @Query("""SELECT * FROM downloadedsongentity WHERE $multiUserCondition""")
    fun downloadedSongsFlowOld(): Flow<List<DownloadedSongEntity>>

    @Query("""SELECT * FROM downloadedsongentity WHERE multiUserId == :multiUserId""")
    fun downloadedSongsFromIdFlow(multiUserId: String): Flow<List<DownloadedSongEntity>>

    @Transaction
    @Query("""SELECT d.* FROM downloadedsongentity d
        JOIN credentialsentity c ON d.multiUserId = c.multiUserId COLLATE NOCASE
        WHERE c.primaryKey = '$CREDENTIALS_PRIMARY_KEY'""")
    fun downloadedSongsFlow(): Flow<List<DownloadedSongEntity>>

    @Query("""SELECT * FROM downloadedsongentity WHERE $multiUserCondition""")
    suspend fun getOfflineSongs(): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE :albumId == albumId AND $multiUserCondition ORDER BY disk, trackNumber""")
    suspend fun getOfflineSongsFromAlbum(albumId: String): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE LOWER(:artistId) == LOWER(artistId) AND $multiUserCondition""")
    suspend fun getOfflineSongsFromArtist(artistId: String): List<DownloadedSongEntity>

    /** The downloaded songs of an artist: its songs and the songs of the albums whose album artist it is (issue #580). */
    @Query("""SELECT * FROM downloadedsongentity WHERE (LOWER(:artistId) == LOWER(artistId) OR albumArtist LIKE '%"id":"' || :artistId || '"%') AND $multiUserCondition""")
    suspend fun getOfflineSongsOfArtist(artistId: String): List<DownloadedSongEntity>

    @Query("""SELECT song.*, ps.position FROM downloadedsongentity AS song
    INNER JOIN playlistsongentity AS ps ON song.mediaId = ps.songId
    WHERE ps.playlistId = :playlistId
    AND LOWER(song.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))
    ORDER BY ps.position""")
    suspend fun getOfflineSongsFromPlaylist(playlistId: String): List<DownloadedSongEntity>

    // ----
    @Query("""SELECT  song.*, songIds.position FROM downloadedsongentity as song, (SELECT * FROM playlistsongentity WHERE :playlistId == playlistId) as songIds WHERE song.mediaId == songIds.songId""")
    suspend fun getOfflineSongsFromPlaylist2(playlistId: String): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE (
             LOWER(:query) == LOWER(searchTitle) OR 
             LOWER(searchTitle) LIKE '%' || LOWER(:query) || '%' OR
             LOWER(title) LIKE '%' || LOWER(:query) || '%' OR 
             LOWER(:query) == LOWER(title) OR
             LOWER(searchArtist) LIKE '%' || LOWER(:query) || '%' OR 
             LOWER(artistName) LIKE '%' || LOWER(:query) || '%' OR 
             LOWER(:query) == LOWER(searchArtist) OR 
             LOWER(albumName) LIKE '%' || LOWER(:query) || '%' OR 
             LOWER(searchAlbum) LIKE '%' || LOWER(:query) || '%' OR 
             LOWER(:query) == LOWER(searchAlbum)
        ) AND $multiUserCondition LIMIT 666""")
    suspend fun searchOfflineSongs(query: String): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE year > 1000 AND $multiUserCondition order by year DESC LIMIT 444""")
    suspend fun getRecentlyReleasedOfflineSongs(): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE flag == 1 AND $multiUserCondition LIMIT 444""")
    suspend fun getLikedOfflineSongs(): List<DownloadedSongEntity>

    /**
     * The songs the current account likes, among the ones already saved from the server. They are
     * shown at once, before the answer of the server.
     */
    @Query("""SELECT * FROM songentity WHERE flag == 1 AND $multiUserCondition ORDER BY title COLLATE NOCASE, mediaId""")
    suspend fun getFlaggedSongs(): List<SongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE rating > 0 AND $multiUserCondition order by rating DESC""")
    suspend fun getHighestRatedOfflineSongs(): List<DownloadedSongEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE $multiUserCondition ORDER BY RANDOM() LIMIT 222""")
    suspend fun getRandomOfflineSongs(): List<DownloadedSongEntity>

    @Query("""SELECT history.*, song.* FROM historyentity as history, DownloadedSongEntity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND song.mediaId == history.mediaId
            GROUP BY song.mediaId
            ORDER BY history.playCount DESC LIMIT 666""")
    suspend fun getMostPlayedOfflineSongs(): List<DownloadedSongEntity>

    @Query("""SELECT album.* FROM DownloadedSongEntity as song, (SELECT * FROM AlbumEntity) as album WHERE song.albumId == album.id GROUP BY album.id ORDER BY album.name""")
    suspend fun getOfflineAlbums(): List<AlbumEntity>

    @Query("""SELECT  artist.* FROM DownloadedSongEntity as song, (SELECT * FROM ArtistEntity ) as artist WHERE song.artistId == artist.id GROUP BY artist.id ORDER BY artist.name""")
    suspend fun getOfflineArtists(): List<ArtistEntity>

    /**
     * generates artist entities using only the info available in DownloadedSongEntity.
     * Only songs the artist page can open are counted, so an artist without them is not listed
     */
    @Query("""SELECT count(artistId) as songCount, artistId as id, artistName as name, genre, imageUrl as artUrl, searchArtist as searchName, -1 as 'time', 0 as flag, -1 as albumCount, -1 as yearFormed, multiUserId 
            FROM DownloadedSongEntity as song 
            WHERE LOWER(owner) == LOWER(:owner)
            AND (LOWER(:query) LIKE '%' || LOWER(searchArtist) || '%'
                OR LOWER(searchArtist) LIKE '%' || LOWER(:query) || '%'
                )
            AND $multiUserCondition
            GROUP BY artistId ORDER BY artistName""")
    suspend fun generateOfflineArtists(owner: String, query: String): List<ArtistEntity>

    /**
     * generates album entities using only the info available in DownloadedSongEntity
     */
    @Query("""SELECT count(albumId) as songCount, albumId as id, multiUserId, albumName as name, albumName as basename, artistId, '{"attr":[' || albumArtist ||']}' as artists, artistName, genre, imageUrl as artUrl, -1 as 'time', searchAlbum as searchName, 0 as flag, -1 as albumCount, -1 as year, -1 as diskCount, 0 as rating, 0 as averageRating 
                FROM DownloadedSongEntity as song 
                WHERE LOWER(owner) == LOWER(:owner) 
                AND $multiUserCondition
                GROUP BY albumId ORDER BY albumName""")
    suspend fun generateOfflineAlbums(owner: String): List<AlbumEntity>

    @Query("""SELECT count(albumId) as songCount, albumId as id, albumName as name, multiUserId, albumName as basename, artistId, '{"attr":[' || albumArtist ||']}' as artists, artistName, searchAlbum as searchName, genre, imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, COALESCE((SELECT album.year FROM AlbumEntity as album WHERE album.id = song.albumId LIMIT 1), -1) as year, -1 as diskCount, 0 as rating, 0 as averageRating FROM DownloadedSongEntity as song WHERE artistId = LOWER(:artistId) AND $multiUserCondition GROUP BY albumId ORDER BY year DESC, albumName""")
    suspend fun getOfflineAlbumsByArtist(artistId: String): List<AlbumEntity>

    @Query("""SELECT count(albumId) as songCount, albumId as id, albumName as name, multiUserId, albumName as basename, artistId, artistName, '{"attr":[' || albumArtist ||']}' as artists, genre, imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, searchAlbum as searchName, -1 as year, -1 as diskCount, 0 as rating, 0 as averageRating FROM DownloadedSongEntity as song WHERE :albumId == id GROUP BY albumId""")
    suspend fun generateOfflineAlbum(albumId: String): AlbumEntity?

    @Query("""SELECT count(albumId) as songCount, albumId as id, albumName as name, searchAlbum as searchName, multiUserId, albumName as basename, artistId, artistName, '{"attr":[' || albumArtist ||']}' as artists, genre, imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, -1 as year, -1 as diskCount, 0 as rating, 0 as averageRating FROM DownloadedSongEntity as song WHERE :albumId == id GROUP BY albumId""")
    fun generateOfflineAlbumFlow(albumId: String): Flow<AlbumEntity?>

    @Query("""SELECT count(artistId) as songCount, artistId as id, artistName as name, multiUserId, genre, searchArtist as searchName, imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, -1 as yearFormed FROM DownloadedSongEntity as song WHERE LOWER(id) == LOWER(:artistId) AND $multiUserCondition GROUP BY artistId""")
    suspend fun generateOfflineArtist(artistId: String): ArtistEntity?

    @Query("""SELECT SUM(playCount) AS acount, artist.* FROM songentity AS song, 
              (
                SELECT count(artistId) as songCount, artistId as id, searchArtist as searchName, multiUserId, artistName as name, genre, imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, -1 as yearFormed FROM DownloadedSongEntity as song 
                WHERE LOWER(owner) == (SELECT username FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')
                GROUP BY artistId ORDER BY artistName
              ) AS artist
            WHERE artist.id == song.artistId GROUP BY song.artistId ORDER BY acount DESC""")
    suspend fun getMostPlayedOfflineArtists(): List<ArtistEntity>

    @Query("""SELECT * FROM downloadedsongentity WHERE $multiUserCondition ORDER BY RANDOM() LIMIT 66""")
    fun getRandomOfflineSongsFlow(): Flow<List<DownloadedSongEntity>>

    @Query("DELETE FROM downloadedsongentity WHERE LOWER(mediaId) == LOWER(:songId)")
    suspend fun deleteDownloadedSong(songId: String)

    @Query("DELETE FROM downloadedsongentity")
    suspend fun deleteAllDownloadedSong()

    @Query("DELETE FROM downloadedsongentity where LOWER(albumName) == 'incurso'")
    suspend fun deleteDownloadedSongTest()
// --- OFFLINE ARTISTS RECOMMENDATIONS ---

    @Query("""SELECT recommended.baseArtistId, 
            count(song.artistId) as songCount, song.artistId as id, song.searchArtist as searchName, song.multiUserId as multiUserId, song.artistName as name, song.genre as genre, song.imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, -1 as yearFormed
            from recommendedartistentity as recommended, downloadedsongentity as song 
            WHERE LOWER(recommended.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND LOWER(:baseArtistId) == LOWER(recommended.baseArtistId)
            AND recommended.recommendedArtistId == song.artistId
            GROUP BY song.artistId
            order by timestamp DESC LIMIT 66""")
    suspend fun getRecommendedOfflineArtists(baseArtistId: String): List<ArtistEntity>


    //@Query("""SELECT * from recommendedartistentity WHERE $multiUserCondition order by timestamp DESC""")
    @Query("""SELECT recommended.baseArtistId, 
            count(song.artistId) as songCount, song.artistId as id, song.searchArtist as searchName, song.multiUserId as multiUserId, song.artistName as name, song.genre as genre, song.imageUrl as artUrl, -1 as 'time', 0 as flag, -1 as albumCount, -1 as yearFormed
            from recommendedartistentity as recommended, downloadedsongentity as song 
            WHERE LOWER(recommended.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY')) 
            AND recommended.recommendedArtistId == song.artistId
            GROUP BY song.artistId
            order by timestamp DESC LIMIT 166""")
    fun getRecommendedOfflineArtists(): Flow<List<ArtistEntity>>

// --- SETTINGS ---

    @Query("""SELECT * FROM localsettingsentity WHERE LOWER(username) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))""")
    suspend fun getSettings(): LocalSettingsEntity?

    @Query("""SELECT * FROM localsettingsentity WHERE LOWER(username) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))""")
    fun settingsLiveData(): Flow<LocalSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun writeSettings(localSettingsEntity: LocalSettingsEntity)

    @Query("""SELECT isOfflineModeEnabled FROM localsettingsentity WHERE LOWER(username) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))""")
    fun offlineModeEnabledFlow(): Flow<Boolean?>

    @Query("""SELECT isOfflineModeEnabled FROM localsettingsentity WHERE LOWER(username) == LOWER((SELECT username FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'))""")
    fun isOfflineModeEnabled(): Boolean?

// --- GENRES ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenres(genres: List<GenreEntity>)

    @Query("""SELECT * FROM genreentity WHERE $multiUserCondition""")
    suspend fun getGenres(): List<GenreEntity>

    @Query("""SELECT * FROM genreentity WHERE LOWER(id) == LOWER(:genreId) AND $multiUserCondition""")
    suspend fun getGenreById(genreId: String): GenreEntity?

    @Query("""SELECT * FROM genreentity WHERE LOWER(name) LIKE '%' || LOWER(:query) || '%' OR LOWER(:query) == LOWER(name) AND $multiUserCondition""")
    suspend fun searchGenres(query: String): List<GenreEntity>

    @Query("DELETE FROM genreentity")
    suspend fun clearGenres()


// --- MULTIUSER ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMultiUserSession(session: MultiUserSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMultiUserUser(user: MultiUserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMultiUserCredentials(credentials: MultiUserCredentialEntity)

    @Query("DELETE FROM multiuserentity WHERE primaryKey == :multiUserKey")
    suspend fun deleteMultiUserUser(multiUserKey: String)

    @Query("DELETE FROM multiusercredentialentity WHERE primaryKey == :multiUserKey")
    suspend fun deleteMultiUserCredentials(multiUserKey: String)

    @Query("DELETE FROM multiusersessionentity WHERE primaryKey == :multiUserKey")
    suspend fun deleteMultiUserSession(multiUserKey: String)

    @Query("""SELECT * FROM multiuserentity WHERE LOWER(:multiUserKey) == LOWER(primaryKey)""")
    suspend fun getMultiUserUser(multiUserKey: String): MultiUserEntity?

    @Query("""SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'""")
    suspend fun getCurrentMultiuserId(): String

    @Query("""SELECT multiUserId FROM credentialsentity WHERE primaryKey == '$CREDENTIALS_PRIMARY_KEY'""")
    fun getCurrentMultiuserIdFlow(): Flow<String?>

    @Query("""SELECT * FROM multiusercredentialentity WHERE LOWER(:multiUserKey) == LOWER(primaryKey)""")
    suspend fun getMultiUserCredentials(multiUserKey: String): MultiUserCredentialEntity?

    @Query("""SELECT * FROM multiusersessionentity WHERE LOWER(:multiUserKey) == LOWER(primaryKey)""")
    suspend fun getMultiUserSession(multiUserKey: String): MultiUserSessionEntity?

    @Query("""SELECT * FROM multiuserentity""")
    suspend fun getAllMultiUserUsers(): List<MultiUserEntity>

// --- HISTORY ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToHistory(historyEntity: HistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongsToHistory(historyEntities: List<HistoryEntity>)

    @Query("""SELECT history.*, song.* FROM historyentity as history, songentity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials'))
            AND song.mediaId == history.mediaId
			AND song.mediaId == LOWER(:id)
            GROUP BY history.mediaId
            ORDER BY lastPlayed DESC LIMIT 666""")
    suspend fun getSongFromHistory(id: String): SongEntity?

    @Query("""SELECT history.*, song.* FROM historyentity as history, songentity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')) 
            AND song.mediaId == history.mediaId
            GROUP BY history.mediaId
            ORDER BY lastPlayed DESC LIMIT :limit""")
    suspend fun getSongHistory(limit: Int = Constants.config.songsRecentFetchLimit): List<SongEntity>

    @Query("""SELECT history.*, song.* FROM historyentity as history, songentity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')) 
            AND song.mediaId == history.mediaId
            GROUP BY history.mediaId
            ORDER BY lastPlayed DESC LIMIT :limit""")
    fun getSongHistoryFlow(limit: Int = Constants.config.songsRecentFetchLimit): Flow<List<SongEntity>>

    @Query("""SELECT history.*, song.* FROM historyentity as history, downloadedsongentity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')) 
            AND song.mediaId == history.mediaId
            GROUP BY history.mediaId
            ORDER BY lastPlayed DESC LIMIT :limit""")
    suspend fun getOfflineSongHistory(limit: Int = Constants.config.songsRecentFetchLimit): List<DownloadedSongEntity>

    @Query("""SELECT history.*, song.* FROM historyentity as history, downloadedsongentity as song 
            WHERE LOWER(history.multiUserId) == LOWER((SELECT multiUserId FROM credentialsentity WHERE primaryKey == 'power-ampache-2-credentials')) 
            AND song.mediaId == history.mediaId
            GROUP BY history.mediaId
            ORDER BY lastPlayed DESC LIMIT :limit""")
    fun getOfflineSongHistoryFlow(limit: Int = Constants.config.songsRecentFetchLimit): Flow<List<DownloadedSongEntity>>

    /**
     * Forgets the history of the account except the downloaded songs: the lines of a downloaded
     * song stay, so the "recent" lists of the offline mode keep it.
     */
    @Query("""DELETE FROM historyentity WHERE NOT EXISTS (SELECT 1 FROM downloadedsongentity d WHERE LOWER(d.mediaId) == LOWER(historyentity.mediaId) AND LOWER(d.multiUserId) == LOWER(historyentity.multiUserId))""")
    suspend fun clearHistory()

    fun getAlbumsSortedQuery(column: AlbumSortOrder, order: SortOrder) =
        SimpleSQLiteQuery("SELECT * FROM album ORDER BY ${column.columnName} ${order.order}")


    suspend fun clearCachedData() {
        clearAlbums()
        clearArtists()
        clearSongs()
        clearPlaylists()
        clearPlaylistSongs()
        // genres are not cleared: they are a short list, and no reliable link ties one to a song
        clearHistory()
    }

    suspend fun clearCachedLibraryData() {
        clearAlbums()
        clearArtists()
        clearSongs()
    }
}
