package luci.sixsixsix.powerampache2.presentation.screens.timeline

import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TimelineEventTest {
    private val entry = TimelineActivity(
        id = "1", date = 900, action = "play", objectType = "song", objectId = "1",
        user = TimelineUser("u", "user"), objectTitle = "Known"
    )

    @Test
    fun theEventsThatCarryNothingAreTheSameObjectEveryTime() {
        assertSame(TimelineEvent.Refresh, TimelineEvent.Refresh)
        assertSame(TimelineEvent.PageShown, TimelineEvent.PageShown)
        assertSame(TimelineEvent.Poll, TimelineEvent.Poll)
        assertSame(TimelineEvent.LoadMore, TimelineEvent.LoadMore)
        assertSame(TimelineEvent.ToggleFollow, TimelineEvent.ToggleFollow)
        assertSame(TimelineEvent.LoadUsers, TimelineEvent.LoadUsers)
        assertSame(TimelineEvent.LoadMoreUsers, TimelineEvent.LoadMoreUsers)
    }

    @Test
    fun everyEventIsADifferentEvent() {
        val events = listOf(
            TimelineEvent.Refresh, TimelineEvent.PageShown, TimelineEvent.Poll, TimelineEvent.LoadMore,
            TimelineEvent.ToggleFollow, TimelineEvent.LoadUsers, TimelineEvent.LoadMoreUsers,
            TimelineEvent.LoadPicture("7", "ann"), TimelineEvent.CompleteObject(entry), TimelineEvent.ToggleFollowFor("ann")
        )
        assertEquals(events.size, events.distinct().size)
        assertNotEquals(TimelineEvent.Poll, TimelineEvent.Refresh)
        assertNotEquals(TimelineEvent.PageShown, TimelineEvent.Refresh)
    }

    @Test
    fun anEventThatAsksForAPictureKeepsTheIdAndTheNameOfTheUser() {
        val event = TimelineEvent.LoadPicture(userId = "7", username = "ann")
        assertEquals("7", event.userId)
        assertEquals("ann", event.username)
        assertEquals(event, TimelineEvent.LoadPicture("7", "ann"))
        assertNotEquals(event, TimelineEvent.LoadPicture("8", "ann"))
        assertNotEquals(event, TimelineEvent.LoadPicture("7", "bo"))
    }

    @Test
    fun anEventThatCompletesAnObjectKeepsTheEntry() {
        val event = TimelineEvent.CompleteObject(entry)
        assertSame(entry, event.activity)
        assertEquals("1", event.activity.objectId)
        assertEquals(TimelineAction.fromRaw("play"), TimelineAction.fromRaw(event.activity.action))
        assertEquals(event, TimelineEvent.CompleteObject(entry))
    }

    @Test
    fun anEventThatFollowsAUserKeepsTheName() {
        val event = TimelineEvent.ToggleFollowFor("ann")
        assertEquals("ann", event.username)
        assertEquals(event, TimelineEvent.ToggleFollowFor("ann"))
        assertNotEquals(event, TimelineEvent.ToggleFollowFor("bo"))
    }
}
