package com.pad.repitdoit

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_EMAIL
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_ID
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_PASSWORD
import com.pad.repitdoit.core.localdatabase.RepItDoItDatabase
import com.pad.repitdoit.core.localdatabase.testDb
import com.pad.repitdoit.core.utility.hashPassword
import com.pad.repitdoit.features.profile.data.repository.FakeProfileRepositoryImpl
import com.pad.repitdoit.features.session.data.repositories.FakeSessionRepositoryImpl
import com.pad.repitdoit.features.session.data.repositories.SessionRepositoryImpl
import com.pad.repitdoit.features.session.domain.model.RegistrationCredentials
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import com.pad.repitdoit.features.session.domain.repository.SessionRepository
import com.pad.repitdoit.features.session.domain.usecase.CreateUserUseCase
import com.pad.repitdoit.features.session.domain.usecase.LoginUseCase
import com.pad.repitdoit.features.session.presentation.AuthAction
import com.pad.repitdoit.features.session.presentation.AuthViewModel
import java.sql.SQLException
import java.util.Properties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SessionRepositoryTest {

    private val registration = RegistrationCredentials("Ana@Example.com", "ÁNA", "password123")

    @Test
    fun localRegistrationAndLogin() = runBlocking {
        withDatabase { db, _ ->
            val repository = SessionRepositoryImpl(db, Dispatchers.Unconfined)
            val userId = checkRegistrationAndLogin(repository)
            val user = db.userQueries.selectUserById(userId).executeAsOne()
            assertEquals("ÁNA", user.username)
            assertEquals(user.username, user.display_name)
            assertEquals("ana@example.com", user.email)
        }
    }

    @Test
    fun webRegistrationAndLoginKeepProfilesSeparate() = runBlocking {
        val repository = FakeSessionRepositoryImpl()
        val userId = checkRegistrationAndLogin(repository)
        val profile = FakeProfileRepositoryImpl(repository)
        repository.login(UserCredentials("ána", registration.password))
        assertEquals("ÁNA", profile.getProfile().displayName)
        assertEquals("ana@example.com", profile.getProfile().email)
        profile.updateUser(profile.getProfile().copy(displayName = "Ana updated"))
        repository.logout()

        assertEquals(LOCAL_TEST_USER_ID, repository.login(UserCredentials("test", LOCAL_TEST_USER_PASSWORD))?.userId)
        assertEquals(LOCAL_TEST_USER_EMAIL, profile.getProfile().email)
        repository.logout()
        assertEquals(LOCAL_TEST_USER_ID, repository.login(UserCredentials(LOCAL_TEST_USER_EMAIL, LOCAL_TEST_USER_PASSWORD))?.userId)
        repository.logout()
        assertEquals(userId, repository.login(UserCredentials("ana@example.com", registration.password))?.userId)
        assertEquals("Ana updated", profile.getProfile().displayName)
    }

    @Test
    fun registrationFormRequiresMatchingPasswords() {
        val repository = FakeSessionRepositoryImpl()
        val viewModel = AuthViewModel(CreateUserUseCase(repository), LoginUseCase(repository))
        viewModel.onAction(AuthAction.ShowRegister)
        viewModel.onAction(AuthAction.UsernameChanged(registration.username))
        viewModel.onAction(AuthAction.EmailChanged(registration.email))
        viewModel.onAction(AuthAction.PasswordChanged(registration.password))
        viewModel.onAction(AuthAction.Register)
        assertEquals("Completa todos los campos", viewModel.uiState.value.error)
        viewModel.onAction(AuthAction.RepeatPasswordChanged("different123"))
        viewModel.onAction(AuthAction.Register)
        assertEquals("Las contraseñas no coinciden", viewModel.uiState.value.error)
    }

    @Test
    fun databaseRejectsDuplicateIdentifiersAndMissingEmail() = runBlocking {
        withDatabase { db, _ ->
            val users = db.userQueries
            users.insertUser("1", "ÁNA", "ÁNA", null, "ana@example.com", "ána")
            assertFailsWith<SQLException> {
                users.insertUser("2", "other", "Other", null, "ANA@EXAMPLE.COM", "other")
            }
            assertFailsWith<SQLException> {
                users.insertUser("2", "ána", "ána", null, "other@example.com", "ána")
            }
            assertFailsWith<SQLException> {
                users.insertUser("2", "other", "Other", null, null, "other")
            }
            assertFailsWith<SQLException> {
                users.insertUser("2", "other@example.com", "Other", null, "other@example.com", "other@example.com")
            }
            users.insertUser("2", "other", "Other", null, "other@example.com", "other")
            assertFailsWith<SQLException> {
                users.updateUserProfile("ána", "ána", "Other", "2")
            }
        }
    }

    @Test
    fun migrationPreservesLegacyAccountsAndProgressAndAddsDemoEmailOnce() = runBlocking {
        withDatabase { db, driver ->
            val seed = testDb(db)
            seed.loadInitialDatabase()
            seed.seed()
            val demo = LOCAL_TEST_USER_ID
            val credential = db.userCredentialQueries.selectPasswordHashByUserId(demo).executeAsOne()
            db.workoutSessionQueries.insertWorkoutSession(
                "legacy-session", demo, "test-workout-001", "Legacy workout", null, 1, 2, "COMPLETED", null
            )
            val workouts = db.workoutQueries.selectWorkoutsByUser(demo).executeAsList()
            val plans = db.trainingPlanQueries.selectPlansByUser(demo).executeAsList()
            val history = db.workoutSessionQueries.selectWorkoutSessionsByUser(demo).executeAsList()
            val rewards = db.userRewardQueries.selectRewardsByUser(demo).executeAsList()
            val xp = db.userQueries.selectUserById(demo).executeAsOne().total_xp

            removeVersionSevenSchema(driver)
            val legacyNames = mapOf("upper" to "Légacy", "lower" to "légacy", "at" to "alias@example.com")
            val legacyHash = hashPassword("legacy123")
            for ((id, name) in legacyNames) {
                driver.execute(null, "INSERT INTO User (id, username, display_name) VALUES (?, ?, ?)", 3) {
                    bindString(0, id)
                    bindString(1, name)
                    bindString(2, name)
                }
                db.userCredentialQueries.insertUserCredential(id, legacyHash)
            }
            RepItDoItDatabase.Schema.migrate(driver, 6, RepItDoItDatabase.Schema.version)

            val repository = SessionRepositoryImpl(db, Dispatchers.Unconfined)
            for ((id, name) in legacyNames) {
                assertNull(db.userQueries.selectUserById(id).executeAsOne().email)
                assertEquals(id, repository.login(UserCredentials(name, "legacy123"))?.userId)
                repository.logout()
            }
            assertNull(repository.login(UserCredentials("LÉGACY", "legacy123")))
            assertFailsWith<IllegalArgumentException> {
                repository.createUser(registration.copy(email = "ALIAS@example.com"))
            }
            assertFailsWith<IllegalArgumentException> {
                repository.createUser(registration.copy(username = "LÉGACY"))
            }

            repeat(2) { seed.seed() }
            assertEquals(4, db.userQueries.selectAllUsers().executeAsList().size)
            assertEquals(LOCAL_TEST_USER_EMAIL, db.userQueries.selectUserById(demo).executeAsOne().email)
            assertEquals(credential, db.userCredentialQueries.selectPasswordHashByUserId(demo).executeAsOne())
            assertEquals(workouts, db.workoutQueries.selectWorkoutsByUser(demo).executeAsList())
            assertEquals(plans, db.trainingPlanQueries.selectPlansByUser(demo).executeAsList())
            assertEquals(history, db.workoutSessionQueries.selectWorkoutSessionsByUser(demo).executeAsList())
            assertEquals(rewards, db.userRewardQueries.selectRewardsByUser(demo).executeAsList())
            assertEquals(xp, db.userQueries.selectUserById(demo).executeAsOne().total_xp)
            for (identifier in listOf("TEST", LOCAL_TEST_USER_EMAIL)) {
                assertEquals(demo, repository.login(UserCredentials(identifier, LOCAL_TEST_USER_PASSWORD))?.userId)
                repository.logout()
            }
        }
    }

    @Test
    fun demoSeedKeepsIdentifiersAlreadyOwnedByAnotherAccount() = runBlocking {
        withDatabase { db, _ ->
            val owner = "existing-user"
            db.userQueries.insertUser(owner, "Test", "Existing user", null, LOCAL_TEST_USER_EMAIL, "test")

            val seed = testDb(db)
            seed.loadInitialDatabase()
            repeat(2) { seed.seed() }

            assertEquals(2, db.userQueries.selectAllUsers().executeAsList().size)
            assertEquals(owner, db.userQueries.selectUserByEmail(LOCAL_TEST_USER_EMAIL).executeAsOne().id)
            val demo = db.userQueries.selectUserById(LOCAL_TEST_USER_ID).executeAsOne()
            assertEquals("test-demo-1", demo.username)
            assertEquals("test+demo1@example.com", demo.email)
            val repository = SessionRepositoryImpl(db, Dispatchers.Unconfined)
            assertEquals(demo.id, repository.login(UserCredentials(demo.username, LOCAL_TEST_USER_PASSWORD))?.userId)
        }
    }

    private suspend fun checkRegistrationAndLogin(repository: SessionRepository): String {
        for (invalid in listOf(
            registration.copy(email = " "),
            registration.copy(username = " "),
            registration.copy(password = "        "),
            registration.copy(email = "ana@example"),
            registration.copy(email = "ana..name@example.com"),
            registration.copy(username = "ana@example.com"),
            registration.copy(password = "1234567")
        )) {
            assertFailsWith<IllegalArgumentException> { repository.createUser(invalid) }
        }

        repository.createUser(registration.copy(email = " Ana@Example.com ", username = " ÁNA "))
        assertFailsWith<IllegalArgumentException> {
            repository.createUser(registration.copy(email = "ANA@example.com", username = "Other"))
        }
        assertFailsWith<IllegalArgumentException> {
            repository.createUser(registration.copy(email = "other@example.com", username = "ána"))
        }
        assertNull(repository.login(UserCredentials("ana@example.com", "incorrect")))
        assertNull(repository.login(UserCredentials("missing", registration.password)))

        val byEmail = assertNotNull(repository.login(UserCredentials(" ANA@EXAMPLE.COM ", registration.password)))
        repository.logout()
        val byName = assertNotNull(repository.login(UserCredentials(" ána ", registration.password)))
        repository.logout()
        assertEquals(byEmail.userId, byName.userId)
        return byName.userId
    }

    private suspend fun withDatabase(block: suspend (RepItDoItDatabase, JdbcSqliteDriver) -> Unit) {
        val properties = Properties().apply { setProperty("foreign_keys", "true") }
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, properties).use { driver ->
            RepItDoItDatabase.Schema.create(driver)
            block(RepItDoItDatabase(driver), driver)
        }
    }
}
