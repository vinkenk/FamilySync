package com.familyhub.app.security

import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Face / fingerprint unlock. The first sign-in on a phone uses email and
 * password; after that Firebase keeps you signed in and this lock asks for
 * your face, fingerprint (or the phone's PIN as a backup) when the app opens.
 *
 * BIOMETRIC_WEAK is used because most phones' face unlock is in that class;
 * nothing is encrypted with the biometric, it only gates the screen.
 */
object AppLock {
    private const val ALLOWED = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** Lock again when the app has been in the background this long. */
    const val RELOCK_AFTER_MS = 60_000L

    enum class Availability { READY, NOT_ENROLLED, UNAVAILABLE }

    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked

    private var started = false
    private var backgroundedAt = 0L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("security", Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean("biometric", false)
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("biometric", enabled).apply()
        if (!enabled) _locked.value = false
    }

    /** Whether we already asked "use face or fingerprint next time?" on this phone. */
    fun wasOffered(context: Context) = prefs(context).getBoolean("offered", false)
    fun markOffered(context: Context) = prefs(context).edit().putBoolean("offered", true).apply()

    /** Call once when the app starts: a fresh start is always locked. */
    fun onAppStart(context: Context) {
        if (started) return
        started = true
        _locked.value = isEnabled(context)
    }

    fun onBackground() { backgroundedAt = SystemClock.elapsedRealtime() }

    fun onForeground(context: Context) {
        val away = backgroundedAt
        backgroundedAt = 0L
        if (away != 0L && isEnabled(context) && shouldRelock(away, SystemClock.elapsedRealtime())) {
            _locked.value = true
        }
    }

    fun shouldRelock(backgroundedAt: Long, now: Long): Boolean = now - backgroundedAt >= RELOCK_AFTER_MS

    /** Signing in with a password proves who you are, so nothing to unlock. */
    fun unlock() { _locked.value = false }

    fun availability(context: Context): Availability =
        when (BiometricManager.from(context).canAuthenticate(ALLOWED)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Availability.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Availability.NOT_ENROLLED
            else -> Availability.UNAVAILABLE
        }

    /** True if a face or fingerprint is set up (not only a PIN). */
    fun hasBiometrics(context: Context) =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    /** Shows the system face / fingerprint sheet. */
    fun prompt(
        context: Context,
        title: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {},
    ) {
        val activity = context.findFragmentActivity() ?: return onError("Can't show the unlock screen")
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError(errString.toString())
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Use your face or fingerprint")
            .setAllowedAuthenticators(ALLOWED)
            .setConfirmationRequired(false)
            .build()
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(info)
    }

    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }
}
