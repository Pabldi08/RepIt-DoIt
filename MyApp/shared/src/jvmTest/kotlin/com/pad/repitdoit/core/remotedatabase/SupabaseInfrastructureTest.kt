package com.pad.repitdoit.core.remotedatabase

import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import java.net.ConnectException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue

class SupabaseInfrastructureTest {
    @Test
    fun createsAndReusesClientWithAuthAndPostgrest() = runBlocking {
        val provider = SupabaseClientProvider()
        try {
            val first = async { provider.getOrNull() }
            val second = async { provider.getOrNull() }
            val client = assertNotNull(first.await())
            assertSame(client, second.await())
            assertNotNull(client.auth)
            assertNotNull(client.postgrest)
        } finally {
            provider.close()
        }
        provider.close()
        assertFailsWith<IllegalStateException> { provider.getOrNull() }
        Unit
    }

    @Test
    fun returnsNullWithoutConfiguration() = runBlocking {
        val provider = SupabaseClientProvider(config = null)
        try {
            assertNull(provider.getOrNull())
        } finally {
            provider.close()
        }
    }

    @Test
    fun failsWhenNoServiceIsListening() = runBlocking {
        val loopback = InetAddress.getByName("127.0.0.1")
        val port = ServerSocket(0, 1, loopback).use { it.localPort }
        HttpClient(CIO).use { client ->
            assertFailsWith<ConnectException> {
                withTimeout(5_000) { client.get("http://127.0.0.1:$port/") }
            }
        }
        Unit
    }

    @Test
    @OptIn(SupabaseInternal::class)
    fun projectAcceptsConfiguredKeyAndRejectsInvalidKey() = runBlocking {
        assumeTrue(
            "La prueba real requiere REPITDOIT_TEST_SUPABASE_LIVE=true",
            System.getenv("REPITDOIT_TEST_SUPABASE_LIVE") == "true"
        )

        val config = assertNotNull(SupabaseConfig.loadOrNull())
        val healthUrl = "${config.projectUrl.trimEnd('/')}/auth/v1/health"
        val provider = SupabaseClientProvider(config)
        try {
            val client = assertNotNull(provider.getOrNull())
            val status = withTimeout(15_000) {
                client.httpClient.request(healthUrl) {}.status
            }
            assertEquals(HttpStatusCode.OK, status)
        } finally {
            provider.close()
        }

        val invalidClient = createSupabaseClient(
            supabaseUrl = config.projectUrl,
            supabaseKey = "sb_publishable_invalid_test_key"
        ) {}
        try {
            val status = withTimeout(15_000) {
                invalidClient.httpClient.request(healthUrl) {}.status
            }
            assertEquals(HttpStatusCode.Unauthorized, status)
        } finally {
            invalidClient.close()
        }
    }
}
