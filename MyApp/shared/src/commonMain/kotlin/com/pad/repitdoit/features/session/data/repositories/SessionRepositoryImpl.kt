
package com.pad.repitdoit.features.session.data.repositories

import com.pad.repitdoit.core.localdatabase.RepItDoItDatabase
import com.pad.repitdoit.core.utility.generateId
import com.pad.repitdoit.core.utility.hashPassword
import com.pad.repitdoit.core.utility.matchesPassword
import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.Session
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import com.pad.repitdoit.features.session.domain.model.usernameKey
import com.pad.repitdoit.features.session.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

private const val LOCAL_SESSION_DEVICE_ID = "repitdoit:local-installation"

// Implementa el acceso a las operaciones de autenticación y sesión para la aplicación.
class SessionRepositoryImpl(
    private val db: RepItDoItDatabase,
    private val dispatcher: CoroutineDispatcher
) : SessionRepository {

    private val sessionMutex = Mutex()
    private val _activeSession = MutableStateFlow<Session?>(null)

    override val activeSession: StateFlow<Session?> =
        _activeSession.asStateFlow()

    override suspend fun restoreSession(): Unit = withContext(dispatcher) {
        sessionMutex.withLock {
            if (_activeSession.value != null) return@withLock

            val queries = db.userSessionQueries
            _activeSession.value = db.transactionWithResult {
                val rows = queries.selectRecoverableUserSessions(LOCAL_SESSION_DEVICE_ID).executeAsList()
                if (rows.isEmpty()) return@transactionWithResult null

                val row = rows.singleOrNull()
                if (row == null || row.existing_user_id == null || row.id.isBlank() ||
                    row.user_id.isBlank() || row.expires_at != null
                ) {
                    queries.deleteRecoverableUserSessions(LOCAL_SESSION_DEVICE_ID)
                    return@transactionWithResult null
                }
                Session(id = row.id, userId = row.user_id)
            }
        }
    }

    override suspend fun createUser(
        userCredentials: RegistrationCredentials
    ): Unit = withContext(dispatcher) {
        val account = userCredentials.normalized()
        account.validationError()?.let { throw IllegalArgumentException(it) }

        val userId = generateId()
        val key = usernameKey(account.username)
        val passwordHash = withContext(Dispatchers.Default) {
            hashPassword(account.password)
        }

        // Guarda la cuenta y el hash de la contraseña en la misma transacción.
        db.transaction {
            val users = db.userQueries
            val legacyNames = users.selectLegacyUsernames().executeAsList()
            require(users.selectUserByUsernameKey(key).executeAsOneOrNull() == null &&
                legacyNames.none { usernameKey(it.username) == key }
            ) { "El nombre público ya está en uso" }

            require(users.selectUserByEmail(account.email).executeAsOneOrNull() == null &&
                legacyNames.none { usernameKey(it.username) == usernameKey(account.email) }
            ) { "El correo electrónico ya está en uso" }

            users.insertUser(
                id = userId,
                username = account.username,
                display_name = account.username,
                last_synced_at = null,
                email = account.email,
                username_key = key
            )

            db.userCredentialQueries.insertUserCredential(
                user_id = userId,
                password_hash = passwordHash
            )
        }
    }

    // Recupera las credenciales guardadas y comprueba la contraseña antes de devolver el identificador.
    private suspend fun getVerifiedUserId(
        userCredentials: UserCredentials
    ): String? {

        val credentials = db.transactionWithResult<Pair<String, String>?> {

            val userId = findUserId(userCredentials.identifier.trim())
                ?: return@transactionWithResult null

            val passwordHash = db.userCredentialQueries
                .selectPasswordHashByUserId(userId)
                .executeAsOneOrNull()
                ?: return@transactionWithResult null

            Pair(userId, passwordHash)
        } ?: return null

        val (userId, passwordHash) = credentials

        val isValid = withContext(Dispatchers.Default) {
            matchesPassword(
                userCredentials.password,
                passwordHash
            )
        }

        return if (isValid) userId else null
    }

    private fun findUserId(identifier: String): String? {
        val users = db.userQueries

        // Una coincidencia exacta conserva el acceso de los nombres antiguos en conflicto.
        users.selectUserByUsername(identifier).executeAsOneOrNull()?.let { return it.id }

        val key = usernameKey(identifier)
        val registeredUser = if ('@' in identifier) {
            users.selectUserByEmail(identifier.lowercase()).executeAsOneOrNull()
        } else {
            users.selectUserByUsernameKey(key).executeAsOneOrNull()
        }
        if (registeredUser != null) return registeredUser.id

        // Si hay varios nombres antiguos equivalentes, se exige la escritura exacta.
        return users.selectLegacyUsernames().executeAsList()
            .singleOrNull { usernameKey(it.username) == key }?.id
    }

    override suspend fun verifyUser(
        userCredentials: UserCredentials
    ): Boolean = withContext(dispatcher) {
        getVerifiedUserId(userCredentials) != null
    }

    override suspend fun login(
        userCredentials: UserCredentials
    ): Session? = withContext(dispatcher) {

        sessionMutex.withLock {
            check(_activeSession.value == null) {
                "Ya existe una sesión activa"
            }

            val userId = getVerifiedUserId(userCredentials) ?: return@withLock null
            val session = Session(id = generateId(), userId = userId)
            val queries = db.userSessionQueries

            db.transaction {
                queries.deleteRecoverableUserSessions(LOCAL_SESSION_DEVICE_ID)
                queries.insertUserSession(
                    id = session.id,
                    user_id = session.userId,
                    device_id = LOCAL_SESSION_DEVICE_ID,
                    created_at = Clock.System.now().toEpochMilliseconds(),
                    expires_at = null
                )
            }

            _activeSession.value = session
            session
        }
    }

    override suspend fun logout(): Unit = withContext(dispatcher) {
        sessionMutex.withLock {
            db.userSessionQueries.deleteRecoverableUserSessions(LOCAL_SESSION_DEVICE_ID)
            _activeSession.value = null
        }
    }
}
