package com.pad.repitdoit

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_ID
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USERNAME
import com.pad.repitdoit.core.localdatabase.LOCAL_TEST_USER_PASSWORD
import com.pad.repitdoit.di.AppContainer
import com.pad.repitdoit.di.DefaultAppContainer
import com.pad.repitdoit.features.session.domain.model.UserCredentials
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

// Prepara sesiones de usuario reutilizables para las pruebas.
private val demoCredentials = UserCredentials(LOCAL_TEST_USERNAME, LOCAL_TEST_USER_PASSWORD)

internal suspend fun AppContainer.loginAsDemoUser() {
    assertEquals(LOCAL_TEST_USER_ID, loginUseCase(demoCredentials)?.userId)
}

internal suspend fun signedInFakeContainer(): AppContainer {
    val container = DefaultAppContainer()
    assertNotNull(container.loginUseCase(demoCredentials))
    return container
}

internal fun removeVersionSevenSchema(driver: JdbcSqliteDriver) {
    driver.execute(null, "DROP TRIGGER User_auth_insert", 0)
    driver.execute(null, "DROP TRIGGER User_auth_username_update", 0)
    driver.execute(null, "DROP TRIGGER User_auth_email_update", 0)
    driver.execute(null, "DROP INDEX User_email_nocase", 0)
    driver.execute(null, "DROP INDEX User_username_key", 0)
    driver.execute(null, "DROP INDEX User_username_nocase", 0)
    driver.execute(null, "ALTER TABLE User DROP COLUMN email", 0)
    driver.execute(null, "ALTER TABLE User DROP COLUMN username_key", 0)
}
