
package com.pad.repitdoit.features.profile.data.repository

import com.pad.repitdoit.core.localdatabase.RepItDoItDatabase
import com.pad.repitdoit.features.profile.domain.model.User
import com.pad.repitdoit.features.profile.domain.repository.ProfileRepository
import com.pad.repitdoit.features.session.domain.model.isValidUsername
import com.pad.repitdoit.features.session.domain.model.usernameKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

// Implementa el acceso a los datos del perfil para la aplicación.
class ProfileRepositoryImpl(
    private val db: RepItDoItDatabase,
    private val dispatcher: CoroutineDispatcher,
    private val currentUserId: () -> String?
) : ProfileRepository {

    override suspend fun getProfile(): User =
        withContext(dispatcher) {

            val userId = checkNotNull(currentUserId()) {
                "No hay ninguna sesión activa"
            }

            val row = db.userQueries
                .selectUserById(userId)
                .executeAsOne()

            User(
                username = row.username,
                displayName = row.display_name,
                email = row.email
            )
        }

    override suspend fun updateUser(user: User): Unit =
        withContext(dispatcher) {

            val userId = checkNotNull(currentUserId()) {
                "No hay ninguna sesión activa"
            }

            db.transaction {
                val users = db.userQueries
                val current = users.selectUserById(userId).executeAsOne()
                val username = user.username.trim()
                val key = if (username == current.username) {
                    current.username_key
                } else {
                    require(isValidUsername(username))
                    usernameKey(username).also { key ->
                        require(users.selectLegacyUsernames().executeAsList().none {
                            it.id != userId && usernameKey(it.username) == key
                        }) { "El nombre público ya está en uso" }
                    }
                }

                users.updateUserProfile(
                    username = username,
                    username_key = key,
                    display_name = user.displayName.trim(),
                    id = userId
                )
            }
        }
}
