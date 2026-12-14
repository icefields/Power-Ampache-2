/*
 * Copyright (C) 2024  Antonio Tari
 *
 * This file is a part of Power Ampache 2
 * Ampache Android client application
 * @author Antonio Tari
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package luci.sixsixsix.powerampache2.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineFeedTest {

    private fun activity(id: String, date: Long) = TimelineActivity(
        id = id, date = date, action = "play", objectType = "song", objectId = id, user = TimelineUser("u", "u")
    )

    @Test
    fun mergesAreNewestFirst() {
        val merged = TimelineFeed.merge(
            listOf(
                listOf(activity("1", 900), activity("2", 500)),
                listOf(activity("3", 800), activity("4", 1000))
            )
        )
        assertEquals(listOf("4", "1", "3", "2"), merged.map { it.id })
    }

    @Test
    fun anActivityThatTwoFeedsContainStaysOnce() {
        val merged = TimelineFeed.merge(
            listOf(
                listOf(activity("1", 900), activity("2", 500)),
                listOf(activity("2", 500), activity("5", 400))
            )
        )
        assertEquals(listOf("1", "2", "5"), merged.map { it.id })
    }

    @Test
    fun entriesOfTheSameDateKeepAStableOrder() {
        val merged = TimelineFeed.merge(listOf(listOf(activity("b", 100), activity("a", 100), activity("c", 100))))
        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
    }

    @Test
    fun theDateToAskOlderEntriesFromIsTheOldestLoadedOne() {
        assertEquals(400L, TimelineFeed.sinceOf(listOf(activity("1", 900), activity("2", 400))))
    }

    @Test
    fun thereIsNoDateToAskFromWhenNothingIsLoaded() {
        assertNull(TimelineFeed.sinceOf(emptyList()))
        assertNull(TimelineFeed.sinceOf(listOf(activity("1", -1))))
    }

    @Test
    fun objectsAreGivenToTheirOwnEntriesOnly() {
        val wall = listOf(activity("1", 900), activity("2", 500))
        val named = TimelineFeed.withObjects(wall, mapOf("2" to TimelineObject("Song B", "Artist", "art")))
        assertEquals("", named[0].objectTitle)
        assertEquals("Song B", named[1].objectTitle)
        assertEquals("Artist", named[1].objectSubtitle)
        assertEquals("art", named[1].imageUrl)
    }
}
