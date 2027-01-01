package luci.sixsixsix.powerampache2.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import luci.sixsixsix.powerampache2.presentation.screens_detail.song_detail.components.SongAlbumCoverArt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The album art of the player changes the song on a swipe (issue #582). The page reached must
 * survive the turn of the screen together with the number it is compared with: before the
 * change the number started again from the middle, and the first look after the turn read the
 * page kept by the strip as a new swipe.
 */
@RunWith(AndroidJUnit4::class)
class SongAlbumCoverArtTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val restoration = StateRestorationTester(composeRule)

    /** the art alone, with the two actions counted */
    private fun showArt(onSwipeLeft: () -> Unit, onSwipeRight: () -> Unit) = restoration.setContent {
        // the swipe is sent to the whole window: the art must cover it, or the finger starts outside the strip
        Box(modifier = Modifier.fillMaxSize()) {
            SongAlbumCoverArt(
                modifier = Modifier.fillMaxSize(),
                artUrl = null,
                contentDescription = "album art",
                onSwipeLeft = onSwipeLeft,
                onSwipeRight = onSwipeRight
            )
        }
    }

    @Test
    fun withoutAGestureNoSongIsChanged() {
        var next = 0
        var previous = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { previous++ })
        composeRule.waitForIdle()
        assertEquals(0, next)
        assertEquals(0, previous)
    }

    @Test
    fun aSwipeToTheLeftPlaysTheNextSong() {
        var next = 0
        var previous = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { previous++ })
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(1, next)
        assertEquals(0, previous)
    }

    @Test
    fun aSwipeToTheRightPlaysThePreviousSong() {
        var next = 0
        var previous = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { previous++ })
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertEquals(0, next)
        assertEquals(1, previous)
    }

    @Test
    fun turningTheScreenAfterASwipeChangesNoSong() {
        var next = 0
        var previous = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { previous++ })
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(1, next)
        // the screen is rebuilt, as on a turn of the phone
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals("no second skip after the turn", 1, next)
        assertEquals(0, previous)
    }

    @Test
    fun turningTheScreenAfterASwipeBackChangesNoSong() {
        var next = 0
        var previous = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { previous++ })
        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertEquals(1, previous)
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals("no second step back after the turn", 1, previous)
        assertEquals(0, next)
    }

    @Test
    fun afterTheTurnASwipeStillChangesTheSong() {
        var next = 0
        showArt(onSwipeLeft = { next++ }, onSwipeRight = { })
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals(1, next)
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(2, next)
    }
}
