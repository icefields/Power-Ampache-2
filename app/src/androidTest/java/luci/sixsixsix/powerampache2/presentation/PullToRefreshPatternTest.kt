package luci.sixsixsix.powerampache2.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pins the semantics of the accompanist -> material3 pull-to-refresh migration.
 * material3 1.5 has no enabled flag on PullToRefreshBox and no public indicator
 * composable, so screens with a swipe toggle (ArtistsScreen, ResultsListView)
 * share their content and skip the pull wrapper when disabled. A pull gesture
 * must fire onRefresh only through the wrapper, and the shared content must
 * render in both branches.
 *
 * Test rules: an activity can host only ONE setContent call, and a pull is a
 * slow controlled drag - a fast swipe is interpreted as a list fling and never
 * reaches the pull-to-refresh nested scroll connection.
 */
@RunWith(AndroidJUnit4::class)
class PullToRefreshPatternTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun BoxScope.sharedContent(tag: String) {
        LazyColumn(modifier = Modifier.fillMaxSize().testTag(tag)) {
            items(80) { i ->
                Text("row $i", modifier = Modifier.fillMaxWidth().height(48.dp))
            }
        }
    }

    @Test
    fun sanityCheckPlainComposeContentRenders() {
        // discriminating experiment: if THIS fails too, the host activity never
        // launches (environment/runner problem - logcat required). If it passes,
        // the failure is specific to the PullToRefreshBox content below.
        composeRule.setContent {
            Text("sanity", modifier = Modifier.testTag("sanity"))
        }
        composeRule.onNodeWithTag("sanity").assertExists()
    }

    @Test
    fun pullGestureFiresOnRefreshThroughTheWrapper() {
        var refreshes = 0
        composeRule.setContent {
            PullToRefreshBox(
                isRefreshing = false,
                onRefresh = { refreshes++ }
            ) {
                sharedContent(tag = "list")
            }
        }

        // slow deliberate pull from the top row: fast swipes become flings
        // and are consumed by the list instead of pulling the wrapper
        composeRule.onNode(hasText("row 0"))
            .performTouchInput {
                down(center)
                // material3 halves the pulled distance before comparing to the 80dp
                // threshold (getAdjustedDistancePulled = distancePulled * 0.5), so the
                // pull must cover ~160dp: 1200px clears every phone density up to 3.75x
                repeat(60) { moveBy(delta = Offset(0f, 20f), delayMillis = 16) }
                up()
            }
        composeRule.waitForIdle()

        assertTrue("a slow pull at the top of the list must fire onRefresh", refreshes >= 1)
    }

    @Test
    fun sharedContentRendersInBothBranches() {
        // one setContent only: both branches render side by side, each half
        // of the screen, to prove the shared composable hosts in either shape
        composeRule.setContent {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("branchEnabled")
                ) {
                    PullToRefreshBox(isRefreshing = false, onRefresh = { }) {
                        sharedContent(tag = "listEnabled")
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("branchDisabled")
                ) {
                    sharedContent(tag = "listDisabled")
                }
            }
        }

        composeRule.onNodeWithTag("branchEnabled").assertExists()
        composeRule.onNodeWithTag("branchDisabled").assertExists()
        composeRule.onNodeWithTag("listEnabled").assertExists()
        composeRule.onNodeWithTag("listDisabled").assertExists()
    }
}
