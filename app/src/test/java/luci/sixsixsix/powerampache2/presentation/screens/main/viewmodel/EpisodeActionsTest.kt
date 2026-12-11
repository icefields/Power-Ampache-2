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
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.models.ErrorLogMessageState
import luci.sixsixsix.powerampache2.domain.errors.models.LogMessageState
import luci.sixsixsix.powerampache2.domain.models.ServerInfo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** records every message instead of showing it: the launcher only needs the interface */
private class FakeErrorHandler : ErrorHandler {
    val userMessages = mutableListOf<String?>()
    val errorLogMessages = mutableListOf<String?>()
    private val _logMessageUserReadableState = MutableStateFlow(LogMessageState())
    private val _errorLogMessageState = MutableStateFlow(ErrorLogMessageState())

    override val logMessageUserReadableState: StateFlow<LogMessageState> = _logMessageUserReadableState
    override var notificationsListStateFlow = MutableStateFlow(listOf<LogMessageState>())
    override val errorLogMessageState: StateFlow<ErrorLogMessageState> = _errorLogMessageState
    override var serverInfo = ServerInfo()

    override fun updateUserMessage(logMessage: String?) { userMessages += logMessage }
    override fun updateErrorLogMessage(logMessage: String?) { errorLogMessages += logMessage }

    override suspend fun <T> invoke(
        label: String,
        e: Throwable,
        fc: FlowCollector<Resource<T>>?,
        onError: (message: String, e: Throwable) -> Unit
    ) { /* not exercised by the launcher */ }

    override suspend fun logError(e: Throwable, message: String) = Unit
    override suspend fun logError(message: String) = Unit
    override fun resetMessages() = Unit
}

/**
 * A repository or storage failure while downloading/deleting an episode must reach the error
 * handler (visible message plus error log) instead of the thread's uncaught-exception handler.
 */
class EpisodeActionsTest {
    private val errorHandler = FakeErrorHandler()

    /** unconfined runs the action on the spot, the handler records what would otherwise crash */
    private val uncaughtExceptions = mutableListOf<Throwable>()
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Unconfined +
            CoroutineExceptionHandler { _, throwable -> uncaughtExceptions += throwable }
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun repositoryFailureReachesTheErrorHandlerInsteadOfTheThread() {
        scope.launchEpisodeAction(
            errorHandler,
            "ERROR downloading episode"
        ) { throw IllegalStateException("WorkManager is not initialized") }

        assertEquals(listOf("ERROR downloading episode"), errorHandler.userMessages)
        assertEquals(1, errorHandler.errorLogMessages.size)
        assertTrue(errorHandler.errorLogMessages[0]!!.contains("IllegalStateException"))
        assertEquals(0, uncaughtExceptions.size)
    }

    @Test
    fun cancellationIsRethrownNotSwallowed() {
        val job = scope.launchEpisodeAction(errorHandler, "irrelevant") {
            throw CancellationException("scope cancelled")
        }

        runBlocking { job.join() }
        assertTrue(job.isCancelled)
        assertEquals(0, errorHandler.userMessages.size)
        assertEquals(0, errorHandler.errorLogMessages.size)
    }

    @Test
    fun aSuccessfulActionDoesNotTouchTheErrorHandler() {
        var ran = false
        val job = scope.launchEpisodeAction(errorHandler, "irrelevant") { ran = true }

        runBlocking { job.join() }
        assertTrue(ran)
        assertTrue(job.isCompleted && !job.isCancelled)
        assertEquals(0, errorHandler.userMessages.size)
        assertEquals(0, errorHandler.errorLogMessages.size)
    }
}
