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

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.data.common.SafFolderHelper
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.common.Constants
import luci.sixsixsix.powerampache2.domain.errors.FileWriteException
import luci.sixsixsix.powerampache2.domain.models.PodcastEpisode
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import luci.sixsixsix.powerampache2.domain.models.Song
import luci.sixsixsix.powerampache2.domain.utils.SharedPreferencesManager
import luci.sixsixsix.powerampache2.domain.utils.StorageManager
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

private const val BUFFER_SIZE = 4 * 1024
private const val SUB_DIR = "offline_music"

class StorageManagerImpl @Inject constructor(
    private val musicRepository: MusicRepository,
    @ApplicationContext private val context: Context,
    private val sharedPreferencesManager: SharedPreferencesManager
): StorageManager {
    private fun isStorageCustom(downloadRootUri: Uri?) = downloadRootUri.let {
        it != null && it.toString().isNotBlank() && it.toString() != getFilesDir() && it.toString() != getExternalFilesDir()
    }

    @Throws(Exception::class)
    override suspend fun saveSong(song: Song, inputStream: InputStream) =
        withContext(Dispatchers.IO) {
            try {
                val safFolderHelper = SafFolderHelper(context)
                val rootUri = sharedPreferencesManager.customDownloadRootUri
                return@withContext if (Constants.getConfig().enableExternalDirDownloads
                    && isStorageCustom(rootUri)) {
                    safFolderHelper.writeFile(
                        rootUri = rootUri!!,
                        fullPath = getDirPathFromSong(song),
                        fileName = getFileNameFromSong(song),
                        mimeType = song.mime,
                        inputStream = inputStream,
                        bufferSize = BUFFER_SIZE
                    ).toString()
                } else {
                    val absoluteDirPath = getAbsolutePathDir(song)
                    val directory = File(absoluteDirPath!!) // TODO fix double-bang
                    if (!directory.exists()) {
                        directory.mkdirs()
                    }

                    val absolutePath = getAbsolutePathFile(song)!! // TODO fix double-bang!!
                    val fos = FileOutputStream(absolutePath)
                    fos.use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var read: Int
                        while (inputStream.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }

                    absolutePath
                }
            } catch (e: Exception) {
                throw FileWriteException("error writing file: ${e.localizedMessage}")
            } finally {
                inputStream.close()
            }
        }

    @Throws(Exception::class)
    override suspend fun saveImage(song: Song, inputStream: InputStream) =
        withContext(Dispatchers.IO) {
            val absoluteDirPath = getAbsolutePathDir(song)
            val directory = File(absoluteDirPath!!)
            if (!directory.exists()) {
                directory.mkdirs()
            }
            val absolutePath = StringBuffer(absoluteDirPath).append("/").append(song.album.id).append(".png").toString()

            try {
                val fos = FileOutputStream(absolutePath)
                fos.use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var read: Int
                    while (inputStream.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
                return@withContext absolutePath
            } catch (e: Exception) {
                throw e
            } finally {
                inputStream.close()
            }
        }

    /**
     * The song file at its download location: same directory, identical filename.
     * When the song size is known, a mismatching file size means an incomplete or
     * different file (a partial download from an earlier failure): return null so the
     * caller downloads again instead of trusting a broken file.
     */
    @Throws(Exception::class)
    override suspend fun existingSongPath(song: Song): String? = withContext(Dispatchers.IO) {
        val expectedSize = song.size.takeIf { it > 0L }
        val rootUri = sharedPreferencesManager.customDownloadRootUri
        if (Constants.getConfig().enableExternalDirDownloads && isStorageCustom(rootUri)) {
            SafFolderHelper(context).getOrCreatePath(rootUri!!, getDirPathFromSong(song))
                .findFile(getFileNameFromSong(song))?.let { document ->
                    if (expectedSize == null || document.length() == expectedSize) {
                        document.uri.toString()
                    } else {
                        null // partial or different file: download again
                    }
                }
        } else {
            val absolutePath = getAbsolutePathFile(song) ?: return@withContext null
            when {
                !File(absolutePath).exists() -> null
                expectedSize == null -> absolutePath
                File(absolutePath).length() == expectedSize -> absolutePath
                else -> null // partial or different file: download again
            }
        }
    }

    /** the artwork is saved next to the song files as <album-id>.png in app storage */
    @Throws(Exception::class)
    override suspend fun existingSongArtPath(song: Song): String? = withContext(Dispatchers.IO) {
        val artFile = getAbsolutePathDir(song)?.let { dir -> File(dir, "${song.album.id}.png") }
        artFile?.takeIf { it.exists() }?.absolutePath
    }

    @Throws(Exception::class)
    override suspend fun saveEpisode(episode: PodcastEpisode, inputStream: InputStream): String =
        withContext(Dispatchers.IO) {
            try {
                val relativeDir = episodeRelativeDir(episode)
                val fileName = episodeFileName(episode)
                val rootUri = sharedPreferencesManager.customDownloadRootUri
                if (Constants.getConfig().enableExternalDirDownloads && isStorageCustom(rootUri)) {
                    val folder = SafFolderHelper(context).getOrCreatePath(rootUri!!, relativeDir)
                    folder.findFile(fileName)?.delete()
                    val document = folder.createFile(episode.mime.ifBlank { "application/octet-stream" }, fileName)
                        ?: throw FileWriteException("cannot create file: $fileName")
                    writeOrDelete(inputStream, onFailure = { document.delete() }) {
                        context.contentResolver.openOutputStream(document.uri)
                            ?: throw FileWriteException("cannot open file: $fileName")
                    }
                    document.uri.toString()
                } else {
                    val directory = File(getEpisodeAbsoluteDir(relativeDir))
                    if (!directory.exists()) {
                        directory.mkdirs()
                    }
                    val file = File(directory, fileName)
                    writeOrDelete(inputStream, onFailure = { file.delete() }) { FileOutputStream(file) }
                    file.absolutePath
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FileWriteException) {
                throw e
            } catch (e: Exception) {
                throw FileWriteException("error writing episode file: ${e.localizedMessage}")
            } finally {
                inputStream.close()
            }
        }

    @Throws(Exception::class)
    override suspend fun saveEpisodeImage(episode: PodcastEpisode, inputStream: InputStream): String =
        withContext(Dispatchers.IO) {
            try {
                val directory = File(getEpisodeAbsoluteDir(episodeRelativeDir(episode)))
                if (!directory.exists()) {
                    directory.mkdirs()
                }
                val file = File(directory, "${episode.podcast.id}.png")
                writeOrDelete(inputStream, onFailure = { file.delete() }) { FileOutputStream(file) }
                file.absolutePath
            } finally {
                inputStream.close()
            }
        }

    /**
     * Copies [inputStream] to the output from [openOutput]. If the copy fails or the coroutine is
     * cancelled, closes the input to stop a blocked read, calls [onFailure] to remove the
     * unfinished output, and rethrows.
     */
    private suspend fun writeOrDelete(
        inputStream: InputStream,
        onFailure: () -> Unit,
        openOutput: () -> OutputStream
    ) {
        val closeOnCancel = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                try { inputStream.close() } catch (_: Exception) { }
            }
        }
        try {
            openOutput().use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        } catch (e: Throwable) {
            try { onFailure() } catch (_: Exception) { }
            // a read that fails because the input was closed on cancel reports the cancellation
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            closeOnCancel.dispose()
        }
    }

    /** true when the file at [path] is still on storage: an absolute path or a SAF content uri */
    @Throws(Exception::class)
    override suspend fun isFilePresent(path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.startsWith("content://")) {
            DocumentFile.fromSingleUri(context, Uri.parse(path))?.exists() ?: false
        } else {
            File(path).exists()
        }
    }

    /** true when the file is gone after the call, also when it was already missing */
    @Throws(Exception::class)
    override suspend fun deleteEpisodeFile(path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.startsWith("content://")) {
            val document = DocumentFile.fromSingleUri(context, Uri.parse(path))
                ?: return@withContext false
            !document.exists() || document.delete()
        } else {
            File(path).let { file -> !file.exists() || file.delete() }
        }
    }

    @Throws(Exception::class)
    private suspend fun getEpisodeAbsoluteDir(relativeDir: String): String {
        val owner = musicRepository.getUsername() ?: throw FileWriteException("username is null")
        return "${getStorage()}/$SUB_DIR/$owner/$relativeDir"
    }

    private fun getDirPathFromSong(song: Song): String {
        val fullPath = song.filename
        val lastSlashIndex = fullPath.lastIndexOf('/')
        return if (lastSlashIndex != -1) fullPath.take(lastSlashIndex) else ""
    }

    private fun getFileNameFromSong(song: Song): String {
        val fullPath = song.filename
        val lastSlashIndex = fullPath.lastIndexOf('/')
        val fileName = if (lastSlashIndex != -1) fullPath.substring(lastSlashIndex + 1) else fullPath
        return fileName
    }

    @Throws(Exception::class)
    override suspend fun getCustomStorageSongFiles() = withContext(Dispatchers.IO) {
        val rootUri = sharedPreferencesManager.customDownloadRootUri
        if (!isStorageCustom(rootUri)) return@withContext listOf()
        val root = DocumentFile.fromTreeUri(context, rootUri!!) ?: return@withContext listOf()
        // in a custom location the files sit directly under the chosen folder, in the folders of
        // their songs: their path after the root is the file name of the song on the server
        songFilesIn(root, "")
    }

    /**
     * The music files of a folder and of its subfolders, with their path after the chosen folder:
     * this is the file name of the song on the server.
     */
    private fun songFilesIn(folder: DocumentFile, path: String): List<StoredSongFile> =
        folder.listFiles().flatMap { file ->
            val filePath = customLocationPath(path, file.name.orEmpty())
            when {
                // the episodes of podcasts are kept apart and have their own way of being found
                file.isDirectory && file.name.equals(PODCASTS_DIR, ignoreCase = true) -> listOf()
                file.isDirectory -> songFilesIn(file, filePath)
                file.isFile && !file.isImage() -> listOf(StoredSongFile(relativePath = filePath, uri = file.uri.toString()))
                else -> listOf()
            }
        }

    private fun DocumentFile.isImage() = listOf("png", "jpg", "jpeg", "webp").any { name.orEmpty().endsWith(it, ignoreCase = true) }

    @Throws(Exception::class)
    override suspend fun deleteSong(song: Song): Boolean = withContext(Dispatchers.IO) {
        // try to delete from all storages
        val isSongDeletedFromStorage = deleteSongFromStorage(song, getFilesDir())
        if (!isSongDeletedFromStorage) {
            val isSongDeletedFromExternalStorage = deleteSongFromStorage(song, getExternalFilesDir())
            if (!isSongDeletedFromExternalStorage) {
                val rootUri = sharedPreferencesManager.customDownloadRootUri
                if (isStorageCustom(rootUri)) {
                    return@withContext SafFolderHelper(context).deleteFile(
                        rootUri = rootUri!!,
                        fullPath = getDirPathFromSong(song),
                        getFileNameFromSong(song)
                    )
                } else return@withContext false
            }
        }
        return@withContext isSongDeletedFromStorage
    }

    @Throws(Exception::class)
    suspend fun deleteSongFromStorage(song: Song, storage: String): Boolean = withContext(Dispatchers.IO) {
        val relativePath = song.filename
        val fileName = relativePath.substring(relativePath.lastIndexOf("/") + 1)
        val relativeDirectory = relativePath.replace(fileName, "")
        val pathBuilder = // TODO fix double-bang!!
            StringBuffer(storage)
                .append("/")
                .append(SUB_DIR)
                .append("/")
                .append(relativeDirectory)
        val absolutePath = pathBuilder.append("/").append(fileName).toString()
        L(absolutePath)
        val myFile = File(absolutePath)
        if (myFile.exists()) {
            myFile.delete()
            return@withContext true
        }
        return@withContext false
    }

    /**
     * Deletes all downloaded files
     *
     * @throws NullPointerException when context is null
     * @throws Exception when other types of exceptions are thrown
     */
    @Throws(Exception::class)
    override suspend fun deleteAll(): Boolean = withContext(Dispatchers.IO) {
        // both storages must report deletion: the caller keeps the song records
        // when this returns false, so the user can retry
        deleteAllFromStorage(getFilesDir()) && deleteAllFromStorage(getExternalFilesDir())
    }

    @Throws(Exception::class)
    private suspend fun deleteAllFromStorage(storage: String) = withContext(Dispatchers.IO) {
        // TODO: also delete the non-selected storage.
        File(StringBuffer(storage)
            .append("/")
            .append(SUB_DIR)
            .append("/")
            .toString()
        ).deleteRecursively()
    }

    @Throws(Exception::class)
    suspend fun getAllSongsFromStorage(storage: String) = withContext(Dispatchers.IO) {
        val dir = File(
            StringBuffer(storage)
                .append("/")
                .append(SUB_DIR)
                .append("/")
                .toString()
        )

        val mp3Files: List<File> =
            dir.walkTopDown()
                // skip the downloaded podcast episodes in offline_music/{user}/podcasts/
                .onEnter { !(it.name == PODCASTS_DIR && it.parentFile?.parentFile == dir) }
                .filter { it.isFile
                        && !it.extension.equals("png", ignoreCase = true)
                        && !it.extension.equals("jpg", ignoreCase = true)
                        && !it.extension.equals("jpeg", ignoreCase = true)
                        && !it.extension.equals("webp", ignoreCase = true)
                }
                .toList()

        return@withContext mp3Files
    }

    @Throws(Exception::class)
    override suspend fun getAllSongsFromInternalStorages() = withContext(Dispatchers.IO) {
        val mp3FilesExt: List<File> = getAllSongsFromStorage(getExternalFilesDir())
        val mp3Files: List<File> = getAllSongsFromStorage(getFilesDir())

        return@withContext ArrayList<File>().apply {
            addAll(mp3FilesExt)
            addAll(mp3Files)
        }
    }

    private suspend fun getAbsolutePathFile(song: Song): String? =
        getAbsolutePathDir(song = song)?.let { absoluteDirPath ->
            val relativePath = song.filename
            val fileName = relativePath.substring(relativePath.lastIndexOf("/") + 1)
            StringBuffer(absoluteDirPath).append("/").append(fileName).toString()
        }

    private suspend fun getAbsolutePathDir(song: Song): String? =
        musicRepository.getUsername()?.let { owner ->
            val relativePath = song.filename
            val fileName = relativePath.substring(relativePath.lastIndexOf("/") + 1)
            val relativeDirectory = relativePath.replace(fileName, "")

            StringBuffer(getStorage())
                .append("/")
                .append(SUB_DIR)
                .append("/")
                .append(owner)
                .append("/")
                .append(relativeDirectory)
                .toString()
        }

    private fun getFilesDir() = context.filesDir.absolutePath

    private fun getExternalFilesDir() =
        context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)?.absolutePath ?: getFilesDir()


    suspend fun getStorage(): String = if (isDownloadsSdCard()) {
        getExternalFilesDir()
    } else {
        getFilesDir()
    }

    private suspend fun isDownloadsSdCard() = musicRepository.isDownloadsSdCard()
}
