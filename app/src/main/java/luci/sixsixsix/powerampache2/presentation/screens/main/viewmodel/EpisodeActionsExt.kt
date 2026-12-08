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
package luci.sixsixsix.powerampache2.presentation.screens.main.viewmodel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler

/**
 * Runs an episode repository action (download, delete) on the calling scope. A database,
 * WorkManager or storage failure reaches [ErrorHandler] as [userMessage] plus an error-log
 * entry instead of the thread's uncaught-exception handler. Coroutine cancellation is
 * rethrown so the calling scope stays cancellable.
 */
internal fun CoroutineScope.launchEpisodeAction(
    errorHandler: ErrorHandler,
    userMessage: String?,
    action: suspend () -> Unit
): Job = launch {
    try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        L.e("launchEpisodeAction", e)
        errorHandler.updateUserMessage(userMessage)
        errorHandler.updateErrorLogMessage(e.stackTraceToString())
    }
}

