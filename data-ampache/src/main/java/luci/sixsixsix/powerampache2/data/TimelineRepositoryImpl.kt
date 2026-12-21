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
package luci.sixsixsix.powerampache2.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.data.local.MusicDatabase
import luci.sixsixsix.powerampache2.data.remote.datasource.TimelineObjectResolver
import luci.sixsixsix.powerampache2.domain.TimelineRepository
import luci.sixsixsix.powerampache2.domain.datasource.TimelineDbDataSource
import luci.sixsixsix.powerampache2.domain.datasource.TimelineRemoteDataSource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_HOME_SCOPE
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity
import luci.sixsixsix.powerampache2.domain.models.TimelineObjectType
import luci.sixsixsix.powerampache2.domain.models.TimelineFeed
import luci.sixsixsix.powerampache2.domain.models.TimelineUser
import luci.sixsixsix.powerampache2.domain.models.User
import luci.sixsixsix.powerampache2.data.remote.MainNetwork
import javax.inject.Inject

/**
 * The timeline: one wall per scope, cached per account in the database.
 *
 * A load reads the cache first, then the server. The wall of the current user is the
 * merge of two server answers (the activity of the user and of the users they follow).
 * Objects of new entries are loaded after the wall is shown, so a slow or big wall
 * does not hold back the list.
 */
class TimelineRepositoryImpl @Inject constructor(
    api: MainNetwork,
    db: MusicDatabase,
    private val errorHandler: ErrorHandler,
    private val remote: TimelineRemoteDataSource,
    private val local: TimelineDbDataSource,
    private val objectResolver: TimelineObjectResolver,
) : BaseAmpacheRepository(api, db, errorHandler), TimelineRepository {

    override fun activitiesFlow(scope: String): Flow<List<TimelineActivity>> = local.activitiesFlow(scope)

    override suspend fun getActivities(
        scope: String,
        username: String,
        fetchRemote: Boolean,
        limit: Int,
        since: Long
    ): Flow<Resource<List<TimelineActivity>>> = flow {
        emit(Resource.Loading(true))
        if (isOfflineModeEnabled()) {
            emit(Resource.Success(data = local.getActivities(scope)))
            emit(Resource.Loading(false))
            return@flow
        }
        val cached = local.getActivities(scope)
        if (!checkEmitCacheData(cached, fetchRemote, this)) return@flow

        val auth = authToken()
        val fetched = fetch(scope, username, limit, since, auth)
        // an entry that is already on the wall keeps the name and image its object has
        val known = cached.filter { it.isObjectResolved() }.associateBy { it.id }
        val fresh = fetched.map { entry ->
            known[entry.id]?.let {
                entry.withObjectDetails(
                    it.objectTitle, it.objectSubtitle, it.imageUrl, it.albumId, it.albumName, it.year, it.artistId
                )
            } ?: entry
        }
        // a later page is added to the wall, a new first page replaces it
        val wall = if (since > 0L) TimelineFeed.merge(listOf(cached, fresh)) else fresh
        local.saveActivities(scope, fresh, getCurrentCredentials().multiUserId, replace = since == 0L)
        emit(Resource.Success(data = wall, networkData = fetched))

        // names and images of the new entries, as far as this load may ask for them
        val objects = objectResolver.resolve(auth, fresh)
        if (objects.isNotEmpty()) {
            objects.forEach { (id, obj) -> local.updateObject(scope, id, obj) }
            emit(Resource.Success(data = TimelineFeed.withObjects(wall, objects)))
        }
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getActivities()", e, this) }

    /** the wall of the current user is the merge of their activity and of the people they follow */
    private suspend fun fetch(scope: String, username: String, limit: Int, since: Long, auth: String) =
        if (scope == TIMELINE_HOME_SCOPE) {
            val me = getCurrentCredentials().username
            TimelineFeed.merge(
                listOf(
                    remote.getTimeline(auth, me, limit, since),
                    remote.getFriendsTimeline(auth, limit, since)
                )
            )
        } else {
            remote.getTimeline(auth, username, limit, since)
        }

    override suspend fun getUserProfile(username: String): Flow<Resource<User>> = flow {
        emit(Resource.Loading(true))
        val user = remote.getUser(authToken(), username.ifBlank { getUsername() ?: "" })
            .copy(serverUrl = getCredentials()?.serverUrl ?: "")
        emit(Resource.Success(data = user))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getUserProfile()", e, this) }

    override suspend fun getFollowing(username: String): Flow<Resource<List<TimelineUser>>> = flow {
        emit(Resource.Loading(true))
        emit(Resource.Success(data = remote.getFollowing(authToken(), username.ifBlank { getUsername() ?: "" })))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getFollowing()", e, this) }

    override suspend fun getFollowers(username: String): Flow<Resource<List<TimelineUser>>> = flow {
        emit(Resource.Loading(true))
        emit(Resource.Success(data = remote.getFollowers(authToken(), username.ifBlank { getUsername() ?: "" })))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getFollowers()", e, this) }

    override suspend fun getUsers(offset: Int, limit: Int): Flow<Resource<List<TimelineUser>>> = flow {
        emit(Resource.Loading(true))
        emit(Resource.Success(data = remote.getUsers(authToken(), offset, limit)))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("getUsers()", e, this) }

    override suspend fun getSessionUsername(): String = getUsername() ?: ""

    override suspend fun completeObject(scope: String, activity: TimelineActivity) {
        try {
            val type = TimelineObjectType.fromRaw(activity.objectType)
            val obj = remote.getObject(authToken(), type, activity.objectId) ?: return
            local.updateObject(scope, activity.id, obj)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorHandler<Any>("completeObject()", e, null)
        }
    }

    override suspend fun toggleFollow(username: String): Flow<Resource<Boolean>> = flow {
        emit(Resource.Loading(true))
        remote.toggleFollow(authToken(), username)
        emit(Resource.Success(data = true))
        emit(Resource.Loading(false))
    }.catch { e -> errorHandler("toggleFollow()", e, this) }
}
