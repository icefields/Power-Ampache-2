package luci.sixsixsix.powerampache2

import luci.sixsixsix.powerampache2.domain.models.EpisodePosition
import luci.sixsixsix.powerampache2.presentation.screens.main.screens.components.MainContentMenuItem
import luci.sixsixsix.powerampache2.presentation.screens.main.screens.components.drawerItemsFor
import luci.sixsixsix.powerampache2.presentation.screens_detail.podcast_detail.episodeProgressFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerItemsTest {
    @Test
    fun podcastsHiddenWithoutPodcasts() {
        assertFalse(drawerItemsFor(0).contains(MainContentMenuItem.Podcasts))
    }

    @Test
    fun podcastsShownAfterOffline() {
        val items = drawerItemsFor(4)
        assertTrue(items.contains(MainContentMenuItem.Podcasts))
        assertEquals(items.indexOf(MainContentMenuItem.Timeline) + 1, items.indexOf(MainContentMenuItem.Podcasts))
    }

    @Test
    fun podcastsIdRoundTrips() {
        assertEquals(MainContentMenuItem.Podcasts, MainContentMenuItem.toMainContentMenuItem("podcasts"))
    }

    @Test
    fun progressFraction() {
        assertEquals(0f, episodeProgressFraction(null, 3000), 0.0001f)
        assertEquals(0.5f, episodeProgressFraction(EpisodePosition("1", 1_000_000L, 2_000_000L), 3000), 0.0001f)
        // unknown stored duration, fall back to the episode length
        assertEquals(0.5f, episodeProgressFraction(EpisodePosition("1", 50_000L, 0L), 100), 0.0001f)
        assertEquals(0f, episodeProgressFraction(EpisodePosition("1", 50_000L, 0L), 0), 0.0001f)
    }

    @Test
    fun offlineSongsSitBelowGenresAndAbovePlugins() {
        val items = drawerItemsFor(0)
        assertEquals(items.indexOf(MainContentMenuItem.Genres) + 1, items.indexOf(MainContentMenuItem.Offline))
        assertEquals(items.indexOf(MainContentMenuItem.Offline) + 1, items.indexOf(MainContentMenuItem.Plugins))
        // the podcasts entry stays right below the timeline, where it was
        val withPodcasts = drawerItemsFor(3)
        assertEquals(withPodcasts.indexOf(MainContentMenuItem.Timeline) + 1, withPodcasts.indexOf(MainContentMenuItem.Podcasts))
        // a server without the timeline keeps the entry below the library, not at the top of the menu
        val withoutTimeline = drawerItemsFor(3, showTimeline = false)
        assertEquals(withoutTimeline.indexOf(MainContentMenuItem.Library) + 1, withoutTimeline.indexOf(MainContentMenuItem.Podcasts))
    }

    @Test
    fun theStationsFollowTheCountOfTheServerWhenTheEntryIsNotForced() {
        assertFalse(drawerItemsFor(0, liveStreamCount = 0).contains(MainContentMenuItem.LiveStreams))
        assertFalse(drawerItemsFor(0, liveStreamCount = 0, forceRadioMenuVisibility = false).contains(MainContentMenuItem.LiveStreams))
        assertTrue(drawerItemsFor(0, liveStreamCount = 1).contains(MainContentMenuItem.LiveStreams))
        assertTrue(drawerItemsFor(0, liveStreamCount = 2, forceRadioMenuVisibility = false).contains(MainContentMenuItem.LiveStreams))
    }

    @Test
    fun aForcedEntryShowsTheStationsEvenWhenTheServerCountsNone() {
        val items = drawerItemsFor(0, liveStreamCount = 0, forceRadioMenuVisibility = true)
        assertTrue(items.contains(MainContentMenuItem.LiveStreams))
        // without podcasts and with a count of zero, the entry takes the place the podcasts would have
        assertEquals(items.indexOf(MainContentMenuItem.Timeline) + 1, items.indexOf(MainContentMenuItem.LiveStreams))
        val withoutTimeline = drawerItemsFor(0, showTimeline = false, forceRadioMenuVisibility = true)
        assertEquals(withoutTimeline.indexOf(MainContentMenuItem.Library) + 1, withoutTimeline.indexOf(MainContentMenuItem.LiveStreams))
    }

    @Test
    fun aForcedEntryIsStillHiddenInOfflineMode() {
        val items = drawerItemsFor(0, liveStreamCount = 0, forceRadioMenuVisibility = true, isOffline = true)
        assertFalse(items.contains(MainContentMenuItem.LiveStreams))
        // a server that counts stations is hidden in offline mode all the same
        assertFalse(drawerItemsFor(0, liveStreamCount = 2, isOffline = true).contains(MainContentMenuItem.LiveStreams))
        assertFalse(drawerItemsFor(0, liveStreamCount = 0, showTimeline = false).contains(MainContentMenuItem.Timeline))
    }

    @Test
    fun liveStreamsSitRightAfterThePodcasts() {
        val items = drawerItemsFor(4, liveStreamCount = 2)
        assertEquals(items.indexOf(MainContentMenuItem.Podcasts) + 1, items.indexOf(MainContentMenuItem.LiveStreams))
    }

    @Test
    fun liveStreamsTakeThePlaceOfThePodcastsWhenThereAreNone() {
        val items = drawerItemsFor(0, liveStreamCount = 1)
        assertEquals(items.indexOf(MainContentMenuItem.Timeline) + 1, items.indexOf(MainContentMenuItem.LiveStreams))
        val withoutTimeline = drawerItemsFor(0, showTimeline = false, liveStreamCount = 1)
        assertEquals(withoutTimeline.indexOf(MainContentMenuItem.Library) + 1, withoutTimeline.indexOf(MainContentMenuItem.LiveStreams))
    }

    @Test
    fun liveStreamsIdRoundTrips() {
        assertEquals(MainContentMenuItem.LiveStreams, MainContentMenuItem.toMainContentMenuItem("live_streams"))
    }

    @Test
    fun timelineAndStationsAreHiddenInOfflineMode() {
        val items = drawerItemsFor(4, showTimeline = false, liveStreamCount = 2, isOffline = true)
        assertFalse(items.contains(MainContentMenuItem.Timeline))
        assertFalse(items.contains(MainContentMenuItem.LiveStreams))
        assertTrue(items.contains(MainContentMenuItem.Podcasts))
    }

    @Test
    fun onlineModeKeepsTheTimelineAndTheStations() {
        val items = drawerItemsFor(4, liveStreamCount = 2)
        assertTrue(items.contains(MainContentMenuItem.Timeline))
        assertTrue(items.contains(MainContentMenuItem.LiveStreams))
    }
}
