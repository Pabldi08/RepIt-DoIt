package com.pad.repitdoit.features.catalogue.data.repository

import com.pad.repitdoit.core.localdatabase.RepItDoItDatabase
import com.pad.repitdoit.core.localdatabase.testDb
import com.pad.repitdoit.core.remotedatabase.SupabaseClientProvider
import com.pad.repitdoit.features.catalogue.domain.model.Exercise
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.sun.net.httpserver.HttpServer
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue

class RemoteCatalogueRepositoryTest {
    @Test
    fun catalogueMatchesSqliteAndPreservesFields() = runBlocking {
        withLocalCatalogue { _, local ->
            withResponse(200, "[$activeOneJson,$activeTwoJson]") { remote, requests ->
                val exercises = remote.getExercises()
                assertEquals(listOf(activeOne, activeTwo), exercises)
                assertEquals(local.getExercises(), exercises)
                assertEquals(
                    mapOf("select" to columns, "is_active" to "eq.true", "order" to "name.asc"),
                    requests.remove().parameters
                )
            }
        }
    }

    @Test
    fun equipmentLookupMatchesActiveSubsetOfSqlite() = runBlocking {
        withLocalCatalogue { _, local ->
            withResponse(200, "[$activeOneJson]") { remote, requests ->
                val localMatches = local.getExercisesByMachine(machineId)
                assertEquals(
                    setOf(activeOne.id, inactive.id),
                    localMatches.map { it.id }.toSet()
                )
                val activeIds = local.getExercises().map { it.id }.toSet()
                assertEquals(
                    localMatches.filter { it.id in activeIds }.toSet(),
                    remote.getExercisesByMachine(machineId).toSet()
                )
                assertEquals(
                    mapOf(
                        "select" to "$columns,exercise_equipment!inner()",
                        "exercise_equipment.equipment_id" to "eq.$machineId",
                        "is_active" to "eq.true"
                    ),
                    requests.remove().parameters
                )
            }
        }
    }

    @Test
    fun emptyResponsesReturnEmptyLists() = runBlocking {
        withResponse(200, "[]") { remote, _ ->
            assertEquals(emptyList(), remote.getExercises())
            assertEquals(emptyList(), remote.getExercisesByMachine(machineId))
        }
    }

