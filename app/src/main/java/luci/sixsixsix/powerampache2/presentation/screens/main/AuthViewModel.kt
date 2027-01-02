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
package luci.sixsixsix.powerampache2.presentation.screens.main

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import retrofit2.HttpException
import luci.sixsixsix.mrlog.L
import luci.sixsixsix.powerampache2.R
import luci.sixsixsix.powerampache2.common.Resource
import luci.sixsixsix.powerampache2.common.disableSSLCertificateVerify
import luci.sixsixsix.powerampache2.domain.MusicRepository
import luci.sixsixsix.powerampache2.domain.common.sha256
import luci.sixsixsix.powerampache2.domain.errors.ErrorHandler
import luci.sixsixsix.powerampache2.domain.errors.MusicException
import luci.sixsixsix.powerampache2.domain.models.Session
import luci.sixsixsix.powerampache2.domain.usecase.PingUseCase
import luci.sixsixsix.powerampache2.domain.usecase.RestoreSessionUseCase
import luci.sixsixsix.powerampache2.domain.usecase.SessionFlowUseCase
import luci.sixsixsix.powerampache2.domain.usecase.UserFlowUseCase
import luci.sixsixsix.powerampache2.domain.utils.AlarmScheduler
import luci.sixsixsix.powerampache2.domain.utils.SharedPreferencesManager
import javax.inject.Inject

