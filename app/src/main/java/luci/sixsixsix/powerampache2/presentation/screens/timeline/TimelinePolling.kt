/**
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

import kotlinx.coroutines.delay
import luci.sixsixsix.powerampache2.common.Pa2Config
import luci.sixsixsix.powerampache2.domain.models.TIMELINE_PAGE_SIZE

/** the page refreshes when it is shown again, but at most this long after the last load */
const val ON_OPEN_REFRESH_MIN_AGE_MILLIS = 60_000L

/**
 * How often the page is polled, in seconds; zero when the polling is switched off.
 * The switch wins over the interval, and an interval of zero or less is never polled.
 */
fun pollingIntervalSecsOf(config: Pa2Config): Int =
    if (config.timelinePollingEnabled && config.timelinePollingIntervalSecs > 0) config.timelinePollingIntervalSecs else 0

/**
 * How many entries a page of the timeline holds. A value of zero or less would load nothing:
 * the value of the application applies instead.
 */
fun timelinePageSizeOf(config: Pa2Config): Int = config.timelinePageSize.takeIf { it > 0 } ?: TIMELINE_PAGE_SIZE

/**
 * Whether the wall must be loaded again because the page is shown.
 * A wall loaded recently is kept: switching quickly between the pages of the menu must not
 * ask the server every time.
 */
fun shouldRefreshOnOpen(
    lastLoadAtMillis: Long,
    nowMillis: Long,
    minAgeMillis: Long = ON_OPEN_REFRESH_MIN_AGE_MILLIS
): Boolean = lastLoadAtMillis == 0L || nowMillis - lastLoadAtMillis >= minAgeMillis

/**
 * Calls [onPoll] after every [intervalMillis], until the coroutine that calls this is cancelled.
 * The first call comes after one whole interval.
 */
suspend fun pollEvery(intervalMillis: Long, onPoll: () -> Unit) {
    require(intervalMillis > 0L) { "the interval of the polling must be greater than zero" }
    while (true) {
        delay(intervalMillis)
        onPoll()
    }
}
