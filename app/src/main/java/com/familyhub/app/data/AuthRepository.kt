package com.familyhub.app.data

import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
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

/** Thrown when the email address still needs confirming with the code we emailed. */
class ConfirmEmailException(email: String) :
    Exception("Almost done! We emailed a code to $email. Type it in below.")

/**
 * Turns Supabase sign-in errors into plain words. An unconfirmed email becomes
 * [ConfirmEmailException] so the screen can ask for the code.
 */
private suspend fun <T> authFriendly(email: String, block: suspend () -> T): T = try {
    block()
} catch (e: AuthRestException) {
    throw when (e.errorCode) {
        AuthErrorCode.EmailNotConfirmed -> ConfirmEmailException(email)
        AuthErrorCode.InvalidCredentials -> IllegalStateException("Wrong email or password.")
        AuthErrorCode.OtpExpired -> IllegalStateException("That code is wrong or has expired. Tap \"Send a new code\".")
        AuthErrorCode.WeakPassword -> IllegalStateException("Please pick a stronger password.")
        AuthErrorCode.UserAlreadyExists, AuthErrorCode.EmailExists ->
            IllegalStateException("There's already an account with this email. Try signing in.")
        AuthErrorCode.OverEmailSendRateLimit, AuthErrorCode.OverRequestRateLimit ->
            IllegalStateException("Too many tries. Please wait a few minutes and try again.")
        else -> IllegalStateException(e.errorDescription.ifBlank { "Something went wrong" }, e)
    }
}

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

    suspend fun signIn(email: String, password: String) = authFriendly(email.trim()) {
        auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    /**
     * Signs in (or creates the account) with a Google ID token from [GoogleSignIn.requestToken].
     * The profile's name comes from the Google account (see handle_new_user in schema.sql).
     */
    suspend fun signInWithGoogle(token: GoogleToken) = authFriendly("") {
        auth.signInWith(IDToken) {
            idToken = token.idToken
            provider = Google
            nonce = token.rawNonce
        }
    }

    /** Creates the account; throws [ConfirmEmailException] if the email must be confirmed first. */
    suspend fun signUp(name: String, email: String, password: String) = authFriendly(email.trim()) {
        auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("name", name.trim()) }
        }
        if (auth.currentSessionOrNull() == null) throw ConfirmEmailException(email.trim())
    }

    /** Confirms a new account with the code from the email; this signs you in. */
    suspend fun confirmEmail(email: String, code: String) = authFriendly(email.trim()) {
        auth.verifyEmailOtp(type = OtpType.Email.SIGNUP, email = email.trim(), token = code.trim())
    }

    suspend fun resendConfirmation(email: String) = authFriendly(email.trim()) {
        auth.resendEmail(OtpType.Email.SIGNUP, email.trim())
    }

    /** Emails a code for choosing a new password. */
    suspend fun sendPasswordReset(email: String) = authFriendly(email.trim()) {
        auth.resetPasswordForEmail(email.trim())
    }

    /**
     * Checks the reset code, then sets the new password. Both steps finish even if the
     * screen closes in between: the code check signs you in, which swaps the screen.
     */
    suspend fun resetPassword(email: String, code: String, newPassword: String) = withContext(NonCancellable) {
        authFriendly(email.trim()) {
            auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = email.trim(), token = code.trim())
            auth.updateUser { password = newPassword }
        }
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
