package com.pad.repitdoit.features.session.domain.usecase

import com.pad.repitdoit.features.session.domain.repository.SessionRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// El contenedor comparte la comprobación inicial entre todas sus composiciones.
class RestoreSessionUseCase(private val repository: SessionRepository) {
    private val mutex = Mutex()
    private var restored = false

    suspend operator fun invoke() = mutex.withLock {
        if (!restored) {
            repository.restoreSession()
            restored = true
        }
    }
}
