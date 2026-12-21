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
package luci.sixsixsix.powerampache2.data.remote.datasource

import com.google.gson.Gson
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.ErrorDto
import luci.sixsixsix.powerampache2.data.remote.dto.FollowResponse
import luci.sixsixsix.powerampache2.data.remote.dto.SuccessResponse
import luci.sixsixsix.powerampache2.data.remote.dto.TimelineActivityDto
import luci.sixsixsix.powerampache2.data.remote.dto.TimelineResponse
import luci.sixsixsix.powerampache2.data.remote.dto.UserSummaryDto
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TimelineRemoteDataSourceImplTest {

    private val api = mockk<MainNetwork>()
    private val dataSource = TimelineRemoteDataSourceImpl(api)
    private val gson = Gson()

    private fun feed() = TimelineResponse(
        activity = listOf(
            TimelineActivityDto(id = "1", date = "100", objectType = "song", objectId = "9", action = "play", user = UserSummaryDto("2", "bob"))
        )
    )

    private fun refused() = mockk<TimelineResponse> {
        every { error } returns ErrorDto("timeline", "401", "Session Expired", "account")
    }

    @Test
    fun sendsTheUserNameToBothNameParametersAndMapsTheFeed() = runTest {
        coEvery { api.getTimeline("token1", "me", "me", 50, 0) } returns feed()

        val activities = dataSource.getTimeline("token1", "me", 50, 0L)

        assertEquals(listOf("1"), activities.map { it.id })
        coVerify(exactly = 1) { api.getTimeline("token1", "me", "me", 50, 0) }
    }

    @Test
    fun aDateTooLargeForTheServerIsCapped() = runTest {
        coEvery { api.getTimeline("token1", "me", "me", 50, Int.MAX_VALUE) } returns feed()
        dataSource.getTimeline("token1", "me", 50, Long.MAX_VALUE)
        coVerify(exactly = 1) { api.getTimeline("token1", "me", "me", 50, Int.MAX_VALUE) }
    }

    @Test
    fun aRefusedAnswerThrows() = runTest {
        coEvery { api.getTimeline("token1", "me", "me", 50, 0) } returns refused()
        try {
            dataSource.getTimeline("token1", "me", 50, 0L)
            fail("a refused answer must throw")
        } catch (e: MusicException) {
            assertEquals("Session Expired", e.musicError.errorMessage)
        }
    }

    @Test
    fun readsTheFeedOfTheFollowedUsers() = runTest {
        coEvery { api.getFriendsTimeline("token1", 50, 0) } returns feed()
        assertEquals("1", dataSource.getFriendsTimeline("token1", 50, 0L).first().id)
    }

    @Test
    fun readsAPageOfTheUsersOfTheServer() = runTest {
        coEvery { api.getUsers("token1", 60, 50) } returns FollowResponse(users = listOf(UserSummaryDto("7", "cy")))
        assertEquals(listOf("cy"), dataSource.getUsers("token1", 60, 50).map { it.username })
    }

    @Test
    fun readsTheFollowerLists() = runTest {
        val users = FollowResponse(users = listOf(UserSummaryDto("5", "ann")))
        coEvery { api.getFollowers("token1", "bob", "bob", 0, 0) } returns users
        coEvery { api.getFollowing("token1", "bob", "bob", 0, 0) } returns users
        assertEquals(listOf("ann"), dataSource.getFollowers("token1", "bob").map { it.username })
        assertEquals(listOf("ann"), dataSource.getFollowing("token1", "bob").map { it.username })
    }

    @Test
    fun followingSucceedsOrThrows() = runTest {
        coEvery { api.toggleFollow("token1", "bob", "bob") } returns SuccessResponse(success = "ok")
        dataSource.toggleFollow("token1", "bob")
        coEvery { api.toggleFollow("token1", "bob", "bob") } returns mockk<SuccessResponse> {
            every { error } returns ErrorDto("toggle_follow", "1", "Not Found: bob", "account")
        }
        try {
            dataSource.toggleFollow("token1", "bob")
            fail("a refused answer must throw")
        } catch (e: MusicException) {
            assertEquals("Not Found: bob", e.musicError.errorMessage)
        }
    }

    @Test
    fun aSongIsNamedWithItsArtist() = runTest {
        coEvery { api.getSong("token1", "9") } returns gson.fromJson(
            """{"id":"9","title":"Focus","artist":{"id":"3","name":"Cynic"},"art":"https://art/song"}""",
            luci.sixsixsix.powerampache2.data.remote.dto.SongDto::class.java
        )
        val obj = dataSource.getObject("token1", TimelineObjectType.SONG, "9")
        assertEquals(TimelineObject("Focus", "Cynic", "https://art/song", artistId = "3"), obj)
    }

    @Test
    fun anAlbumAndAnArtistAreNamed() = runTest {
        coEvery { api.getAlbum("token1", "4") } returns gson.fromJson(
            """{"id":"4","name":"Traced in Air","artist":{"id":"3","name":"Cynic"},"has_art":true,"art":"https://art/album"}""",
            luci.sixsixsix.powerampache2.data.remote.dto.AlbumDto::class.java
        )
        coEvery { api.getArtistInfo("token1", 0, "3", 0, null) } returns gson.fromJson(
            """{"id":"3","name":"Cynic","has_art":true,"art":"https://art/artist"}""",
            luci.sixsixsix.powerampache2.data.remote.dto.ArtistDto::class.java
        )
        assertEquals("Traced in Air", dataSource.getObject("token1", TimelineObjectType.ALBUM, "4")?.title)
        assertEquals("Cynic", dataSource.getObject("token1", TimelineObjectType.ALBUM, "4")?.subtitle)
        assertEquals("Cynic", dataSource.getObject("token1", TimelineObjectType.ARTIST, "3")?.title)
    }

    @Test
    fun aSongThatIsGoneStaysNameless() = runTest {
        coEvery { api.getSong("token1", "404") } returns gson.fromJson(
            """{"error":{"errorAction":"song","errorCode":"4704","errorMessage":"","errorType":"empty"}}""",
            luci.sixsixsix.powerampache2.data.remote.dto.SongDto::class.java
        )
        assertEquals(null, dataSource.getObject("token1", TimelineObjectType.SONG, "404"))
    }

    @Test
    fun anObjectThatIsGoneOrOfAnotherTypeStaysNameless() = runTest {
        coEvery { api.getAlbum("token1", "4") } returns gson.fromJson(
            """{"error":{"errorAction":"album","errorCode":"4704","errorMessage":"","errorType":"empty"}}""",
            luci.sixsixsix.powerampache2.data.remote.dto.AlbumDto::class.java
        )
        assertEquals(null, dataSource.getObject("token1", TimelineObjectType.ALBUM, "4"))
        assertEquals(null, dataSource.getObject("token1", TimelineObjectType.VIDEO, "7"))
    }
}
