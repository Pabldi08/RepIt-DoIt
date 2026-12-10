package com.pad.repitdoit

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewmodel.initializer
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_EMAIL
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_ID
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_PASSWORD
import com.pad.repitdoit.core.localdatabase.RepItDoItDatabase
import com.pad.repitdoit.core.localdatabase.testDb
import com.pad.repitdoit.di.DefaultAppContainer
import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import com.pad.repitdoit.features.session.presentation.AuthAction
import com.pad.repitdoit.features.session.presentation.AuthViewModel
import java.nio.file.Files
import java.sql.DriverManager
import java.sql.SQLException
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalSessionPersistenceTest {
    private val marker = "repitdoit:local-installation"
    private val demoCredentials = UserCredentials(LOCAL_TEST_USER_EMAIL, LOCAL_TEST_USER_PASSWORD)
    private val other = RegistrationCredentials("other@example.com", "Other", "other1234")

    @Test
    fun restoresDiskSessionAndKeepsUserDataAfterLogoutAndAccountSwitch() = runBlocking {
        withDatabaseFile { url ->
            val firstSession = openDatabase(url).use { driver ->
                val db = RepItDoItDatabase(driver)
                testDb(db).apply { loadInitialDatabase(); seed() }
                val container = DefaultAppContainer(db, Dispatchers.IO)
                container.restoreSessionUseCase()
                assertNull(container.getCurrentSessionUseCase().value)
                db.workoutSessionQueries.insertWorkoutSession(
                    "demo-history", LOCAL_TEST_USER_ID, "test-workout-001",
                    "Demo workout", null, 1, 2, "COMPLETED", null
                )
                val session = assertNotNull(container.loginUseCase(demoCredentials))
                assertEquals(LOCAL_TEST_USER_ID, session.userId)
                val row = db.userSessionQueries.selectUserSessionById(session.id, session.userId).executeAsOne()
                assertEquals(marker, row.device_id)
                assertNull(row.expires_at)
                assertTrue(row.created_at > 0)

                // Una fila histórica, aunque tenga una fecha más reciente, no es recuperable.
                db.userSessionQueries.insertUserSession("old-metadata", session.userId, null, Long.MAX_VALUE, null)
                driver.execute(null, "UPDATE UserSession SET created_at = 0 WHERE device_id IS NOT NULL", 0)
                session
            }

            val secondSession = openDatabase(url).use { driver ->
                val db = RepItDoItDatabase(driver)
                val container = DefaultAppContainer(db, Dispatchers.IO)
                container.restoreSessionUseCase()
                assertEquals(firstSession, container.getCurrentSessionUseCase().value)
                assertEquals(LOCAL_TEST_USER_EMAIL, container.getProfileUseCase().email)
                val plans = container.getUsersTrainingPlansUseCase()
                val workouts = container.getUsersWorkoutsUseCase()
                val xp = container.getTotalXpUseCase()
                val history = db.workoutSessionQueries.selectWorkoutSessionsByUser(firstSession.userId).executeAsList()
                val rewards = db.userRewardQueries.selectRewardsByUser(firstSession.userId).executeAsList()
                assertTrue(plans.isNotEmpty())
                assertTrue(workouts.isNotEmpty())
                assertTrue(history.isNotEmpty())

                container.logoutUseCase()
                assertNull(container.getCurrentSessionUseCase().value)
                assertTrue(db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsList().isEmpty())
                assertEquals(history, db.workoutSessionQueries.selectWorkoutSessionsByUser(firstSession.userId).executeAsList())
                assertEquals(rewards, db.userRewardQueries.selectRewardsByUser(firstSession.userId).executeAsList())
                assertEquals(xp, db.userQueries.selectUserById(firstSession.userId).executeAsOne().total_xp)

                val restarted = DefaultAppContainer(db, Dispatchers.IO)
                restarted.restoreSessionUseCase()
                assertNull(restarted.getCurrentSessionUseCase().value)
                restarted.createUserUseCase(other)
                val session = assertNotNull(restarted.loginUseCase(UserCredentials("OTHER", other.password)))
                assertEquals(other.email, restarted.getProfileUseCase().email)
                assertTrue(restarted.getUsersTrainingPlansUseCase().isEmpty())
                assertTrue(restarted.getUsersWorkoutsUseCase().isEmpty())
                assertEquals(0L, restarted.getTotalXpUseCase())

                val relogin = DefaultAppContainer(db, Dispatchers.IO)
                assertNull(relogin.loginUseCase(demoCredentials.copy(password = "incorrect")))
                assertEquals(session.id, db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsOne().id)
                val replacement = assertNotNull(relogin.loginUseCase(UserCredentials("test", LOCAL_TEST_USER_PASSWORD)))
                assertEquals(plans, relogin.getUsersTrainingPlansUseCase())
                assertEquals(workouts, relogin.getUsersWorkoutsUseCase())
                assertEquals(replacement.id, db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsOne().id)
                assertNotNull(db.userSessionQueries.selectUserSessionById("old-metadata", firstSession.userId).executeAsOneOrNull())
                replacement
            }

            openDatabase(url).use { driver ->
                val container = DefaultAppContainer(RepItDoItDatabase(driver), Dispatchers.IO)
                container.restoreSessionUseCase()
                assertEquals(secondSession, container.getCurrentSessionUseCase().value)
                container.logoutUseCase()
            }
            openDatabase(url).use { driver ->
                val container = DefaultAppContainer(RepItDoItDatabase(driver), Dispatchers.IO)
                container.restoreSessionUseCase()
                assertNull(container.getCurrentSessionUseCase().value)
            }
        }
    }

    @Test
    fun restoresSessionCreatedByAutomaticLoginAfterRegistration() = runBlocking {
        withDatabaseFile { url ->
            val registeredSession = openDatabase(url).use { driver ->
                val container = DefaultAppContainer(RepItDoItDatabase(driver), Dispatchers.IO)
                val store = ViewModelStore()
                try {
                    val viewModel = ViewModelProvider.create(store, viewModelFactory {
                        initializer {
                            AuthViewModel(container.createUserUseCase, container.loginUseCase)
                        }
                    })[AuthViewModel::class]
                    viewModel.onAction(AuthAction.ShowRegister)
                    viewModel.onAction(AuthAction.UsernameChanged(other.username))
                    viewModel.onAction(AuthAction.EmailChanged(other.email))
                    viewModel.onAction(AuthAction.PasswordChanged(other.password))
                    viewModel.onAction(AuthAction.RepeatPasswordChanged(other.password))
                    viewModel.onAction(AuthAction.Register)

                    withTimeout(10_000) {
                        container.getCurrentSessionUseCase().filterNotNull().first()
                    }
                } finally {
                    store.clear()
                }
            }

            openDatabase(url).use { driver ->
                val reopened = DefaultAppContainer(RepItDoItDatabase(driver), Dispatchers.IO)
                reopened.restoreSessionUseCase()
                assertEquals(registeredSession, reopened.getCurrentSessionUseCase().value)
                assertEquals(other.email, reopened.getProfileUseCase().email)
            }
        }
    }

    @Test
    fun discardsOrphanedMalformedAndAmbiguousRows() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            // Las conexiones de la app habilitan las claves foráneas. La fixture permite simular una fila huérfana.
            driver.execute(null, "PRAGMA foreign_keys = OFF", 0)
            RepItDoItDatabase.Schema.create(driver)
            val db = RepItDoItDatabase(driver)
            val sessions = db.userSessionQueries
            db.userQueries.insertUser("user", "user", "User", null, "user@example.com", "user")
            sessions.insertUserSession("untagged", "user", null, 0, null)

            val invalidRows = listOf(
                listOf(Triple("orphan", "missing", null)),
                listOf(Triple("   ", "user", null)),
                listOf(Triple("expiring", "user", 1L)),
                listOf(Triple("first", "user", null), Triple("second", "user", null))
            )
            for (rows in invalidRows) {
                for ((id, userId, expiry) in rows) {
                    sessions.insertUserSession(id, userId, marker, 0, expiry)
                }
                val container = DefaultAppContainer(db, Dispatchers.Unconfined)
                container.restoreSessionUseCase()
                assertNull(container.getCurrentSessionUseCase().value)
                assertTrue(sessions.selectRecoverableUserSessions(marker).executeAsList().isEmpty())
                assertNotNull(sessions.selectUserSessionById("untagged", "user").executeAsOneOrNull())
            }
        }
    }

    @Test
    fun temporaryReadErrorLeavesStoredSessionAndAllowsRetry() = runBlocking {
        withDatabaseFile { url ->
            val session = openDatabase(url).use { driver ->
                val db = RepItDoItDatabase(driver)
                testDb(db).apply { loadInitialDatabase(); seed() }
                assertNotNull(DefaultAppContainer(db, Dispatchers.Unconfined).loginUseCase(demoCredentials))
            }
            openDatabase(url).use { reader ->
                val container = DefaultAppContainer(RepItDoItDatabase(reader), Dispatchers.Unconfined)
                DriverManager.getConnection(url).use { writer ->
                    writer.createStatement().use { statement ->
                        statement.execute("BEGIN EXCLUSIVE")
                        try {
                            assertFailsWith<SQLException> { container.restoreSessionUseCase() }
                            assertNull(container.getCurrentSessionUseCase().value)
                        } finally {
                            statement.execute("ROLLBACK")
                        }
                    }
                }
                container.restoreSessionUseCase()
                assertEquals(session, container.getCurrentSessionUseCase().value)
                container.logoutUseCase()

                // La comprobación de arranque ya terminó para este contenedor.
                val db = RepItDoItDatabase(reader)
                db.userSessionQueries.insertUserSession("later", session.userId, marker, 0, null)
                container.restoreSessionUseCase()
                assertNull(container.getCurrentSessionUseCase().value)
            }
        }
    }

    @Test
    fun failedReplacementRollsBackAndFailedLogoutKeepsSessionActive() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            RepItDoItDatabase.Schema.create(driver)
            val db = RepItDoItDatabase(driver)
            testDb(db).apply { loadInitialDatabase(); seed() }
            val container = DefaultAppContainer(db, Dispatchers.Unconfined)
            val first = assertNotNull(container.loginUseCase(demoCredentials))

            driver.execute(null, """
                CREATE TRIGGER reject_session_insert BEFORE INSERT ON UserSession
                BEGIN SELECT RAISE(ABORT, 'Insert failed'); END
            """.trimIndent(), 0)
            val otherContainer = DefaultAppContainer(db, Dispatchers.Unconfined)
            assertFailsWith<SQLException> { otherContainer.loginUseCase(demoCredentials) }
            assertNull(otherContainer.getCurrentSessionUseCase().value)
            assertEquals(first.id, db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsOne().id)
            driver.execute(null, "DROP TRIGGER reject_session_insert", 0)

            driver.execute(null, """
                CREATE TRIGGER reject_session_delete BEFORE DELETE ON UserSession
                BEGIN SELECT RAISE(ABORT, 'Delete failed'); END
            """.trimIndent(), 0)
            assertFailsWith<SQLException> { container.logoutUseCase() }
            assertEquals(first, container.getCurrentSessionUseCase().value)
            assertEquals(first.id, db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsOne().id)
            driver.execute(null, "DROP TRIGGER reject_session_delete", 0)

            container.logoutUseCase()
            assertNull(container.getCurrentSessionUseCase().value)
            assertTrue(db.userSessionQueries.selectRecoverableUserSessions(marker).executeAsList().isEmpty())
        }
    }

    @Test
    fun fakeSessionRemainsInMemoryForItsContainer() = runBlocking {
        val container = DefaultAppContainer()
        container.restoreSessionUseCase()
        assertNull(container.getCurrentSessionUseCase().value)
        val session = assertNotNull(container.loginUseCase(demoCredentials))
        container.restoreSessionUseCase()
        assertEquals(session, container.getCurrentSessionUseCase().value)

        val reloaded = DefaultAppContainer()
        reloaded.restoreSessionUseCase()
        assertNull(reloaded.getCurrentSessionUseCase().value)
        container.logoutUseCase()
        assertNull(container.getCurrentSessionUseCase().value)
    }

    private fun openDatabase(url: String): JdbcSqliteDriver = JdbcSqliteDriver(
        url,
        Properties().apply {
            setProperty("foreign_keys", "true")
            setProperty("busy_timeout", "0")
        },
        RepItDoItDatabase.Schema
    )

    private suspend fun withDatabaseFile(block: suspend (String) -> Unit) {
        val path = Files.createTempFile("repitdoit-session-", ".db")
        try {
            block("jdbc:sqlite:${path.toAbsolutePath()}")
        } finally {
            Files.deleteIfExists(path)
        }
    }
}
