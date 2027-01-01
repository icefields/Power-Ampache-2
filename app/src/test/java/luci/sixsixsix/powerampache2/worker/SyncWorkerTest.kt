package luci.sixsixsix.powerampache2.worker

import androidx.work.WorkInfo
import io.mockk.every
import io.mockk.mockk
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.domain.models.SyncMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncWorkerTest {
    private fun workInfo(state: WorkInfo.State): WorkInfo = mockk {
        every { this@mockk.state } returns state
    }

    @Test
    fun theSpinnerShowsWhileTheJobRunsOrWaitsForTheNetwork() {
        assertTrue(isSyncRunning(listOf(workInfo(WorkInfo.State.RUNNING))))
        assertTrue(isSyncRunning(listOf(workInfo(WorkInfo.State.ENQUEUED))))
        assertFalse(isSyncRunning(listOf(workInfo(WorkInfo.State.SUCCEEDED))))
        assertFalse(isSyncRunning(listOf(workInfo(WorkInfo.State.FAILED))))
        assertFalse(isSyncRunning(listOf(workInfo(WorkInfo.State.CANCELLED))))
        assertFalse(isSyncRunning(listOf()))
    }

    @Test
    fun anOlderFinishedRunDoesNotHideTheOneThatRuns() {
        assertTrue(isSyncRunning(listOf(workInfo(WorkInfo.State.SUCCEEDED), workInfo(WorkInfo.State.RUNNING))))
    }

    @Test
    fun eachSynchronisationHasItsOwnWorkAndItsOwnMessage() {
        assertEquals("sync_library", SyncWorker.workName(SyncMode.LIBRARY))
        assertEquals("sync_downloads", SyncWorker.workName(SyncMode.DOWNLOADS))
        assertEquals(R.string.settings_sync_downloads_done, syncDoneMessage(SyncMode.DOWNLOADS))
        assertEquals(R.string.settings_sync_library_done, syncDoneMessage(SyncMode.LIBRARY))
    }
}
