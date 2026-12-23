package luci.sixsixsix.powerampache2.domain.usecase.settings

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.domain.AlbumsRepository
import luci.sixsixsix.powerampache2.domain.ArtistsRepository
import luci.sixsixsix.powerampache2.domain.PlaylistsRepository
import luci.sixsixsix.powerampache2.domain.SongsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncUseCasesTest {
    private val songsRepository = mockk<SongsRepository>()
    private val artistsRepository = mockk<ArtistsRepository>(relaxed = true)
    private val albumsRepository = mockk<AlbumsRepository>(relaxed = true)
    private val playlistsRepository = mockk<PlaylistsRepository>(relaxed = true)

    @Test
    fun theWholeLibraryIsReadAndTheNumberOfSongsReturned() = runTest {
        coEvery { songsRepository.syncLibrary() } returns 6200
        assertEquals(6200, SyncLibraryUseCase(songsRepository, artistsRepository, albumsRepository, playlistsRepository)())
        coVerify(exactly = 1) { songsRepository.syncLibrary() }
        coVerify(exactly = 1) { artistsRepository.syncArtists() }
        coVerify(exactly = 1) { albumsRepository.syncAlbums() }
        coVerify(exactly = 1) { playlistsRepository.syncPlaylists() }
        coVerify(exactly = 0) { songsRepository.syncDownloadedSongs() }
    }

    @Test
    fun theFilesAreAddedAndTheirCountReturned() = runTest {
        coEvery { songsRepository.syncDownloadedSongs() } returns 12
        assertEquals(12, SyncDownloadedSongsUseCase(songsRepository)())
        coVerify(exactly = 1) { songsRepository.syncDownloadedSongs() }
        coVerify(exactly = 0) { songsRepository.syncLibrary() }
        coVerify(exactly = 0) { artistsRepository.syncArtists() }
    }

    @Test
    fun anEmptySyncReturnsZero() = runTest {
        coEvery { songsRepository.syncLibrary() } returns 0
        coEvery { songsRepository.syncDownloadedSongs() } returns 0
        assertEquals(0, SyncLibraryUseCase(songsRepository, artistsRepository, albumsRepository, playlistsRepository)())
        assertEquals(0, SyncDownloadedSongsUseCase(songsRepository)())
    }

    @Test
    fun aFailureOfTheSongsStopsTheWholeLibraryBeforeTheOtherParts() = runTest {
        coEvery { songsRepository.syncLibrary() } throws IllegalStateException("refused")
        val failed = runCatching { SyncLibraryUseCase(songsRepository, artistsRepository, albumsRepository, playlistsRepository)() }
        assertTrue(failed.isFailure)
        coVerify(exactly = 0) { artistsRepository.syncArtists() }
        coVerify(exactly = 0) { playlistsRepository.syncPlaylists() }
    }

    @Test
    fun aFailureOfThePlaylistsIsPassedOn() = runTest {
        coEvery { songsRepository.syncLibrary() } returns 5
        coEvery { playlistsRepository.syncPlaylists() } throws IllegalStateException("refused")
        val failed = runCatching { SyncLibraryUseCase(songsRepository, artistsRepository, albumsRepository, playlistsRepository)() }
        assertTrue(failed.isFailure)
        // the parts before were read all the same
        coVerify(exactly = 1) { albumsRepository.syncAlbums() }
    }
}
