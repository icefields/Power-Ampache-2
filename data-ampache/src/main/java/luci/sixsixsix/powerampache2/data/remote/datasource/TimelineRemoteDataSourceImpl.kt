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

import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import luci.sixsixsix.powerampache2.data.remote.dto.AmpacheBaseResponse
import luci.sixsixsix.powerampache2.data.remote.dto.toAlbum
import luci.sixsixsix.powerampache2.data.remote.dto.toTimelineActivities
import luci.sixsixsix.powerampache2.data.remote.dto.toTimelineUsers
import luci.sixsixsix.powerampache2.data.remote.dto.toUser
import luci.sixsixsix.powerampache2.domain.datasource.TimelineRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObject
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.data.remote.dto.toAlbum
import luci.sixsixsix.powerampache2.data.remote.dto.toArtist
import luci.sixsixsix.powerampache2.data.remote.dto.toError
import luci.sixsixsix.powerampache2.data.remote.dto.toSong
import luci.sixsixsix.powerampache2.data.remote.dto.toSong
import javax.inject.Inject

/**
 * The timeline calls. Every answer carries an error object when the server refused it;
 * that object is turned into a [MusicException], as the other remote data sources do.
 */
class TimelineRemoteDataSourceImpl @Inject constructor(
    private val api: MainNetwork
) : TimelineRemoteDataSource {

    override suspend fun getTimeline(
        authToken: String, username: String, limit: Int, since: Long
    ): List<TimelineActivity> = api.getTimeline(
        authKey = authToken,
        filter = username,
        username = username,
        limit = limit,
        since = since.toApiInt()
    ).validated().toTimelineActivities()

    override suspend fun getFriendsTimeline(authToken: String, limit: Int, since: Long): List<TimelineActivity> =
        api.getFriendsTimeline(
            authKey = authToken,
            limit = limit,
            since = since.toApiInt()
        ).validated().toTimelineActivities()

    override suspend fun getFollowers(authToken: String, username: String): List<TimelineUser> = api.getFollowers(
        authKey = authToken,
        filter = username,
        username = username
    ).validated().toTimelineUsers()

    override suspend fun getUsers(authToken: String, offset: Int, limit: Int): List<TimelineUser> = api.getUsers(
        authKey = authToken,
        offset = offset,
        limit = limit
    ).validated().toTimelineUsers()

    override suspend fun getFollowing(authToken: String, username: String): List<TimelineUser> = api.getFollowing(
        authKey = authToken,
        filter = username,
        username = username
    ).validated().toTimelineUsers()

    override suspend fun toggleFollow(authToken: String, username: String) {
        api.toggleFollow(
            authKey = authToken,
            filter = username,
            username = username
        ).validated()
    }

    override suspend fun getUser(authToken: String, username: String): User =
        api.getUser(authKey = authToken, username = username).validated().toUser(serverUrl = "")

    override suspend fun getObject(authToken: String, type: TimelineObjectType, id: String): TimelineObject? = try {
        namedObject(authToken, type, id)
    } catch (e: Exception) {
        // a deleted object, or one the account may not open: the entry keeps its type and id
        null
    }

    /**
     * The name of the object, or null when the server has none. The server answers a
     * missing object with an error and no object fields, so a lookup that gives no id
     * is the signal that there is nothing to name.
     */
    private suspend fun namedObject(authToken: String, type: TimelineObjectType, id: String): TimelineObject? {
        when (type) {
            TimelineObjectType.SONG -> {
                val song = api.getSong(authKey = authToken, filter = id).toSong()
                if (song.mediaId.isNotBlank()) {
                    return TimelineObject(
                        title = song.title, subtitle = song.artist.name, imageUrl = song.imageUrl,
                        albumId = song.album.id, albumName = song.album.name, year = song.year
                    )
                }
            }
            TimelineObjectType.ALBUM -> {
                val album = api.getAlbum(authKey = authToken, filter = id).toAlbum()
                if (album.id.isNotBlank()) {
                    return TimelineObject(title = album.name, subtitle = album.artist.name, imageUrl = album.artUrl)
                }
            }
            TimelineObjectType.ARTIST -> {
                val artist = api.getArtistInfo(authKey = authToken, artistId = id, limit = 0).toArtist()
                if (artist.id.isNotBlank()) {
                    return TimelineObject(title = artist.name, subtitle = "", imageUrl = artist.artUrl)
                }
            }
            else -> Unit
        }
        return null
    }

    /** the server reads the date as an integer */
    private fun Long.toApiInt() = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}

/** the server answers an error object inside a http 200 answer */
private fun <T : AmpacheBaseResponse> T.validated(): T {
    error?.let { throw MusicException(it.toError()) }
    return this
}
