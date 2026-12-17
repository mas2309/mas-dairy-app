package com.mas.dairy.feature.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mas.dairy.core.domain.model.Credentials
import com.mas.dairy.core.domain.model.LoginResult
import com.mas.dairy.core.domain.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LoginError { MISSING_FIELDS, INVALID_CREDENTIALS, RATE_LIMITED, NO_NETWORK, DEVICE_REVOKED, UNEXPECTED }

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: LoginError? = null
) {
    val canSubmit: Boolean
        get() = !isLoading && username.isNotBlank() && password.isNotEmpty()

    override fun toString(): String = "LoginUiState(username=$username, isLoading=$isLoading, error=$error)"
}

@HiltViewModel
class LoginViewModel
@Inject
constructor(private val login: LoginUseCase) : ViewModel() {
    private val mutableState = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = mutableState.asStateFlow()

    fun onUsernameChange(value: String) = mutableState.update { it.copy(username = value, error = null) }

    fun onPasswordChange(value: String) = mutableState.update { it.copy(password = value, error = null) }

    fun submit() {
        val current = mutableState.value
        if (current.isLoading) return
        mutableState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = login(Credentials(current.username, current.password))
            mutableState.update { it.afterLogin(result) }
        }
    }

    private fun LoginUiState.afterLogin(result: LoginResult): LoginUiState = when (result) {
        // Al entrar, la navegación la decide el estado de sesión; aquí solo se limpia la contraseña.
        LoginResult.Success -> copy(isLoading = false, password = "")

        LoginResult.MissingFields -> copy(isLoading = false, error = LoginError.MISSING_FIELDS)

        LoginResult.InvalidCredentials -> copy(isLoading = false, password = "", error = LoginError.INVALID_CREDENTIALS)

        LoginResult.RateLimited -> copy(isLoading = false, error = LoginError.RATE_LIMITED)

        LoginResult.NetworkUnavailable -> copy(isLoading = false, error = LoginError.NO_NETWORK)

        LoginResult.DeviceRevoked -> LoginUiState(error = LoginError.DEVICE_REVOKED)

        LoginResult.UnexpectedError -> copy(isLoading = false, error = LoginError.UNEXPECTED)
    }
}
