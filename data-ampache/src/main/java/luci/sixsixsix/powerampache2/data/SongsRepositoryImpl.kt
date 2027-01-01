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
package luci.sixsixsix.powerampache2.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.SONGS_DEFAULT_LIMIT_FETCH
import luci.sixsixsix.powerampache2.common.hasMore
import luci.sixsixsix.powerampache2.common.pop
import luci.sixsixsix.powerampache2.data.common.Constants.CLEAR_TABLE_AFTER_FETCH
import luci.sixsixsix.powerampache2.data.common.Constants.NETWORK_REQUEST_LIMIT_SONGS_SEARCH
import luci.sixsixsix.powerampache2.data.common.Constants.QUICK_PLAY_MIN_SONGS
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.local.StorageManagerImpl
import luci.sixsixsix.powerampache2.data.local.entities.DownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.entities.HistoryEntity
import luci.sixsixsix.powerampache2.data.local.entities.SongEntity
import luci.sixsixsix.powerampache2.data.local.entities.toDownloadedSongEntity
import luci.sixsixsix.powerampache2.data.local.filesWithSong
import luci.sixsixsix.powerampache2.data.local.matchStoredFiles
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import luci.sixsixsix.powerampache2.data.local.entities.toHistoryEntity
import luci.sixsixsix.powerampache2.data.local.entities.toSong
import luci.sixsixsix.powerampache2.data.local.entities.toSongEntity
import luci.sixsixsix.powerampache2.data.local.models.SongUrl
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.OfflineData.likedOffline
import luci.sixsixsix.powerampache2.data.remote.OfflineData.ratedOffline
import luci.sixsixsix.powerampache2.data.remote.OfflineData.songsToScrobble
import luci.sixsixsix.powerampache2.data.remote.ScrobbleData
import luci.sixsixsix.powerampache2.data.remote.dto.toError
import luci.sixsixsix.powerampache2.data.remote.dto.toSong
import luci.sixsixsix.powerampache2.data.remote.dto.validated
import luci.sixsixsix.powerampache2.data.utils.PlayUri
import luci.sixsixsix.powerampache2.di.LocalDataSource
import luci.sixsixsix.powerampache2.di.OfflineModeDataSource
import luci.sixsixsix.powerampache2.di.PluginDataSource
import luci.sixsixsix.powerampache2.di.RemoteDataSource
import luci.sixsixsix.powerampache2.domain.SongsRepository
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.common.Constants.ERROR_INT
import luci.sixsixsix.powerampache2.domain.common.normalizeForSearch
import luci.sixsixsix.powerampache2.domain.common.removeDuplicates
import luci.sixsixsix.powerampache2.domain.datasource.DbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsOfflineDataSource
import luci.sixsixsix.powerampache2.domain.datasource.SongsRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.errors.ScrobbleException
import luci.sixsixsix.powerampache2.domain.models.AmpacheModel
import luci.sixsixsix.powerampache2.domain.models.Genre
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.plugin.info.InfoPluginDataSource
import luci.sixsixsix.powerampache2.domain.plugin.info.PluginSongData
import luci.sixsixsix.powerampache2.domain.plugin.lyrics.LyricsPluginDataSource
import luci.sixsixsix.powerampache2.domain.plugin.lyrics.PluginSongLyrics
import luci.sixsixsix.powerampache2.domain.utils.StorageManager
import luci.sixsixsix.powerampache2.domain.utils.WorkerHelper
import okio.IOException
import retrofit2.HttpException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * the source of truth is the database, stick to the single source of truth pattern, only return
 * data from database, when making a network call first insert data into db then read from db and
 * return/emit data.
 * When breaking a rule please add a comment with a TODO: BREAKING_RULE
 */
