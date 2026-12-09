package luci.sixsixsix.powerampache2.presentation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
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
 */
@RunWith(AndroidJUnit4::class)
class PullToRefreshPatternTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Composable
    private fun BoxScope.sharedContent() {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(80) { i ->
                Text("row $i", modifier = Modifier.fillMaxWidth().height(48.dp))
            }
        }
    }

    @Test
    fun pullGestureFiresOnRefreshThroughTheWrapper() {
        var refreshes = 0
        composeRule.setContent {
            PullToRefreshBox(
                isRefreshing = false,
                onRefresh = { refreshes++ }
            ) {
                sharedContent()
            }
        }
        composeRule.onNode(hasText("row 10"))
            .performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        assertTrue("a swipe down at the top of the list must fire onRefresh", refreshes >= 1)
    }

    @Test
    fun sharedContentRendersInBothBranches() {
        // enabled branch: the wrapper renders the shared content
        composeRule.setContent {
            PullToRefreshBox(isRefreshing = false, onRefresh = { }) {
                sharedContent()
            }
        }
        composeRule.onNode(hasText("row 10")).assertExists()

        // disabled branch: the plain box renders the same content, with no pull wiring
        composeRule.setContent {
            Box {
                sharedContent()
            }
        }
        composeRule.onNode(hasText("row 10")).assertExists()
    }
}
