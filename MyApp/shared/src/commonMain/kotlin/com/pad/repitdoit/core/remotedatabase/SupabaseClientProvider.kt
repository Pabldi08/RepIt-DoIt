package com.pad.repitdoit.core.remotedatabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.annotations.SupabaseExperimental
import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class SupabaseClientProvider(
    private val config: SupabaseConfig? = SupabaseConfig.loadOrNull()
) {
    private val mutex = Mutex()
    private var client: SupabaseClient? = null
    private var closed = false

    @OptIn(SupabaseInternal::class, SupabaseExperimental::class)
    suspend fun getOrNull(): SupabaseClient? = mutex.withLock {
        check(!closed) { "El proveedor de Supabase está cerrado" }

        val config = config ?: return@withLock null
        client ?: createSupabaseClient(
            supabaseUrl = config.projectUrl,
            supabaseKey = config.publishableKey
        ) {
            install(Auth) {
                autoLoadFromStorage = false
                autoSaveToStorage = false
                alwaysAutoRefresh = false
                enableLifecycleCallbacks = false
                autoSetupPlatform = false
                checkSessionOnRequest = false
                sessionManager = MemorySessionManager()
                codeVerifierCache = MemoryCodeVerifierCache()
            }
            install(Postgrest)
        }.also { client = it }
    }

    suspend fun close() = mutex.withLock {
        if (closed) return@withLock

        closed = true
        val clientToClose = client
        client = null

        withContext(NonCancellable) {
            clientToClose?.close()
        }
        Unit
    }
}