@Singleton
class SongsRepositoryImpl @Inject constructor(
    private val api: MainNetwork,
    db: MusicDatabase,
    private val errorHandler: ErrorHandler,
    private val storageManager: StorageManager,
    private val workerHelper: WorkerHelper,
    private val dbDataSource: DbDataSource,
    @OfflineModeDataSource private val songsOfflineDataSource: SongsOfflineDataSource,
    @LocalDataSource private val songsDbDataSource: SongsDbDataSource,
    @RemoteDataSource private val networkDataSource: SongsRemoteDataSource,
    applicationCoroutineScope: CoroutineScope,
    @PluginDataSource private val lyricsPluginDataSource: LyricsPluginDataSource,
    @PluginDataSource private val infoPluginDataSource: InfoPluginDataSource
): BaseAmpacheRepository(api, db, errorHandler), SongsRepository {

    //override val offlineSongsFlow = songsOfflineDataSource.offlineSongsFlow

    override val offlineSongsFlow: StateFlow<List<Song>> =
        flow {
            // The query for offline songs could be heavy, give enough time for the app to load
            // before the very first emission.
            delay(2_000)
            emitAll(songsOfflineDataSource.offlineSongsFlow)
        }.stateIn(
            scope = applicationCoroutineScope,
            started = SharingStarted.Eagerly, //SharingStarted.WhileSubscribed(60 * 1000),
            initialValue = listOf()
        )

    // TODO FIXME: this is initially null because the settings table is empty
    val songUrlDataStateFlow = dao.getSongUrlData()
        .stateIn(
        scope = applicationCoroutineScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    private suspend fun getOfflineSongList(): List<Song> =
        offlineSongsFlow.value.takeIf { it.isNotEmpty() }
            ?: offlineSongsFlow.first().takeIf { it.isNotEmpty() } ?: emptyList()

    init {
        applicationCoroutineScope.launch {
            dao.offlineModeEnabledFlow().distinctUntilChanged().collect {
                if (it != null && it == false) {
                    try {
                        backOnlineActions()
                    } catch (e: Exception) {
                        errorHandler.logError(e)
                    }
                }
            }
        }

        // this should be a config flag
        applicationCoroutineScope.launch {
            // restore downloads in case of db crash
            if (Constants.getConfig().performOfflineSongsSanityCheck)
                offlineSongsSanityCheckAndRestore()
        }
    }

    private suspend fun getOfflineSongsWithTimeout() = withTimeoutOrNull(300_000) {
        offlineSongsFlow.drop(1).first()
    } ?: offlineSongsFlow.value.takeIf { it.isNotEmpty() }
      ?: songsDbDataSource.getOfflineSongs()

    /**
     * The restoration is based on what is present in the database.
     * The restoration is only for files in the app storage, not custom storage.
     * This is an offline operation, works in both regular and offline mode.
     * IMPORTANT: this is based on the fact that songs are saved using the original filename,
     * changing the implementation of saveSong() will break this.
     * TODO: implement network search for files not present in the db.
     * TODO: also restore images instead of using the network ones.
     */
    private suspend fun offlineSongsSanityCheckAndRestore() {
        try {
            if (Constants.config.forceOfflineSongsSanityCheck
                || getOfflineSongsWithTimeout().isNullOrEmpty()) {
                val allSongs = songsDbDataSource.getAllSongs()
                val credentials = getCurrentCredentials()
                val songsFromStorage = storageManager.getAllSongsFromInternalStorages()
                val songEntities = mutableListOf<DownloadedSongEntity>()
                songsFromStorage.forEach { storedFile ->
                    val storedFilename = storedFile.name

                    val songs = allSongs.filter { songEntity -> songEntity.filename.contains(storedFilename) }
                    if (songs.isNotEmpty()) {
                        songs.forEach { song ->
                            println("aaaa find stored file ${song.filename}")
                            songEntities.add(
                                song.toDownloadedSongEntity(
                                    downloadedSongUri = storedFile.absolutePath,
                                    downloadedImageUri = song.imageUrl,
                                    owner = credentials.username,
                                    serverUrl = credentials.serverUrl
                                )
                            )
                        }
                    }
                }
                dao.addDownloadedSongsIgnoreOnConflict(songEntities.toList())
            }
        } catch (e: Exception) {
            errorHandler.logError(e)
        }
    }

    private suspend fun backOnlineActions() {
        scrobbleEverything()

        while(likedOffline.hasMore()) {
            likedOffline.pop()?.let { likedItem ->
                try {
                    likeApiCall(likedItem.id, likedItem.like, likedItem.type)
                } catch (e: Exception) {
                    errorHandler.logError(e)
                }
            }
        }

        while(ratedOffline.hasMore()) {
            ratedOffline.pop()?.let { ratedItem ->
                try {
                    rateApiCall(ratedItem.id, ratedItem.rating, ratedItem.type)
                } catch (e: Exception) {
                    errorHandler.logError(e)
                }
            }
        }
    }

    override suspend fun getSongs(
        fetchRemote: Boolean,
        query: String,
        offset: Int
    ) = if (!isOfflineModeEnabled()) {
        val minDbSongs = 200
        // get songs from db, if the result is less than minDbSongs
        // also get songs from network
        val isSearch = query.isNotBlank()
        val songsDb = //if (query.isNullOrBlank())
            dao.searchSong(query.normalizeForSearch())
        //else listOf()
        // always check network in case of search, if online
        if (isSearch || songsDb.size < minDbSongs) { // will always be less if it's a search
            getSongsNetwork(
                fetchRemote = fetchRemote,
                query = query,
                offset = offset,
                initialList = songsDb.map { it.toSong() }.toMutableList()
            )
        } else {
            flow {
                emit(Resource.Success(data = songsDb.map { it.toSong()}))
            }
        }
    } else {
        searchOfflineSongs(query)
    }

    override suspend fun getSongFromId(songId: String, forceRemote: Boolean): Song? =
        if (forceRemote) {
            getSongFromIdNetwork(songId)
        } else dao.getSongById(songId)?.run { toSong() } ?: getSongFromIdNetwork(songId)

    // TODO: log exception properly
    private suspend fun getSongFromIdNetwork(songId: String) =
        try { api.getSong(authToken(), songId).toSong() } catch (e: Exception) { null }

    private suspend fun getSongsNetwork(
        fetchRemote: Boolean,
        query: String,
        offset: Int,
        initialList: MutableList<Song> = mutableListOf()
    ): Flow<Resource<List<Song>>> = flow {
        emit(Resource.Loading(true))
        emit(Resource.Success(data = initialList.toList()))

        val auth = authToken()
        val credentials = getCurrentCredentials()
        val songs = if (query.isNullOrBlank()) {
            // not a search
            try {
                api.getSongsStats(
                    filter = MainNetwork.StatFilter.random,
                    authKey = auth,
                    username = getCredentials()?.username
                ).songs!!.map { it.toSong() }
            } catch (e: Exception) {
                listOf()
            }
        } else {
            // if this is a search
            val response = api.getSongs(auth, filter = query, offset = offset, limit = NETWORK_REQUEST_LIMIT_SONGS_SEARCH)
            response.error?.let { throw(MusicException(it.toError())) }
            response.songs!!.map { it.toSong() } // will throw exception if songs null
        }

        // db
        if (query.isNullOrBlank() && offset == 0 && CLEAR_TABLE_AFTER_FETCH) {
            // if it's just a search, or we were fetching more items (offset > 0) do not clear cache
            dao.clearSongs()
        }
        dao.insertSongs(songs.map { it.toSongEntity(username = credentials.username, serverUrl = credentials.serverUrl) })

        // stick to the single source of truth pattern despite performance deterioration
        val songsDb = dao.searchSong(query).map { it.toSong() }
        L( "getSongs songs from db after web ${songsDb.size}")

        val returnSongList = if (query.isNullOrBlank()) {
            // if not a search append the songsDb to the network result
            AmpacheModel.appendToList(songsDb.toMutableList(), initialList)
            initialList
        } else {
            // if it's a search return what the db found
            songsDb
        }

        emit(Resource.Success(data = returnSongList, networkData = songs))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getSongs()", e, this) }

    private suspend fun getDbSongs(albumId: String, isOfflineModeEnabled: Boolean ): List<Song> =
        if (isOfflineModeEnabled) {
            dao.getOfflineSongsFromAlbum(albumId).map { it.toSong() }
        } else {
            dao.getSongFromAlbum(albumId).map { it.toSong() }
        }

    /**
     * TODO BREAKING_RULE: inconsistent data in the response, must use network response.
     *   INVESTIGATE !
     *
     * USE Network response for this, database not reliable for unknown reason
     * use the cache to just preload some data
     */
    override suspend fun getSongsFromAlbum(
        albumId: String,
        fetchRemote: Boolean
    ): Flow<Resource<List<Song>>> = flow {
        emit(Resource.Loading(true))
        val isOfflineMode = isOfflineModeEnabled()
        val localSongs = getDbSongs(albumId, isOfflineMode)
        if (!checkEmitCacheData(removeDuplicates(localSongs), fetchRemote, this) || isOfflineMode) {
            emit(Resource.Loading(false))
            return@flow
        }

        val response = api.getSongsFromAlbum(authToken(), albumId = albumId)
        response.error?.let { throw(MusicException(it.toError())) }
        val songs = response.songs!!.map { songDto -> songDto.toSong() } // will throw exception if songs null
        L("getSongsFromAlbum songs from web", songs.size)

        // TODO BREAKING_RULE single source of truth. (see function doc)
        emit(Resource.Success(data = removeDuplicates(songs), networkData = removeDuplicates(songs)))
        emit(Resource.Loading(false))

        // cache songs after emitting success because the result of this is not used right now
        cacheSongs(songs)
    }.catch { e -> errorHandler("getSongsFromAlbum()", e, this) }

    private fun removeDuplicates(songs: List<Song>) =
        if (Constants.config.removeDuplicateSongs) songs.removeDuplicates() else songs

    private suspend fun getSongsStats(statFilter: MainNetwork.StatFilter, fetchRemote: Boolean = true) =
        if (!isOfflineModeEnabled()) flow {
            emit(Resource.Loading(true))

            // recent, frequent and the liked songs are read from the saved ones first
            if (statFilter == MainNetwork.StatFilter.recent) {
                emit(Resource.Success(data = dao.getSongHistory().map { it.toSong() }, networkData = null))
            } else if (statFilter == MainNetwork.StatFilter.frequent) {
                emit(Resource.Success(data = dao.getMostPlayedSongs().map { it.toSong() }, networkData = null))
            } else if (statFilter == MainNetwork.StatFilter.flagged) {
                // the liked songs already saved are shown at once, in the order of the list of the liked songs
                emit(Resource.Success(data = dao.getFlaggedSongs().map { it.toSong() }.sortedWith(likedSongsOrder), networkData = null))
            }

            if (!fetchRemote) {
                emit(Resource.Loading(false))
                return@flow
            }

            val cred = getCurrentCredentials()
            getSongsStatCall(authToken(), statFilter)?.map { it.toSong() }?.let { songs ->
                cacheSongs(songs)
                when (statFilter) {
                    MainNetwork.StatFilter.recent -> {
                        // cache new history
                        // lastPlayed info not available in the song object, to keep the order of
                        // the songs consistent, use current time and subtract the index of the song
                        // in the array returned by the server
                        val lastPlayed = System.currentTimeMillis()
                        dao.addSongsToHistory(songs.mapIndexed { index, so -> so.toHistoryEntity(
                            username = cred.username,
                            serverUrl = cred.serverUrl,
                            lastPlayed = lastPlayed - index) })

                        emit(Resource.Success(data = dao.getSongHistory().map { it.toSong() }.toMutableList(), networkData = songs))
                    }
                    MainNetwork.StatFilter.frequent -> {
                        // songs are saved already, just fetch them again and emit
                        emit(
                            Resource.Success(
                                data = dao.getMostPlayedSongs().ifEmpty {
                                    dao.getMostPlayedSongsLocal() }.map { it.toSong() },
                                networkData = songs))
                    }
                    MainNetwork.StatFilter.flagged -> {
                        // the answer of the server takes the order of the saved list: the list stays in place
                        emit(Resource.Success(data = songs.sortedWith(likedSongsOrder), networkData = songs))
                    }
                    else -> {
                        emit(Resource.Success(data = songs, networkData = songs))
                    }
                }
            }?:run {
                throw Exception("error connecting or getting data in getSongsStats")
            }
            emit(Resource.Loading(false))
        }.catch { e -> errorHandler("getSongsStats()", e, this) }
        else
            getSongsStatsDb(statFilter)

    private suspend fun getSongsStatsDb(statFilter: MainNetwork.StatFilter) = flow {
        emit(Resource.Loading(true))
        val songs = when(statFilter) {
            MainNetwork.StatFilter.random -> dao.getRandomOfflineSongs()
            MainNetwork.StatFilter.recent -> dao.getOfflineSongHistory()
            MainNetwork.StatFilter.newest -> dao.getRecentlyReleasedOfflineSongs()
            MainNetwork.StatFilter.frequent -> dao.getMostPlayedOfflineSongs()
            MainNetwork.StatFilter.flagged -> dao.getLikedOfflineSongs()
            MainNetwork.StatFilter.forgotten -> listOf()
            MainNetwork.StatFilter.highest -> dao.getHighestRatedOfflineSongs()
        }.map { it.toSong() }
        emit(Resource.Success(data = songs, networkData = songs))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getSongsStats()", e, this) }

    private suspend fun getSongsStatCall(auth: String, statFilter: MainNetwork.StatFilter) =
        api.getSongsStats(auth,
            username = getCredentials()?.username,
            filter = statFilter,
            limit = getStatCallLimit(statFilter)
        ).songs

    private fun getStatCallLimit(statFilter: MainNetwork.StatFilter) = when(statFilter) {
        MainNetwork.StatFilter.random -> SONGS_DEFAULT_LIMIT_FETCH
        MainNetwork.StatFilter.recent -> Constants.config.songsRecentFetchLimit
        MainNetwork.StatFilter.newest -> SONGS_DEFAULT_LIMIT_FETCH
        MainNetwork.StatFilter.frequent -> Constants.config.songsFrequentFetchLimit
        MainNetwork.StatFilter.flagged -> Constants.config.songsFlaggedFetchLimit
        MainNetwork.StatFilter.forgotten -> SONGS_DEFAULT_LIMIT_FETCH
        MainNetwork.StatFilter.highest -> Constants.config.songsHighestFetchLimit
    }

    override suspend fun getRecentSongs(fetchRemote: Boolean) =
        getSongsStats(MainNetwork.StatFilter.recent, fetchRemote)

    override suspend fun getNewestSongs() =
        getSongsStats(MainNetwork.StatFilter.newest)

    override suspend fun getHighestSongs() =
        getSongsStats(MainNetwork.StatFilter.highest)

    override suspend fun getFrequentSongs() =
        getSongsStats(MainNetwork.StatFilter.frequent)

    override suspend fun getFlaggedSongs() =
        getSongsStats(MainNetwork.StatFilter.flagged)

    override suspend fun getRandomSongs() =
        getSongsStats(MainNetwork.StatFilter.random)

    override suspend fun rateSong(albumId: String, rate: Int): Flow<Resource<Any>> =
        rate(albumId, rate, MainNetwork.Type.song)

    override suspend fun likeSong(id: String, like: Boolean): Flow<Resource<Any>> =
        like(id, like, MainNetwork.Type.song)

    override suspend fun getSongsByGenre(
        genre: Genre,
        fetchRemote: Boolean,
        offset: Int
    ): Flow<Resource<List<Song>>> = flow {
        emit(Resource.Loading(true))

        if (offset == 0) {
            val localSongs = dao.searchSongByGenre(genre.name)
            val isDbEmpty = localSongs.isEmpty()
            if (!isDbEmpty) {
                emit(Resource.Success(data = localSongs.map { it.toSong() }))
            }
            val shouldLoadCacheOnly = !isDbEmpty && !fetchRemote
            if(shouldLoadCacheOnly) {
                emit(Resource.Loading(false))
                return@flow
            }
        }

        val auth = getSession()!!
        val credentials = getCurrentCredentials()
        val response = api.getSongsByGenre(auth.auth, genreId = genre.id, offset = offset)
        response.error?.let { throw(MusicException(it.toError())) }
        val songs = response.songs!!.map { it.toSong() } //will throw exception if artist null

        if (CLEAR_TABLE_AFTER_FETCH) {
            // if it's just a search do not clear cache
            dao.clearSongs()
        }
        dao.insertSongs(songs.map { it.toSongEntity(username = credentials.username, serverUrl = credentials.serverUrl) })
        // stick to the single source of truth pattern despite performance deterioration
        emit(Resource.Success(data = dao.searchSongByGenre(genre.name).map { it.toSong() }, networkData = songs))

        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getArtists()", e, this) }

    suspend fun searchOfflineSongs(query: String) = flow {
        emit(Resource.Loading(true))
        val songs = dao.searchOfflineSongs(query).map { it.toSong() }
        emit(Resource.Success(songs))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getSongsStats()", e, this) }


    override suspend fun getSongsForQuickPlay() = flow {
        emit(Resource.Loading(true))
        val resultSet = HashSet<Song>()
        // add downloaded songs
        try { resultSet.addAll(dao.getMostPlayedOfflineSongs().map { it.toSong() }) } catch (e: Exception) { }
        try { resultSet.addAll(dao.getLikedOfflineSongs().map { it.toSong() }) } catch (e: Exception) { }
        try { resultSet.addAll(dao.getHighestRatedOfflineSongs().map { it.toSong() }) } catch (e: Exception) { }
        if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
            try { resultSet.addAll(dao.getOfflineSongs().map { it.toSong() }) } catch (e: Exception) { }
        }
        // add cached songs? Too many can cause a crash when saving state
        // resultSet.addAll(dao.searchSong("").map { it.toSong() })
        // if not big enough start fetching from web
        if (!isOfflineModeEnabled()) {
            // try add cached songs first
            if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                try { resultSet.addAll(dao.getMostPlayedSongs().map { it.toSong() }) } catch (e: Exception) { }
            }
            if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                try { resultSet.addAll(dao.getMostPlayedSongsLocal().map { it.toSong() }) } catch (e: Exception) { }
            }
            if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                try { resultSet.addAll(dao.searchSong("").map { it.toSong() }) } catch (e: Exception) { }
            }
            try {
                if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                    // if not enough downloaded songs fetch most played songs
                    val auth = authToken()
                    getSongsStatCall(auth, MainNetwork.StatFilter.frequent)?.map { it.toSong() }?.let { freqSongs ->
                        cacheSongs(freqSongs)
                        resultSet.addAll(freqSongs)
                    }
                    if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                        // if still not enough songs fetch random songs
                        getSongsStatCall(auth, MainNetwork.StatFilter.flagged)?.map { it.toSong() }?.let { flagSongs ->
                            cacheSongs(flagSongs)
                            resultSet.addAll(flagSongs)
                        }
                    }
                    if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                        // if still not enough songs fetch random songs
                        getSongsStatCall(auth, MainNetwork.StatFilter.highest)?.map { it.toSong() }?.let { highestSongs ->
                            cacheSongs(highestSongs)
                            resultSet.addAll(highestSongs)
                        }
                    }
                    if (resultSet.size < QUICK_PLAY_MIN_SONGS) {
                        // if still not enough songs fetch random songs
                        getSongsStatCall(auth, MainNetwork.StatFilter.random)?.map { it.toSong() }?.let { randSongs ->
                            cacheSongs(randSongs)
                            resultSet.addAll(randSongs)
                        }
                    }
                }
            } catch (e: HttpException) {
                // do not fail in case of http exception, just return offline songs
                // TODO emit error anyway at the end?
            } catch (e: IOException) {
                // do not fail in case of IOException, just return offline songs
            }
        }
        val shuffledSongList = resultSet.toList().shuffled().apply {
            if (size > Constants.config.queueSizeLimit)
                subList(0, Constants.config.queueSizeLimit)
        }
        emit(Resource.Success(data = shuffledSongList, networkData = shuffledSongList))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getSongsForQuickPlay()", e, this) }

    /**
     * Attempts to get the song URI from downloaded songs first, if not present, build a remote Url.
     */
    override suspend fun getSongUri(song: Song) =
        getOfflineSongList().firstOrNull { it.mediaId == song.mediaId }?.songUrl?.let { PlayUri.fromLocalPath(it) } //dao.getDownloadedSong(song.mediaId, song.artist.id, song.album.id)?.songUri
            ?: buildSongUrl(song)

    /**
     * Build Url for Ampache stream action
     * https://www.servername.org/server/json.server.php?action=stream&
     * auth=878944fc45e121977229fe8027e52187
     * &type=song
     * &id=8895
     */
    private suspend fun buildSongUrl(song: Song) = songUrlDataStateFlow.first()?.run { /*dao.getSongUrlData()*/
        getUrl(song.mediaId)
    } ?: getSession()?.auth ?.let { auth ->
        SongUrl(
            authToken = auth,
            serverUrl = getCredentials()!!.serverUrl
        ).getUrl(song.mediaId)
    } ?: song.songUrl

