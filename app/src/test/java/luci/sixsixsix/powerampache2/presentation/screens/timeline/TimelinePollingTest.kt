package luci.sixsixsix.powerampache2.presentation.screens.timeline

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelinePollingTest {
    @Test
    fun aWallThatWasNeverLoadedIsLoadedWhenThePageIsShown() {
        assertTrue(shouldRefreshOnOpen(lastLoadAtMillis = 0L, nowMillis = 1L))
        assertTrue(shouldRefreshOnOpen(lastLoadAtMillis = 0L, nowMillis = 5_000_000L))
    }

    @Test
    fun aWallLoadedLessThanAMinuteAgoIsKept() {
        val loaded = 1_000_000L
        assertFalse(shouldRefreshOnOpen(loaded, loaded))
        assertFalse(shouldRefreshOnOpen(loaded, loaded + 1L))
        assertFalse(shouldRefreshOnOpen(loaded, loaded + ON_OPEN_REFRESH_MIN_AGE_MILLIS - 1L))
    }

    @Test
    fun aWallLoadedAMinuteAgoOrMoreIsLoadedAgain() {
        val loaded = 1_000_000L
        assertTrue(shouldRefreshOnOpen(loaded, loaded + ON_OPEN_REFRESH_MIN_AGE_MILLIS))
        assertTrue(shouldRefreshOnOpen(loaded, loaded + ON_OPEN_REFRESH_MIN_AGE_MILLIS + 1L))
        assertTrue(shouldRefreshOnOpen(loaded, loaded + 3_600_000L))
    }

    @Test
    fun aWallIsKeptForOneMinuteByDefault() {
        assertEquals(60_000L, ON_OPEN_REFRESH_MIN_AGE_MILLIS)
    }

    /** the values the application has no default for */
    private fun config(intervalSecs: Int, enabled: Boolean = intervalSecs > 0, pageSize: Int = TIMELINE_PAGE_SIZE) = Pa2Config(
        queueResetOnNewSession = true,
        dogmazicDemoUser = "demo",
        forceLoginDialogsOnAllVersions = false,
        enableTokenLogin = true,
        dogmazicDemoToken = "token",
        dogmazicDemoUrl = "https://demo.example.com",
        playlistsUserFetch = true,
        smartlistsUserFetch = true,
        playlistsAdminFetch = false,
        smartlistsAdminFetch = false,
        playlistsServerAllFetch = false,
        useIncrementalLimitForAlbums = false,
        timelinePollingIntervalSecs = intervalSecs,
        timelinePollingEnabled = enabled,
        timelinePageSize = pageSize
    )

    @Test
    fun theIntervalOfTheConfigurationIsUsedWhenThePollingIsOn() {
        assertEquals(60, pollingIntervalSecsOf(config(intervalSecs = 60)))
        assertEquals(45, pollingIntervalSecsOf(config(intervalSecs = 45)))
        assertEquals(1, pollingIntervalSecsOf(config(intervalSecs = 1)))
    }

    @Test
    fun aSwitchedOffPollingPollsAtNoInterval() {
        assertEquals(0, pollingIntervalSecsOf(config(intervalSecs = 60, enabled = false)))
        assertEquals(0, pollingIntervalSecsOf(config(intervalSecs = 300, enabled = false)))
    }

    @Test
    fun anIntervalOfZeroOrLessIsNotPolledEvenIfTheSwitchIsOn() {
        assertEquals(0, pollingIntervalSecsOf(config(intervalSecs = 0, enabled = true)))
        assertEquals(0, pollingIntervalSecsOf(config(intervalSecs = -5, enabled = true)))
    }

    @Test
    fun aPageOfTheTimelineHasTheSizeOfTheConfiguration() {
        assertEquals(50, timelinePageSizeOf(config(intervalSecs = 60)))
        assertEquals(25, timelinePageSizeOf(config(intervalSecs = 60, pageSize = 25)))
        assertEquals(100, timelinePageSizeOf(config(intervalSecs = 60, pageSize = 100)))
        assertEquals(TIMELINE_PAGE_SIZE, timelinePageSizeOf(config(intervalSecs = 60)))
    }

    @Test
    fun aPageSizeOfZeroOrLessFallsBackOnTheValueOfTheApplication() {
        assertEquals(TIMELINE_PAGE_SIZE, timelinePageSizeOf(config(intervalSecs = 60, pageSize = 0)))
        assertEquals(TIMELINE_PAGE_SIZE, timelinePageSizeOf(config(intervalSecs = 60, pageSize = -20)))
    }

    @Test
    fun anotherMinimumAgeCanBeGiven() {
        val loaded = 10_000L
        assertFalse(shouldRefreshOnOpen(loaded, loaded + 4_999L, minAgeMillis = 5_000L))
        assertTrue(shouldRefreshOnOpen(loaded, loaded + 5_000L, minAgeMillis = 5_000L))
    }

    @Test
    fun aClockThatWentBackwardsKeepsTheWall() {
        assertFalse(shouldRefreshOnOpen(lastLoadAtMillis = 10_000L, nowMillis = 9_000L))
    }

    @Test
    fun thePollingWaitsAWholeIntervalBeforeTheFirstCall() = runTest {
        var polls = 0
        val polling = launch { pollEvery(60_000L) { polls++ } }
        advanceTimeBy(59_999L)
        runCurrent()
        assertEquals(0, polls)
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(1, polls)
        polling.cancel()
    }

    @Test
    fun thePollingCallsAgainAfterEveryInterval() = runTest {
        var polls = 0
        val polling = launch { pollEvery(1_000L) { polls++ } }
        advanceTimeBy(3_500L)
        runCurrent()
        assertEquals(3, polls)
        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(5, polls)
        polling.cancel()
    }

    @Test
    fun thePollingStopsWhenThePageLeaves() = runTest {
        var polls = 0
        val polling: Job = launch { pollEvery(1_000L) { polls++ } }
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1, polls)
        polling.cancel()
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, polls)
    }

    @Test
    fun thePollingRefusesAnIntervalOfZeroOrLess() = runTest {
        val zero = runCatching { pollEvery(0L) {} }
        val negative = runCatching { pollEvery(-1L) {} }
        assertTrue(zero.exceptionOrNull() is IllegalArgumentException)
        assertTrue(negative.exceptionOrNull() is IllegalArgumentException)
    }
}
