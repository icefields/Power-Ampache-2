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
package luci.sixsixsix.powerampache2.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Transaction
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import luci.sixsixsix.powerampache2.data.local.entities.TimelineActivityEntity

/**
 * The cached walls of the timeline. Every query is limited to the current account by the
 * multi user condition.
 */
@Dao
interface TimelineDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivities(activities: List<TimelineActivityEntity>)

    @Query("DELETE FROM timelineactivityentity WHERE LOWER(scope) == LOWER(:scope) AND $multiUserCondition")
    suspend fun clearScope(scope: String)

    /** the old rows go and the new ones come in one step: the list never shows an empty wall in between */
    @Transaction
    suspend fun replaceScope(scope: String, activities: List<TimelineActivityEntity>) {
        clearScope(scope)
        insertActivities(activities)
    }

    @Query("SELECT * FROM timelineactivityentity WHERE LOWER(scope) == LOWER(:scope) AND $multiUserCondition ORDER BY date DESC")
    suspend fun getActivities(scope: String): List<TimelineActivityEntity>

    @Query("SELECT * FROM timelineactivityentity WHERE LOWER(scope) == LOWER(:scope) AND $multiUserCondition ORDER BY date DESC")
    fun activitiesFlow(scope: String): Flow<List<TimelineActivityEntity>>

    @Query("""UPDATE timelineactivityentity SET objectTitle = :title, objectSubtitle = :subtitle, artUrl = :artUrl,
        albumId = :albumId, albumName = :albumName, year = :year, artistId = :artistId
        WHERE activityId == :activityId AND LOWER(scope) == LOWER(:scope) AND $multiUserCondition""")
    suspend fun updateObject(scope: String, activityId: String, title: String, subtitle: String, artUrl: String,
                            albumId: String, albumName: String, year: Int, artistId: String)

    @Query("SELECT COUNT(*) FROM timelineactivityentity WHERE $multiUserCondition")
    suspend fun countAll(): Int
}
