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
package luci.sixsixsix.powerampache2.presentation.screens.timeline

import luci.sixsixsix.powerampache2.domain.models.TimelineActivity

sealed interface TimelineEvent {
    /** starts the wall over from the server */
    data object Refresh : TimelineEvent

    /** the page is on screen again */
    data object PageShown : TimelineEvent

    /** a quiet refresh while the page stays on screen: no spinner and no message */
    data object Poll : TimelineEvent

    /** asks the server for the entries older than the ones on screen */
    data object LoadMore : TimelineEvent

    /** follows the user of the page, or stops following them */
    data object ToggleFollow : TimelineEvent

    /** opens the Users tab, or reloads the list of users from the start */
    data object LoadUsers : TimelineEvent

    /** adds the next page of users to the list */
    data object LoadMoreUsers : TimelineEvent

    /** asks for the picture of a user that is on screen and has none yet */
    data class LoadPicture(val userId: String, val username: String) : TimelineEvent

    /** asks for the object of an entry that came on screen without a name */
    data class CompleteObject(val activity: TimelineActivity) : TimelineEvent

    /** follows [username], or stops following them when they are followed already */
    data class ToggleFollowFor(val username: String) : TimelineEvent
}