    @Test
    fun transportFailurePropagates() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val client = createSupabaseClient("http://127.0.0.1:$port", "sb_publishable_test") {
            install(Postgrest)
        }
        try {
            assertFailsWith<HttpRequestException> {
                withTimeout(5_000) { RemoteCatalogueRepositoryImpl(client).getExercises() }
            }
        } finally {
            client.close()
        }
        Unit
    }

    @Test
    fun authorizationFailuresPropagate() = runBlocking {
        for (status in listOf(401, 403)) {
            withResponse(status, """{"code":"42501","message":"Permission denied"}""") { remote, _ ->
                assertEquals(status, assertFailsWith<RestException> { remote.getExercises() }.statusCode)
                assertEquals(
                    status,
                    assertFailsWith<RestException> { remote.getExercisesByMachine(machineId) }.statusCode
                )
            }
        }
    }

    @Test
    fun deployedCatalogueMatchesSqliteSeed() = runBlocking {
        assumeTrue(
            "La prueba real requiere REPITDOIT_TEST_CATALOGUE_LIVE=true",
            System.getenv("REPITDOIT_TEST_CATALOGUE_LIVE") == "true"
        )
        val provider = SupabaseClientProvider()
        try {
            val client = assertNotNull(provider.getOrNull())
            val accountEmail = System.getenv("REPITDOIT_TEST_CATALOGUE_EMAIL")
            val accountPassword = System.getenv("REPITDOIT_TEST_CATALOGUE_PASSWORD")
            if (accountEmail != null || accountPassword != null) {
                client.auth.signInWith(Email) {
                    email = checkNotNull(accountEmail)
                    password = checkNotNull(accountPassword)
                }
            }

            val remote = RemoteCatalogueRepositoryImpl(client)
            withDatabase { db ->
                testDb(db).loadInitialDatabase()
                val local = CatalogueRepositoryImpl(db, Dispatchers.IO)
                val localCatalogue = local.getExercises()
                val activeIds = localCatalogue.map { it.id }.toSet()
                assertSameExercises(localCatalogue, remote.getExercises(), "Catálogo general")

                for (equipment in db.equipmentQueries.selectAllEquipment().executeAsList()) {
                    val expected = local.getExercisesByMachine(equipment.id).filter { it.id in activeIds }
                    assertSameExercises(expected, remote.getExercisesByMachine(equipment.id), equipment.id)
                }
            }
        } finally {
            provider.close()
        }
    }

    private fun assertSameExercises(expected: List<Exercise>, actual: List<Exercise>, context: String) {
        val expectedById = expected.associateBy { it.id }
        val actualById = actual.associateBy { it.id }
        val missing = expectedById.keys - actualById.keys
        val extra = actualById.keys - expectedById.keys
        val different = (expectedById.keys intersect actualById.keys).filter {
            expectedById[it] != actualById[it]
        }
        assertEquals(
            expected.sortedBy { it.id }, actual.sortedBy { it.id },
            "$context. IDs ausentes: $missing. IDs extra: $extra. Campos distintos: $different."
        )
    }

    private suspend fun withLocalCatalogue(
        block: suspend (RepItDoItDatabase, CatalogueRepositoryImpl) -> Unit
    ) = withDatabase { db ->
        db.equipmentQueries.insertEquipment(machineId, "Equipo A", null, 1, 0)
        db.equipmentQueries.insertEquipment(otherMachineId, "Equipo B", null, 1, 0)
        for (exercise in listOf(activeOne, activeTwo, inactive)) {
            db.exerciseQueries.insertExercise(
                exercise.id, exercise.name, exercise.description, exercise.image,
                null, if (exercise == inactive) 0 else 1, 0
            )
        }
        db.exerciseEquipmentQueries.insertExerciseEquipment(activeOne.id, machineId)
        db.exerciseEquipmentQueries.insertExerciseEquipment(inactive.id, machineId)
        db.exerciseEquipmentQueries.insertExerciseEquipment(activeTwo.id, otherMachineId)
        block(db, CatalogueRepositoryImpl(db, Dispatchers.IO))
    }

    private suspend fun withDatabase(block: suspend (RepItDoItDatabase) -> Unit) {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            driver.execute(null, "PRAGMA foreign_keys = ON", 0)
            RepItDoItDatabase.Schema.create(driver)
            block(RepItDoItDatabase(driver))
        }
    }

    private data class CatalogueRequest(val parameters: Map<String, String>)

    private suspend fun withResponse(
        status: Int,
        json: String,
        block: suspend (RemoteCatalogueRepositoryImpl, LinkedBlockingQueue<CatalogueRequest>) -> Unit
    ) {
        val requests = LinkedBlockingQueue<CatalogueRequest>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/rest/v1/exercise") { exchange ->
            val parameters = exchange.requestURI.rawQuery.orEmpty()
                .split('&')
                .filter { it.isNotEmpty() }
                .associate { parameter ->
                    URLDecoder.decode(parameter.substringBefore('='), Charsets.UTF_8) to
                        URLDecoder.decode(parameter.substringAfter('='), Charsets.UTF_8)
                }
            requests.add(CatalogueRequest(parameters))
            val body = json.encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val client = createSupabaseClient(
                "http://127.0.0.1:${server.address.port}", "sb_publishable_test"
            ) {
                install(Postgrest)
            }
            try {
                withTimeout(10_000) { block(RemoteCatalogueRepositoryImpl(client), requests) }
            } finally {
                client.close()
            }
        } finally {
            server.stop(0)
        }
    }

    private companion object {
        const val columns = "id,name,description,image_url"
        const val machineId = "00000000-0000-4000-8000-000000000001"
        const val otherMachineId = "00000000-0000-4000-8000-000000000002"
        val activeOne = Exercise(
            "00000000-0000-4000-8000-000000000003", "Apertura", "Ejercicio de prueba", "exercise_image"
        )
        val activeTwo = Exercise("00000000-0000-4000-8000-000000000004", "Remo", null)
        val inactive = Exercise("00000000-0000-4000-8000-000000000005", "Press", null)
        val activeOneJson = """
            {"id":"${activeOne.id}","name":"Apertura","description":"Ejercicio de prueba","image_url":"exercise_image"}
        """.trimIndent()
        val activeTwoJson = """
            {"id":"${activeTwo.id}","name":"Remo","description":null,"image_url":null}
        """.trimIndent()
    }
}
