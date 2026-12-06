package com.familyhub.app.data

import com.familyhub.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import java.util.UUID

/** The one connection to your Supabase project. */
object Supa {
    /** False in builds made without the project's URL and key (they can't sign in). */
    val isConfigured: Boolean =
        BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    @OptIn(ExperimentalSerializationApi::class)
    val client: SupabaseClient by lazy {
        createSupabaseClient(
            supabaseUrl = if (isConfigured) BuildConfig.SUPABASE_URL else "https://not-configured.supabase.co",
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY.ifBlank { "not-configured" },
        ) {
            // Rows come back with snake_case column names (family_id -> familyId).
            defaultSerializer = KotlinXSerializer(
                Json {
                    ignoreUnknownKeys = true
                    namingStrategy = JsonNamingStrategy.SnakeCase
                },
            )
            install(Auth)
            install(Postgrest)
            install(Realtime)
        }
    }
}

/** The signed-in person's id, once the saved session has loaded (for background work). */
suspend fun currentUserId(): String? {
    if (!Supa.isConfigured) return null
    val auth = Supa.client.auth
    auth.awaitInitialization()
    return auth.currentUserOrNull()?.id
}

/** The signed-in person's family, for background work. */
suspend fun currentFamilyId(): String? {
    val uid = currentUserId() ?: return null
    return runCatching {
        Supa.client.from("profiles").select { filter { eq("id", uid) } }.decodeSingleOrNull<ProfileRow>()?.familyId
    }.getOrNull()
}

/** Turns database errors into the plain message our functions raise ("No family found for code ..."). */
suspend fun <T> friendly(block: suspend () -> T): T = try {
    block()
} catch (e: RestException) {
    throw IllegalStateException(e.error.ifBlank { e.description ?: "Something went wrong" }, e)
}

/** A table to watch for changes, optionally only rows where [column] = [value]. */
data class Watch(val table: String, val column: String? = null, val value: String? = null)

/**
 * Live results: runs [fetch] now and again whenever a watched table changes
 * (Supabase Realtime). Failed fetches are retried after a few seconds, e.g.
 * when the phone is offline.
 */
fun <T> live(vararg watches: Watch, fetch: suspend () -> T): Flow<T> = channelFlow {
    val realtime = Supa.client.realtime
    val channel = realtime.channel("live-${UUID.randomUUID()}")
    val changes = watches.flatMap { w ->
        if (w.column != null && w.value != null) {
            listOf(
                channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = w.table
                    filter(w.column, FilterOperator.EQ, w.value)
                },
                // Deletes can't be filtered by column, so hear about all of them.
                channel.postgresChangeFlow<PostgresAction.Delete>(schema = "public") { table = w.table },
            )
        } else {
            listOf(channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = w.table })
        }
    }
    val poke = Channel<Unit>(Channel.CONFLATED)
    launch { changes.merge().collect { poke.trySend(Unit) } }
    runCatching { channel.subscribe() }
    poke.trySend(Unit)
    try {
        for (p in poke) {
            try {
                send(fetch())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                launch { delay(5_000); poke.trySend(Unit) }
            }
        }
    } finally {
        withContext(NonCancellable) { runCatching { realtime.removeChannel(channel) } }
    }
}

/** Re-reads every [everyMillis], for results that can't be watched (friend families' events). */
fun <T> polling(everyMillis: Long, fetch: suspend () -> T): Flow<T> = flow {
    while (true) {
        runCatching { fetch() }.onSuccess { emit(it) }
        delay(everyMillis)
    }
}