@HiltViewModel
@OptIn(SavedStateHandleSaveableApi::class)
class AuthViewModel @Inject constructor(
    private val repository: MusicRepository,
    userFlowUseCase: UserFlowUseCase,
    sessionFlowUseCase: SessionFlowUseCase,
    private val errorHandler: ErrorHandler,
    private val sharedPreferencesManager: SharedPreferencesManager,
    private val pingUseCase: PingUseCase,
    private val restoreSessionUseCase: RestoreSessionUseCase,
    pingScheduler: AlarmScheduler,
    @ApplicationContext private val application: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    var state by savedStateHandle.saveable { mutableStateOf(AuthState()) }

    private val _isLoginCompletedStateFlow = MutableStateFlow(false)
    val isLoginCompletedStateFlow: StateFlow<Boolean> = _isLoginCompletedStateFlow

    /** the last session the app had: a re-login Ampache did not refuse puts it back */
    private var lastSession: Session? = null

    var isAllowAllCerts = sharedPreferencesManager.isAllowAllCertificatesFlow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), sharedPreferencesManager.isAllowAllCertificates)
        private set

    val sessionStateFlow = sessionFlowUseCase()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), state.savedSession)

    val userStateFlow = userFlowUseCase()
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    val messagesStateFlow = errorHandler.logMessageUserReadableState
        .mapNotNull { it.logMessage }
        .filterNotNull()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), "")

    init {
        // sessionStateFlow starts with a null value, avoid showing login screen by setting loading to true
        state = state.copy(isLoading = sessionStateFlow.value == null)
        L(sessionStateFlow.value, "ssss", state.savedSession)

        // Listen to changes of the session table from the database
        viewModelScope.launch {
            pingServerSync()
            sessionFlowUseCase().distinctUntilChanged().collect { session ->
                if (session == null) {
                    _isLoginCompletedStateFlow.value = false
                    // setting the session to null will show the login screen, but the autologin call
                    // will immediately set isLoading to true which will show the loading screen instead
                    state = state.copy(isLoading = sessionStateFlow.value == null, savedSession = null)
                    pingScheduler.cancel()
                    autologin()  // autologin will log back in if credentials are correct
                } else {
                    lastSession = session
                    // save the session to restore afterwards as the init value for the session state flow
                    state = state.copy(savedSession = session)
                    pingScheduler.schedule()
                    _isLoginCompletedStateFlow.value = true
                }
            }
        }

        viewModelScope.launch {
            sharedPreferencesManager.isAllowAllCertificatesFlow.filter { it }.collectLatest {
                disableSSLCertificateVerify()
            }
        }
    }

    fun onEvent(event: AuthEvent) {
        when (event) {
            is AuthEvent.Login -> login()
            is AuthEvent.TryAutoLogin -> {}
            is AuthEvent.OnChangePassword -> state = state.copy(password = event.password)
            is AuthEvent.OnChangeServerUrl -> state = state.copy(url = event.url)
            is AuthEvent.OnChangeUsername -> state = state.copy(username = event.username)
            is AuthEvent.OnChangeAuthToken -> state = state.copy(authToken = event.token)
            is AuthEvent.SignUp -> signUp(
                username = event.username,
                serverUrl = event.serverUrl,
                email = event.email,
                password = event.password,
                fullName = event.fullName
            )
            is AuthEvent.OnAllowAllCerts -> {
                sharedPreferencesManager.isAllowAllCertificates = event.allow
            }
        }
    }

    /**
     * If the session returned by ping is null, the token is probably expired and the user is no
     * longer authorized.
     *
     * NO NEED TO CALL AUTOLOGIN upon successful ping, a null token from the ping call will trigger
     * autologin in the init from the session flow.
     *
     * Do not show loading screen during ping, only during autologin
     */
    fun pingServer() {
        viewModelScope.launch {
            pingServerSync()
        }
    }

    /**
     *  try to login with saved auth token
     *  ping will refresh the token if previous one still valid
     */
    private suspend fun pingServerSync() = pingUseCase().let { ping ->
        val newSession = ping.data?.second
        //val isSessionNull = newSession == null
        when (ping) {
            // a null session will trigger the observable in init, start show loading screen to avoid showing the login screen
            is Resource.Success -> state = state.copy(isLoading = false)
            is Resource.Error -> state = state.copy(isLoading = false)
            is Resource.Loading -> if (!ping.isLoading) {
                state = state.copy(isLoading = false)
            }
        }
        newSession
    }

    private suspend fun autologin() = repository.autoLogin().collect { result ->
        when (result) {
            is Resource.Success -> result.data?.let { auth ->
                L("AuthViewModel autologin", auth)
                // remove error messages after login
                errorHandler.updateErrorLogMessage("")
                _isLoginCompletedStateFlow.value = true
            }
            is Resource.Error -> {
                // a re-login Ampache did not refuse (the call could not reach it, or something
                // else answered) keeps the account: the last session is put back, the home
                // loads from the cache as after a ping that timed out, and the next ping logs
                // in again
                if (!isLoginRefused(result.exception)) lastSession?.let { restoreSessionUseCase(it) }
                state = state.copy(isLoading = false, isAutologin = false)
            }
            is Resource.Loading ->
                state = state.copy(isLoading = result.isLoading
                        && (sessionStateFlow.value == null),
                    isAutologin = result.isLoading
                )
        }
    }

    /**
     * Ampache itself refused the login: an error object in its answer (MusicException), or one
     * of the HTTP codes it gives a refused request (400, 401 and 403). Anything else refused
     * nothing: the call did not reach Ampache (AmpacheInterceptor answers a failed connection
     * with a 404 of its own) or something in between answered in its place.
     */
    private fun isLoginRefused(exception: Throwable?): Boolean =
        exception == null || exception is MusicException ||
            (exception is HttpException && exception.code() in REFUSED_HTTP_CODES)

    private fun signUp(
        username: String,
        password: String,
        email: String,
        serverUrl: String,
        fullName: String
    ) {
        viewModelScope.launch {
            repository.register(
                username = username,
                password = password.sha256(),
                serverUrl = serverUrl,
                fullName = fullName,
                email = email
            ).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let {
                            errorHandler.updateUserMessage(application.getString(R.string.loginScreen_register_success))
                        }
                    }

                    is Resource.Error -> {
                        state = state.copy(isLoading = false)
                    }

                    is Resource.Loading -> state = state.copy(isLoading = result.isLoading)
                }
            }
        }
    }

    private fun login(
        username: String = state.username,
        password: String = state.password,
        serverUrl: String = state.url,
        authToken: String = state.authToken
    ) {
        val passwordSha256 = if (state.authToken.isNullOrBlank()) password.sha256() else ""
        viewModelScope.launch {
            repository.authorize(
                username = username.trim(),
                password = passwordSha256,
                serverUrl = serverUrl.trim(),
                authToken = authToken
            ).collect { result ->
                when (result) {
                    is Resource.Success -> {
                        result.data?.let { auth ->
                            // clear credentials after login
                            state = state.copy(username = "", authToken = "", password = "")
                            // clear any user facing message on the UI
                            errorHandler.updateUserMessage("")
                        }
                    }
                    is Resource.Error -> state = state.copy(isLoading = false)
                    is Resource.Loading -> state =
                        state.copy(isLoading = result.isLoading
                            && (sessionStateFlow.value == null)
                        )
                }
            }
        }
    }
}

/** the HTTP codes Ampache gives a request it refuses (Api::getHttpCode): 400, 401 and 403 */
private val REFUSED_HTTP_CODES = setOf(400, 401, 403)