//    override suspend fun isSongAvailableOffline(song: Song): Boolean =
//        isSongAvailableOffline(song.mediaId, song.artist.id, song.album.id)
//
//    private suspend fun isSongAvailableOffline(songId: String, artistId: String, albumId: String): Boolean =
//        dao.getDownloadedSong(songId, artistId, albumId) != null

    override suspend fun isSongAvailableOffline(song: Song) =
        getOfflineSongList().firstOrNull { it.mediaId == song.mediaId } != null

    // TODO FIX maybe should not be a flow since it only launches the worker,
    //  I don't need any result from this function
    override suspend fun downloadSong(song: Song): Flow<Resource<Any>> = channelFlow {
        send(Resource.Loading(true))
        startDownloadingSong(song)?.let {
            // retrieve the requestID
        } ?: run {
            // duplicate download
        }
        send(Resource.Success(data = Any(), networkData = Any()))
        send(Resource.Loading(false))
    }.catch { e -> errorHandler("downloadSong()", e, this) }

    /**
     * @return a UUID if download started successfully or null if it's a duplicate
     * @throws and exception in any other case
     */
    @Throws(Exception::class)
    private suspend fun startDownloadingSong(song: Song): UUID? {
        val isSongDownloadedAlready =
            dao.getDownloadedSong(song.mediaId, song.artist.id, song.album.id) != null

        if (isSongDownloadedAlready) {
            return null
        }

        return workerHelper.startSongDownloadWorker(
            authToken = authToken(),
            username = getCurrentCredentials().username,
            song = song
        ).also { requestId -> L("Download worker requestId: $requestId") }
    }

    override suspend fun downloadSongs(songs: List<Song>) {
        songs.forEach { song ->
            try {
                startDownloadingSong(song)?.let {
                    // retrieve the requestID
                } ?: run {
                    // duplicate download
                }
            } catch (e: Exception) {
                errorHandler.logError(e)
            }
        }
    }

    @Throws(Exception::class)
    override suspend fun downloadSongAndAddToDb(songId: String): Song? =
        dbDataSource.getSongById(songId)?.let { song ->
            if (!isSongAvailableOffline(song)) {
                // the file may already be on disk (identical name in the same location):
                // skip the download but still record it in the database
                val existingPath = storageManager.existingSongPath(song)
                if (existingPath != null) {
                    L("aaaa Song already exists on disk, adding to db only")
                    val filepathImage = storageManager.existingSongArtPath(song) ?: song.imageUrl
                    dbDataSource.addDownloadedSong(song, filepath = existingPath, imageFilePath = filepathImage)
                } else {
                    val inputStream = networkDataSource.downloadSong(authKey = authToken(), songId = songId)
                    val filepath = storageManager.saveSong(song, inputStream)
                    val filepathImage = try {
                        val inputStreamImage = networkDataSource.downloadArt(song.id, authKey = authToken())
                        storageManager.saveImage(song, inputStreamImage)
                    } catch (e: Exception) {
                        // in case of error downloading, fallback to song image url
                        song.imageUrl
                    }
                    dbDataSource.addDownloadedSong(song, filepath = filepath, imageFilePath = filepathImage)
                }
            }
            song
        }


    private suspend fun emitDownloadSuccess(fc: ProducerScope<Resource<Any>>){
        fc.send(Resource.Success(data = Any(), networkData = Any()))
        fc.send(Resource.Loading(false))
    }

    private suspend fun emitDownloadProgress(fc: ProducerScope<Resource<Any>>, value: Int){
        fc.send(Resource.Loading((value != 100)))
    }

    override suspend fun deleteDownloadedSong(song: Song) = flow {
        emit(Resource.Loading(true))
        dao.deleteDownloadedSong(songId = song.mediaId)
        storageManager.deleteSong(song)
        emit(Resource.Success(data = Any(), networkData = Any()))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("downloadSong()", e, this) }

    override suspend fun getSongShareLink(song: Song) = flow {
        emit(Resource.Loading(true))
        val response = api.createShare(
            getSession()!!.auth,
            id = song.mediaId,
            type = MainNetwork.Type.song
        )
        response.error?.let { throw(MusicException(it.toError())) }
        response.publicUrl!!.apply {
            emit(Resource.Success(data = this, networkData = this))
        }
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getSongShareLink()", e, this) }

    override suspend fun getDownloadedSongById(songId: String): Song? =
        dao.getSongById(songId)?.toSong()


    /**
     * Note: Only scrobble offline songs
     */
    @Throws(Exception::class)
    override suspend fun syncLibrary(): Int {
        val startedAt = System.currentTimeMillis()
        val auth = authToken()
        var offset = 0
        var count = 0
        var firstIdOfTheLastPage: String? = null
        // page after page until the server returns an empty page: a server may give fewer
        // songs than asked for a page, so a short page is not the end
        while (true) {
            val songs = readLibraryPage(auth, offset)
            if (songs.isEmpty()) break
            // a server that ignores the offset gives the same first page again: stop there
            val firstId = songs.first().mediaId
            if (firstId == firstIdOfTheLastPage) {
                Log.i(SYNC_LOG, "the server gives the same page again: the reading stops")
                break
            }
            firstIdOfTheLastPage = firstId
            cacheSongs(songs)
            count += songs.size
            offset += songs.size
            Log.i(SYNC_LOG, "library: $count songs read, ${System.currentTimeMillis() - startedAt} ms")
        }
        Log.i(SYNC_LOG, "library read: $count songs in ${System.currentTimeMillis() - startedAt} ms")
        return count
    }

    @Throws(Exception::class)
    override suspend fun syncDownloadedSongs(): Int {
        val startedAt = System.currentTimeMillis()
        val credentials = getCurrentCredentials()
        val files = storageManager.getCustomStorageSongFiles()
        if (files.isEmpty()) {
            Log.i(SYNC_LOG, "no music file found in the custom download location")
            return 0
        }
        Log.i(SYNC_LOG, "files found in the custom download location: ${files.size}, ${System.currentTimeMillis() - startedAt} ms")
        val downloaded = dao.getOfflineSongs().map { it.mediaId }.toHashSet()
        // a file whose song is not in the cache yet: the whole library is read, once
        if (filesWithSong(files, dao.getSongFilenames()) < files.size) {
            try {
                syncLibrary()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // the library could not be read to the end: the songs read before are used all the same
                Log.i(SYNC_LOG, "the library could not be read to the end: ${e.javaClass.simpleName} ${e.message}")
            }
        }
        val matches = matchStoredFiles(files, dao.getSongFilenames(), downloaded)
        Log.i(SYNC_LOG, "files with a song on the server: ${matches.size}, already known as downloaded: ${downloaded.size}")
        if (matches.isEmpty()) return 0
        // by groups: a database accepts a limited number of values in a single question
        val songs = matches.map { it.mediaId }.distinct().chunked(SYNC_SONGS_PER_QUERY)
            .flatMap { ids -> dao.getSongsByIds(ids) }
            .associateBy { it.mediaId.lowercase() }
        val entities = matches.mapNotNull { match ->
            val song = songs[match.mediaId.lowercase()]?.toSong() ?: return@mapNotNull null
            song.toDownloadedSongEntity(
                downloadedSongUri = match.file.uri,
                downloadedImageUri = song.imageUrl,
                owner = credentials.username,
                serverUrl = credentials.serverUrl
            )
        }
        dao.addDownloadedSongsIgnoreOnConflict(entities)
        Log.i(SYNC_LOG, "songs added to the downloads: ${entities.size}, ${System.currentTimeMillis() - startedAt} ms")
        return entities.size
    }

    /** One page of the library; a page that fails is asked again, a few times with a pause. */
    private suspend fun readLibraryPage(auth: String, offset: Int): List<Song> {
        var lastError: Exception? = null
        repeat(SYNC_PAGE_ATTEMPTS) { attempt ->
            try {
                // the same request as the list of songs of the application: an empty filter, never
                // a filter left out, which some servers refuse
                return api.getSongs(authKey = auth, filter = "", limit = SYNC_LIBRARY_PAGE_SIZE, offset = offset)
                    .validated().songs.orEmpty().map { it.toSong() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.i(SYNC_LOG, "page at $offset failed (${attempt + 1} of $SYNC_PAGE_ATTEMPTS): ${e.javaClass.simpleName} ${e.message}")
                // a pause before the next try only
                if (attempt < SYNC_PAGE_RETRY_DELAYS_MS.size) delay(SYNC_PAGE_RETRY_DELAYS_MS[attempt])
            }
        }
        throw lastError ?: IllegalStateException("the page at $offset could not be read")
    }

    override suspend fun scrobble(song: Song) = flow {
        emit(Resource.Loading(true))
        if (isSongAvailableOffline(song)) {
            songsToScrobble.add(ScrobbleData(song))
            L("scrobble song available offline", songsToScrobble.size)
            scrobbleEverything()
            emit(Resource.Success(data = Any(), networkData = Any()))
        } else {
            if (Constants.config.isRecordPlayApiEnabled) {
                scrobbleApiCall(authToken(), ScrobbleData(song))
            }
        }
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("scrobble()", e, this) }

    private suspend fun scrobbleEverything() {
        if (!isOfflineModeEnabled()) {
            while(songsToScrobble.hasMore()) {
                // delay(21000)
                songsToScrobble.pop()?.let { sts ->
                    if (scrobbleApiCall(authToken(), sts)) {
                        L("scrobble success!", songsToScrobble.size, sts.song.name)
                    } else {
                        L("scrobble failed", songsToScrobble.size, sts.song.name)
                    }
                }
            }
        }
    }

    override suspend fun addToHistory(song: Song) = getCurrentCredentials().run {
        // Nextcloud does not return a play count, pick that up from database if available
        val playCount = max((dao.getSongFromHistory(song.mediaId)?.playCount ?: ERROR_INT), song.playCount) + 1
        dao.addSongToHistory(HistoryEntity.newEntry(mediaId = song.mediaId,
            playCount = playCount,
            username = this.username,
            serverUrl = this.serverUrl
        ))
        true
    }

    @Throws(Exception::class)
    private suspend fun scrobbleApiCall(auth: String, scrobbleData: ScrobbleData) =
        api.recordPlay(auth, scrobbleData.song.mediaId, scrobbleData.unixTimestamp).run {
            error?.let { throw (ScrobbleException(it.toError())) }
            (success != null)
        }
//        api.scrobble(
//            authKey = auth,
//            song = song.name,
//            artist = song.artist.name,
//            album = song.album.name
//        ).run {
//            error?.let { throw (ScrobbleException(it.toError())) }
//            (success != null)
//        }

    override suspend fun getPluginSongLyrics(
        songTitle: String,
        albumTitle: String,
        artistName: String
    ): PluginSongLyrics = lyricsPluginDataSource.getLyrics(songTitle, albumTitle, artistName)

    override suspend fun getPluginSongData(
        songId: String,
        songMbId: String,
        songTitle: String,
        albumTitle: String,
        artistName: String
    ): PluginSongData = infoPluginDataSource.getSongInfo(
        songId = songId,
        musicBrainzId = songMbId,
        songTitle = songTitle,
        albumTitle = albumTitle,
        artistName = artistName
    )
}

/** The tag of the lines the synchronisations write in the log of the device. */
const val SYNC_LOG = "PowerAmpacheSync"

/**
 * The order of the list of the liked songs: by title whatever the case, then by id. The saved list
 * and the answer of the server both follow it, so the list stays in place when the answer arrives.
 */
private val likedSongsOrder: Comparator<Song> =
    compareBy<Song> { it.title.lowercase() }.thenBy { it.mediaId }

/** How many songs are asked from the database in one question during a synchronisation. */
const val SYNC_SONGS_PER_QUERY = 500

/**
 * How many songs are asked from the server in one page during a synchronisation of the library.
 * Kept below the biggest size of a page of the statistics: a long answer is more easily cut
 * by a server or a proxy on its way.
 */
const val SYNC_LIBRARY_PAGE_SIZE = 1000

/** How many albums are asked from the server in one page during a synchronisation of the library. */
const val SYNC_COLLECTIONS_PAGE_SIZE = 500

/** How many times a page is asked for before the reading gives up, and the pauses between two tries. */
const val SYNC_PAGE_ATTEMPTS = 3
val SYNC_PAGE_RETRY_DELAYS_MS = listOf(1_000L, 3_000L)
