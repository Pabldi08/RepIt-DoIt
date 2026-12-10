package com.pad.repitdoit.features.session.domain.usecase

import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.repository.SessionRepository

// Crea una cuenta de usuario.
class CreateUserUseCase (
    private val repository: SessionRepository
) {
    suspend operator fun invoke(
        userCredentials: RegistrationCredentials
    ) {
        repository.createUser(userCredentials)
    }
}