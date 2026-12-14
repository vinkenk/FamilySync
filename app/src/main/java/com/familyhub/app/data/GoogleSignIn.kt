package com.familyhub.app.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.familyhub.app.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.util.UUID

/** Thrown when the person closes the Google account picker. Not an error worth showing. */
class GoogleSignInCancelled : Exception("Google sign-in was cancelled.")

/** A Google ID token plus the random nonce it was requested with, for Supabase to check. */
data class GoogleToken(val idToken: String, val rawNonce: String)

object GoogleSignIn {
    /** The Web client ID from Google Cloud. Blank in builds made without it. */
    val webClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID

    /** True when this build can offer "Continue with Google". */
    val isConfigured: Boolean get() = webClientId.endsWith(".apps.googleusercontent.com")

    /**
     * Google gets the SHA-256 of the nonce and puts that hash in the ID token. Supabase gets
     * the raw nonce, hashes it the same way and checks they match, so a stolen token can't be
     * replayed.
     */
    fun hashNonce(rawNonce: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(rawNonce.toByteArray())
            .joinToString("") { "%02x".format(it) }

    /**
     * Shows Google's account picker and returns the chosen account's ID token. [context]
     * must be an Activity. Throws [GoogleSignInCancelled] if the person closes the picker.
     */
    suspend fun requestToken(context: Context): GoogleToken {
        check(isConfigured) { "Google sign-in isn't set up in this copy of the app." }
        val rawNonce = UUID.randomUUID().toString()
        val option = GetSignInWithGoogleOption.Builder(webClientId)
            .setNonce(hashNonce(rawNonce))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = try {
            CredentialManager.create(context).getCredential(context, request).credential
        } catch (e: GetCredentialCancellationException) {
            throw GoogleSignInCancelled()
        } catch (e: NoCredentialException) {
            throw IllegalStateException("There's no Google account on this phone. Add one in Settings, or continue with email.", e)
        } catch (e: GetCredentialException) {
            throw IllegalStateException("Google sign-in didn't work. Please try again, or continue with email.", e)
        }
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Google sign-in didn't work. Please try again, or continue with email.")
        }
        return GoogleToken(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
    }
}
