package com.pad.repitdoit.features.session.domain.model

private val emailPattern = Regex(
    "[a-z0-9!#\$%&'*+/=?^_`{|}~-]+(?:\\.[a-z0-9!#\$%&'*+/=?^_`{|}~-]+)*@" +
        "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+"
)

internal fun usernameKey(username: String): String = username.uppercase().lowercase()

internal fun isValidUsername(username: String): Boolean =
    username.isNotBlank() && '@' !in username && '\u0000' !in username

data class RegistrationCredentials(
    val email: String,
    val username: String,
    val password: String
) {
    internal fun normalized() = copy(email = email.trim().lowercase(), username = username.trim())

    internal fun validationError(): String? = when {
        email.isBlank() || username.isBlank() || password.isBlank() -> "Completa todos los campos"
        email.length > 254 || email.substringBefore('@').length > 64 || !emailPattern.matches(email) ->
            "Introduce un correo electrónico válido"
        !isValidUsername(username) -> "Introduce un nombre público válido, sin @"
        password.length < 8 -> "La contraseña debe tener al menos 8 caracteres"
        else -> null
    }

    override fun toString(): String = "RegistrationCredentials"
}
