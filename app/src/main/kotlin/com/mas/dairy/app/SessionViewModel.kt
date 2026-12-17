package com.mas.dairy.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mas.dairy.core.domain.model.SessionState
import com.mas.dairy.core.domain.usecase.LogoutUseCase
import com.mas.dairy.core.domain.usecase.ObserveSessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Decide qué pantalla mostrar según la sesión guardada; funciona sin señal. */
@HiltViewModel
class SessionViewModel
@Inject
constructor(observeSession: ObserveSessionUseCase, private val logout: LogoutUseCase) : ViewModel() {
    val session: StateFlow<SessionState?> =
        observeSession().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun onLogout() {
        viewModelScope.launch { logout() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
