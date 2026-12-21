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
 *
 */

package luci.sixsixsix.powerampache2.presentation.models

import luci.sixsixsix.powerampache2.domain.models.TimelineAction
import luci.sixsixsix.powerampache2.domain.models.TimelineActivity

/**
 * The small picture beside an entry of the wall. There is one for each kind of
 * action, so the kind of action is seen at a glance, before the sentence is read.
 */
enum class TimelineActionIcon {
    /** a played song: a music note */
    NOTE,

    /** a liked object: a heart */
    HEART,

    /** a rated object: a star */
    STAR,

    /** a followed user: a person with a plus sign */
    FOLLOW,

    /** a comment: a speech bubble */
    COMMENT,

    /** an uploaded song: an arrow going up */
    UPLOAD,

    /** an action the app does not know: a question mark */
    OTHER,
}

/** the picture of an action */
fun TimelineAction.icon(): TimelineActionIcon = when (this) {
    TimelineAction.PLAY -> TimelineActionIcon.NOTE
    TimelineAction.LIKE -> TimelineActionIcon.HEART
    TimelineAction.RATING -> TimelineActionIcon.STAR
    TimelineAction.FOLLOW -> TimelineActionIcon.FOLLOW
    TimelineAction.SHOUT -> TimelineActionIcon.COMMENT
    TimelineAction.UPLOAD -> TimelineActionIcon.UPLOAD
    TimelineAction.UNKNOWN -> TimelineActionIcon.OTHER
}

/** the picture of the action of an entry. The action is read from its name in the answer of the server */
fun TimelineActivity.actionIcon(): TimelineActionIcon = TimelineAction.fromRaw(action).icon()
