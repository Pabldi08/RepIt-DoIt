
package com.pad.repitdoit.features.session.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import com.pad.repitdoit.features.session.domain.usecase.CreateUserUseCase
import com.pad.repitdoit.features.session.domain.usecase.LoginUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Gestiona los formularios de acceso y registro y sus resultados.
class AuthViewModel(
    private val createUserUseCase: CreateUserUseCase,
    private val loginUseCase: LoginUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState = _uiState.asStateFlow()

    fun onAction(action: AuthAction) {

        // Ignora nuevas acciones mientras hay una solicitud de autenticación en curso.
        if (_uiState.value.isLoading) return

        when (action) {

            is AuthAction.UsernameChanged ->
                _uiState.update {
                    it.copy(
                        username = action.username,
                        error = null
                    )
                }

            is AuthAction.EmailChanged ->
                _uiState.update {
                    it.copy(
                        email = action.email,
                        error = null
                    )
                }

            is AuthAction.IdentifierChanged ->
                _uiState.update {
                    it.copy(identifier = action.identifier, error = null)
                }

            is AuthAction.PasswordChanged ->
                _uiState.update {
                    it.copy(
                        password = action.password,
                        error = null
                    )
                }

            is AuthAction.RepeatPasswordChanged ->
                _uiState.update {
                    it.copy(
                        repeatPassword = action.repeatPassword,
                        error = null
                    )
                }

            AuthAction.ShowLogin ->
                changeMode(AuthMode.LOGIN)

            AuthAction.ShowRegister ->
                changeMode(AuthMode.REGISTER)

            AuthAction.Login ->
                login()

            AuthAction.Register ->
                register()
        }
    }

    private fun changeMode(mode: AuthMode) {
        _uiState.update { state ->
            when (mode) {
                AuthMode.LOGIN -> AuthUiState(identifier = state.username.ifBlank { state.email })
                AuthMode.REGISTER -> {
                    val identifier = state.identifier
                    AuthUiState(
                        mode = mode,
                        username = identifier.takeUnless { '@' in it }.orEmpty(),
                        email = identifier.takeIf { '@' in it }.orEmpty()
                    )
                }
            }
        }
    }

    private fun login() {

        val state = _uiState.value

        if (state.identifier.isBlank() ||
            state.password.isBlank()
        ) {
            showError("Completa todos los campos")
            return
        }

        val credentials = UserCredentials(
            identifier = state.identifier.trim(),
            password = state.password
        )

        _uiState.update {
            it.copy(isLoading = true, error = null)
        }

        viewModelScope.launch {

            try {
                val session = loginUseCase(credentials)

                if (session == null) {
                    showError(
                        "Identificador o contraseña incorrectos"
                    )
                } else {
                    _uiState.value = AuthUiState()
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(
                    "No se ha podido iniciar sesión"
                )
            } finally {
                _uiState.update {
                    it.copy(isLoading = false)
                }
            }
        }
    }

    // Valida los campos del registro antes de solicitar la creación de la cuenta.
    private fun register() {

        val state = _uiState.value

        val credentials = RegistrationCredentials(
            email = state.email,
            username = state.username,
            password = state.password
        ).normalized()

        val error = credentials.validationError() ?: when {
            state.repeatPassword.isBlank() -> "Completa todos los campos"
            state.password != state.repeatPassword -> "Las contraseñas no coinciden"
            else -> null
        }
        if (error != null) {
            showError(error)
            return
        }

        _uiState.update {
            it.copy(isLoading = true, error = null)
        }

        viewModelScope.launch {

            var accountCreated = false

            try {
                createUserUseCase(credentials)

                accountCreated = true

                val session = loginUseCase(UserCredentials(credentials.username, credentials.password))

                if (session != null) {
                    _uiState.value = AuthUiState()
                } else {
                    registrationCompleted()
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {

                if (accountCreated) {
                    registrationCompleted()
                } else {
                    showError(
                        (e as? IllegalArgumentException)?.message ?: "No se ha podido crear la cuenta"
                    )
                }

            } finally {
                _uiState.update {
                    it.copy(isLoading = false)
                }
            }
        }
    }

    private fun registrationCompleted() {
        _uiState.update {
            AuthUiState(
                mode = AuthMode.LOGIN,
                identifier = it.username.trim(),
                error = "Cuenta creada. Inicia sesión."
            )
        }
    }

    private fun showError(message: String) {
        _uiState.update {
            it.copy(error = message)
        }
    }
}
