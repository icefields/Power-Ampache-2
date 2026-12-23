package luci.sixsixsix.powerampache2.domain.utils

import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import luci.sixsixsix.powerampache2.domain.models.Song
import java.io.File
import java.io.InputStream

interface StorageManager {
    @Throws(Exception::class) suspend fun saveSong(song: Song, inputStream: InputStream): String
    @Throws(Exception::class) suspend fun saveImage(song: Song, inputStream: InputStream): String
    /**
     * Path of the song file already saved at its download location (same directory,
     * identical filename, matching size when the size is known), or null when there is
     * none. A size mismatch means an incomplete or different file: the caller should
     * download again instead of keeping it.
     */
    @Throws(Exception::class) suspend fun existingSongPath(song: Song): String?
    /** path of the artwork already saved next to [song], or null when there is none */
    @Throws(Exception::class) suspend fun existingSongArtPath(song: Song): String?
    @Throws(Exception::class) suspend fun saveEpisode(episode: PodcastEpisode, inputStream: InputStream): String
    @Throws(Exception::class) suspend fun saveEpisodeImage(episode: PodcastEpisode, inputStream: InputStream): String
    /** path is the value returned by saveEpisode: an absolute path or a SAF content uri */
    @Throws(Exception::class) suspend fun deleteEpisodeFile(path: String): Boolean
    /** true when the file at [path] (an absolute path or a SAF content uri) is still on storage */
    @Throws(Exception::class) suspend fun isFilePresent(path: String): Boolean
    @Throws(Exception::class) suspend fun deleteSong(song: Song): Boolean
    @Throws(Exception::class) suspend fun deleteAll(): Boolean
    @Throws(Exception::class) suspend fun getAllSongsFromInternalStorages(): List<File>

    /**
     * The music files kept in the custom download location, every folder of account included.
     * Empty when no custom location is set.
     */
    @Throws(Exception::class) suspend fun getCustomStorageSongFiles(): List<StoredSongFile>
}
