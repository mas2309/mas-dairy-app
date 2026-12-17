package com.mas.dairy.feature.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mas.dairy.core.ui.security.SecureScreen
import com.mas.dairy.core.ui.theme.DairyTheme

@Composable
fun LoginRoute(sessionExpired: Boolean, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SecureScreen {
        LoginScreen(
            state = state,
            sessionExpired = sessionExpired,
            onUsernameChange = viewModel::onUsernameChange,
            onPasswordChange = viewModel::onPasswordChange,
            onSubmit = viewModel::submit
        )
    }
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    sessionExpired: Boolean,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineMedium)
            if (sessionExpired) {
                Text(stringResource(R.string.login_session_expired), color = MaterialTheme.colorScheme.error)
            }
            OutlinedTextField(
                value = state.username,
                onValueChange = onUsernameChange,
                label = { Text(stringResource(R.string.login_username)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Next,
                    autoCorrectEnabled = false
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text(stringResource(R.string.login_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (state.canSubmit) onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )
            state.error?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.error) }
            Button(onClick = onSubmit, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
                if (state.isLoading) CircularProgressIndicator() else Text(stringResource(R.string.login_submit))
            }
        }
    }
}

private fun LoginError.messageRes(): Int = when (this) {
    LoginError.MISSING_FIELDS -> R.string.login_error_missing
    LoginError.INVALID_CREDENTIALS -> R.string.login_error_invalid
    LoginError.RATE_LIMITED -> R.string.login_error_rate_limited
    LoginError.NO_NETWORK -> R.string.login_error_network
    LoginError.DEVICE_REVOKED -> R.string.login_error_revoked
    LoginError.UNEXPECTED -> R.string.login_error_unexpected
}

@Preview(showBackground = true)
@Composable
private fun LoginScreenPreview() {
    DairyTheme {
        LoginScreen(
            state = LoginUiState(username = "recolector1", error = LoginError.INVALID_CREDENTIALS),
            sessionExpired = false,
            onUsernameChange = {},
            onPasswordChange = {},
            onSubmit = {}
        )
    }
}
