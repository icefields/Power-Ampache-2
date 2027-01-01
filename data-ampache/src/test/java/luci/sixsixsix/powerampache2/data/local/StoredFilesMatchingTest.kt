package luci.sixsixsix.powerampache2.data.local

import luci.sixsixsix.powerampache2.data.local.entities.SongFilenameRow
import luci.sixsixsix.powerampache2.domain.models.StoredSongFile
import org.junit.Assert.assertEquals
import org.junit.Test

class StoredFilesMatchingTest {
    private fun file(path: String, uri: String = "content://card/$path") = StoredSongFile(relativePath = path, uri = uri)
    private fun song(id: String, filename: String) = SongFilenameRow(mediaId = id, filename = filename)

    @Test
    fun aFileIsMatchedByTheExactNameOfTheSong() {
        val matches = matchStoredFiles(
            files = listOf(file("Rock/01.mp3"), file("Jazz/02.mp3")),
            songFilenames = listOf(song("s2", "Jazz/02.mp3"), song("s1", "Rock/01.mp3")),
            alreadyDownloaded = emptySet()
        )
        assertEquals(listOf("s1" to "Rock/01.mp3", "s2" to "Jazz/02.mp3"), matches.map { it.mediaId to it.file.relativePath })
        assertEquals("content://card/Rock/01.mp3", matches.first().file.uri)
    }

    @Test
    fun aPartOfTheNameIsNotEnough() {
        val matches = matchStoredFiles(
            files = listOf(file("Rock/01.mp3")),
            songFilenames = listOf(song("s1", "Rock/Album/01.mp3"), song("s2", "01.mp3")),
            alreadyDownloaded = emptySet()
        )
        assertEquals(0, matches.size)
    }

    @Test
    fun theCaseOfNamesAndTheSlashesAtTheEndsAreIgnored() {
        assertEquals("rock/01.mp3", fileKey("/Rock/01.mp3"))
        assertEquals("rock/01.mp3", fileKey("Rock\\01.mp3"))
        assertEquals("rock/01.mp3", fileKey(" rock/01.mp3 "))
        assertEquals("", fileKey("/"))
        assertEquals("", fileKey(""))
        val matches = matchStoredFiles(listOf(file("/ROCK/01.mp3")), listOf(song("s1", "rock/01.mp3")), emptySet())
        assertEquals(1, matches.size)
    }

    @Test
    fun aSongAlreadyDownloadedIsNotMatchedAgain() {
        val matches = matchStoredFiles(
            files = listOf(file("Rock/01.mp3"), file("Jazz/02.mp3")),
            songFilenames = listOf(song("S1", "Rock/01.mp3"), song("s2", "Jazz/02.mp3")),
            alreadyDownloaded = setOf("s1")
        )
        assertEquals(listOf("s2"), matches.map { it.mediaId })
    }

    @Test
    fun aFileWithoutASongIsLeftAlone() {
        val matches = matchStoredFiles(listOf(file("Rock/01.mp3")), listOf(song("s1", "Other/05.ogg")), emptySet())
        assertEquals(0, matches.size)
    }

    @Test
    fun aSecondFileWithTheSamePathIsACopyAndIsLeftAlone() {
        val matches = matchStoredFiles(
            files = listOf(file("Rock/01.mp3", "content://one"), file("Rock/01.mp3", "content://two")),
            songFilenames = listOf(song("s1", "Rock/01.mp3"), song("s2", "Rock/01.mp3")),
            alreadyDownloaded = emptySet()
        )
        assertEquals(listOf("content://one"), matches.map { it.file.uri })
        assertEquals(listOf("s1"), matches.map { it.mediaId })
    }

    @Test
    fun twoSongsWithTheSameFileAreMatchedWithOneFileOnly() {
        val matches = matchStoredFiles(listOf(file("Rock/01.mp3")), listOf(song("s1", "Rock/01.mp3"), song("s2", "Rock/01.mp3")), emptySet())
        assertEquals(listOf("s1"), matches.map { it.mediaId })
    }

    @Test
    fun aSongWithoutAFileOnTheServerNamesNothing() {
        val matches = matchStoredFiles(listOf(file("Rock/01.mp3"), file("Rock/ .mp3")), listOf(song("s1", ""), song("s2", "/")), emptySet())
        assertEquals(0, matches.size)
    }

    @Test
    fun nothingIsMatchedWithoutFilesOrWithoutSongs() {
        assertEquals(0, matchStoredFiles(listOf(), listOf(song("s1", "a.mp3")), emptySet()).size)
        assertEquals(0, matchStoredFiles(listOf(file("a.mp3")), listOf(), emptySet()).size)
    }

    @Test
    fun theNumberOfFilesWithASongCountsTheDownloadedOnes() {
        val songs = listOf(song("s1", "Rock/01.mp3"), song("s2", "Jazz/02.mp3"), song("s3", "Other/03.mp3"))
        val files = listOf(file("Rock/01.mp3"), file("Jazz/02.mp3"), file("Unknown/09.mp3"))
        assertEquals(2, filesWithSong(files, songs))
        assertEquals(0, filesWithSong(listOf(file("a.mp3")), songs))
        assertEquals(0, filesWithSong(files, listOf()))
        // a file that is in the cache twice is counted once
        assertEquals(1, filesWithSong(listOf(file("Rock/01.mp3")), listOf(song("s1", "Rock/01.mp3"), song("s9", "rock/01.mp3"))))
    }

    @Test
    fun thePathOfAFileUnderTheChosenFolderHasNoLeadingSlash() {
        // a file directly under the chosen folder: its path is its name
        assertEquals("01.mp3", customLocationPath("", "01.mp3"))
        // a file in the folders of its song
        assertEquals("Rock/Album/01.mp3", customLocationPath("Rock/Album", "01.mp3"))
        assertEquals("Rock/01.mp3", customLocationPath(customLocationPath("", "Rock"), "01.mp3"))
    }
}
