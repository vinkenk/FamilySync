package com.familyhub.app.data

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transform
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** The signed-in account. */
data class AuthUser(val uid: String, val email: String?, val displayName: String?)

/** Thrown after sign-up when Supabase wants the email address confirmed first. */
class ConfirmEmailException(email: String) :
    Exception("Almost done! We sent a link to $email. Open it, then sign in here.")

class AuthRepository {
    private val auth get() = Supa.client.auth

    /** The signed-in person, or null when signed out. Waits while the saved session loads. */
    fun authState(): Flow<AuthUser?> {
        if (!Supa.isConfigured) return flowOf(null)
        return auth.sessionStatus.transform { status ->
            when (status) {
                is SessionStatus.Authenticated -> emit(status.session.user?.toAuthUser())
                is SessionStatus.NotAuthenticated -> emit(null)
                // Offline and the token couldn't be refreshed: still the same person.
                is SessionStatus.RefreshFailure -> emit(auth.currentUserOrNull()?.toAuthUser())
                is SessionStatus.Initializing -> Unit
            }
        }.distinctUntilChanged()
    }

    private fun UserInfo.toAuthUser() = AuthUser(
        uid = id,
        email = email,
        displayName = userMetadata?.get("name")?.jsonPrimitive?.contentOrNull,
    )

    suspend fun signIn(email: String, password: String) = friendly {
        auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    /** Creates the account; throws [ConfirmEmailException] if the email must be confirmed first. */
    suspend fun signUp(name: String, email: String, password: String) = friendly {
        auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("name", name.trim()) }
        }
        if (auth.currentSessionOrNull() == null) throw ConfirmEmailException(email.trim())
    }

    suspend fun sendPasswordReset(email: String) = friendly {
        auth.resetPasswordForEmail(email.trim())
    }

    suspend fun signOut() {
        runCatching { auth.signOut() }
    }

    /** Deletes this account and its personal data for good (see delete_my_account in schema.sql). */
    suspend fun deleteAccount() {
        friendly { Supa.client.postgrest.rpc("delete_my_account") }
        // The account is gone, so only the copy of the sign-in on this phone is left to clear.
        runCatching { auth.clearSession() }
    }
}
