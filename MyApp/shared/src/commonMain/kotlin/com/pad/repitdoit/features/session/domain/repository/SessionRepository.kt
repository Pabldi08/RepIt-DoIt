package com.pad.repitdoit.features.session.domain.repository

import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.Session
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import kotlinx.coroutines.flow.StateFlow

// Define las operaciones para consultar o gestionar las operaciones de autenticación y sesión.
interface SessionRepository {
    // Emite la sesión activa o null cuando no hay ningún usuario autenticado.
    val activeSession: StateFlow<Session?>

    // Recupera una sesión previa. Propaga los fallos de almacenamiento.
    suspend fun restoreSession()

    suspend fun createUser(
        userCredentials: RegistrationCredentials
    )

    suspend fun verifyUser(
        userCredentials: UserCredentials
    ): Boolean

    suspend fun login(
        userCredentials: UserCredentials
    ): Session?

    suspend fun logout()
}