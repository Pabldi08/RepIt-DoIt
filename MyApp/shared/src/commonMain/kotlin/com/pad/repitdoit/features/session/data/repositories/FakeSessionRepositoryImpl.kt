package com.pad.repitdoit.features.session.data.repositories

import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_EMAIL
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_ID
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_PASSWORD
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USERNAME
import com.pad.repitdoit.core.utility.generateId
import com.pad.repitdoit.features.profile.domain.model.User
import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.Session
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import com.pad.repitdoit.features.session.domain.model.isValidUsername
import com.pad.repitdoit.features.session.domain.model.usernameKey
import com.pad.repitdoit.features.session.domain.repository.SessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Simula el registro y la autenticación con cuentas y sesiones en memoria.
class FakeSessionRepositoryImpl : SessionRepository {

    private class Account(val profile: User, val password: String)

    private val users = mutableMapOf(
        LOCAL_TEST_USER_ID to Account(
            User(LOCAL_TEST_USERNAME, LOCAL_TEST_USERNAME, LOCAL_TEST_USER_EMAIL),
            LOCAL_TEST_USER_PASSWORD
        )
    )
    private val mutex = Mutex()
    private val _activeSession = MutableStateFlow<Session?>(null)

    override val activeSession: StateFlow<Session?> = _activeSession.asStateFlow()

    // Las sesiones de Web viven en el repositorio del contenedor actual.
    override suspend fun restoreSession() = Unit

    override suspend fun createUser(userCredentials: RegistrationCredentials) = mutex.withLock {
        val account = userCredentials.normalized()
        account.validationError()?.let { throw IllegalArgumentException(it) }

        val key = usernameKey(account.username)
        require(users.values.none { usernameKey(it.profile.username) == key }) {
            "El nombre público ya está en uso"
        }
        require(users.values.none { it.profile.email == account.email }) {
            "El correo electrónico ya está en uso"
        }

        users[generateId()] = Account(User(account.username, account.username, account.email), account.password)
    }

    private fun getVerifiedUserId(credentials: UserCredentials): String? {
        val identifier = credentials.identifier.trim()
        val key = usernameKey(identifier)
        val account = users.entries.singleOrNull { (_, account) ->
            if ('@' in identifier) account.profile.email == identifier.lowercase()
            else usernameKey(account.profile.username) == key
        }
        return account?.takeIf { it.value.password == credentials.password }?.key
    }

    override suspend fun verifyUser(userCredentials: UserCredentials): Boolean =
        mutex.withLock { getVerifiedUserId(userCredentials) != null }

    override suspend fun login(userCredentials: UserCredentials): Session? = mutex.withLock {
        check(_activeSession.value == null)
        val userId = getVerifiedUserId(userCredentials) ?: return@withLock null
        Session(id = generateId(), userId = userId).also { _activeSession.value = it }
    }

    override suspend fun logout() {
        mutex.withLock { _activeSession.value = null }
    }

    internal suspend fun getCurrentProfile(): User = mutex.withLock {
        val userId = checkNotNull(_activeSession.value?.userId)
        users.getValue(userId).profile
    }

    internal suspend fun updateCurrentProfile(user: User) = mutex.withLock {
        val userId = checkNotNull(_activeSession.value?.userId)
        val account = users.getValue(userId)
        val username = user.username.trim()
        val key = usernameKey(username)

        require(isValidUsername(username))
        require(user.displayName.isNotBlank())
        require(users.none { (id, other) -> id != userId && usernameKey(other.profile.username) == key })

        users[userId] = Account(
            account.profile.copy(username = username, displayName = user.displayName.trim()),
            account.password
        )
    }
}
