package luci.sixsixsix.powerampache2.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import luci.sixsixsix.powerampache2.domain.models.MediaType
import luci.sixsixsix.powerampache2.domain.usecase.DownloadSongUseCase
import luci.sixsixsix.powerampache2.domain.usecase.podcasts.DownloadEpisodeUseCase
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Regression tests for review issue 2.1: download failures classify as retryable
 * (transient exceptions) or permanent (missing or unplayable media), and worker
 * cancellation is never swallowed. The worker is built through its real constructor
 * with fake use cases, so the result policies are the code under test.
 */
@RunWith(AndroidJUnit4::class)
class SongDownloadWorkerPolicyTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val downloadSongUseCase = mockk<DownloadSongUseCase>()
    private val downloadEpisodeUseCase = mockk<DownloadEpisodeUseCase>()

    @Before
    fun setup() {
        clearAllMocks()
    }

    private fun worker(input: Data): SongDownloadWorker =
        TestListenableWorkerBuilder<SongDownloadWorker>(context)
            .setInputData(input)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    className: String,
                    workerParameters: WorkerParameters
                ): ListenableWorker = SongDownloadWorker(
                    downloadSongUseCase, downloadEpisodeUseCase, appContext, workerParameters
                )
            })
            .build()

    private fun songInput() = workDataOf(SongDownloadWorker.KEY_SONG to "s1")

    private fun episodeInput() = workDataOf(
        SongDownloadWorker.KEY_MEDIA_TYPE to MediaType.PODCAST_EPISODE.name,
        SongDownloadWorker.KEY_SONG to "ep1"
    )

    @Test
    fun transientSongDownloadFailureIsRetryable() = runBlocking {
        coEvery { downloadSongUseCase(any()) } throws IOException("server hiccup")

        val result = worker(songInput()).doWork()

        assertTrue("transient failure must be retryable, was $result",
            result is ListenableWorker.Result.Retry)
    }

    @Test
    fun successfulSongDownloadReportsSuccess() = runBlocking {
        coEvery { downloadSongUseCase(any()) } returns mockk(relaxed = true)

        val result = worker(songInput()).doWork()

        assertTrue("a successful download must report success, was $result",
            result is ListenableWorker.Result.Success)
    }

    @Test
    fun missingSongBecomesPermanentFailure() = runBlocking {
        coEvery { downloadSongUseCase(any()) } returns null

        val result = worker(songInput()).doWork()

        assertTrue("a missing song must fail permanently, was $result",
            result is ListenableWorker.Result.Failure)
    }

    @Test
    fun notPlayableEpisodeBecomesPermanentFailure() = runBlocking {
        coEvery { downloadEpisodeUseCase(any(), any(), any(), any()) } returns null

        val result = worker(episodeInput()).doWork()

        assertTrue("an unplayable episode must fail permanently, was $result",
            result is ListenableWorker.Result.Failure)
    }

    @Test
    fun transientEpisodeDownloadFailureIsRetryable() = runBlocking {
        coEvery { downloadEpisodeUseCase(any(), any(), any(), any()) } throws IOException("no space")

        val result = worker(episodeInput()).doWork()

        assertTrue("transient episode failure must be retryable, was $result",
            result is ListenableWorker.Result.Retry)
    }

    @Test
    fun cancellationIsNeverSwallowed() = runBlocking {
        coEvery { downloadSongUseCase(any()) } throws CancellationException("cancelled")

        try {
            worker(songInput()).doWork()
            fail("a cancelled worker must rethrow CancellationException")
        } catch (expected: CancellationException) {
            // the worker must let cancellation through instead of converting it to a result
        }
    }
}
