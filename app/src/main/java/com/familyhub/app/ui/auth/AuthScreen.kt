package com.familyhub.app.ui.auth

import com.familyhub.app.data.ConfirmEmailException
import com.familyhub.app.data.Supa
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import com.familyhub.app.ui.components.FloatingEmojiBackground
import com.familyhub.app.ui.components.WigglyEmoji
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.components.ErrorText
import kotlinx.coroutines.launch

/** What the sign-in screen is showing. */
enum class AuthStep { SIGN_IN, SIGN_UP, CONFIRM_CODE, RESET_PASSWORD }

class AuthViewModel : ViewModel() {
    private val repo = ServiceLocator.authRepository

    var step by mutableStateOf(AuthStep.SIGN_IN)
    val isSignUp get() = step == AuthStep.SIGN_UP
    var name by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var code by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var info by mutableStateOf<String?>(null)
        private set

    fun goTo(next: AuthStep) {
        step = next
        error = null
        info = null
        code = ""
    }

    fun submit() {
        val problem = when (step) {
            AuthStep.SIGN_IN, AuthStep.SIGN_UP -> validate()
            AuthStep.CONFIRM_CODE -> codeProblem()
            AuthStep.RESET_PASSWORD -> codeProblem() ?: passwordProblem()
        }
        if (problem != null) {
            error = problem
            return
        }
        when (step) {
            AuthStep.SIGN_IN -> action { repo.signIn(email, password) }
            AuthStep.SIGN_UP -> action { repo.signUp(name.trim(), email, password) }
            AuthStep.CONFIRM_CODE -> action { repo.confirmEmail(email, code) }
            AuthStep.RESET_PASSWORD -> action { repo.resetPassword(email, code, password) }
        }
    }

    fun resendCode() = action {
        if (step == AuthStep.RESET_PASSWORD) repo.sendPasswordReset(email) else repo.resendConfirmation(email)
        info = "We sent a new code to ${email.trim()}."
    }

    fun forgotPassword() {
        if (!email.contains('@')) {
            error = "Enter your email first."
            return
        }
        action {
            repo.sendPasswordReset(email)
            goTo(AuthStep.RESET_PASSWORD)
            password = ""
            info = "We emailed a code to ${email.trim()}. Type it in with your new password."
        }
    }

    private fun validate(): String? = when {
        isSignUp && name.isBlank() -> "Please enter your name."
        !email.contains('@') -> "Please enter a valid email."
        else -> passwordProblem()
    }

    private fun passwordProblem(): String? =
        if (password.length < 8) "Password must be at least 8 characters." else null

    private fun codeProblem(): String? =
        if (code.trim().length !in 6..10 || !code.trim().all(Char::isDigit)) "Type the code from the email." else null

    private fun action(block: suspend () -> Unit) {
        busy = true
        error = null
        info = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: ConfirmEmailException) {
                // Not an error: the account exists, it just needs the code from the email.
                goTo(AuthStep.CONFIRM_CODE)
                info = e.message
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Something went wrong."
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun AuthScreen(vm: AuthViewModel = viewModel()) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.background),
                ),
            ),
    ) {
    FloatingEmojiBackground()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        WigglyEmoji("🏡", fontSize = 72)
        Text("FamilySync", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            "Calendar, lists and chat for your whole family",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        when (vm.step) {
            AuthStep.SIGN_IN, AuthStep.SIGN_UP -> SignInFields(vm)
            AuthStep.CONFIRM_CODE -> CodeFields(vm, newPassword = false)
            AuthStep.RESET_PASSWORD -> CodeFields(vm, newPassword = true)
        }

        if (!Supa.isConfigured) {
            ErrorText("This copy of the app isn't connected to a Supabase project yet. See the setup steps in the README.")
        }
        ErrorText(vm.error)
        vm.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        val label = when (vm.step) {
            AuthStep.SIGN_IN -> "Sign in"
            AuthStep.SIGN_UP -> "Create account"
            AuthStep.CONFIRM_CODE -> "Confirm"
            AuthStep.RESET_PASSWORD -> "Save new password"
        }
        Button(onClick = vm::submit, enabled = !vm.busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            if (vm.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(label)
        }
        when (vm.step) {
            AuthStep.SIGN_IN -> {
                TextButton(onClick = { vm.goTo(AuthStep.SIGN_UP) }) { Text("New here? Create an account") }
                TextButton(onClick = vm::forgotPassword, enabled = !vm.busy) { Text("Forgot password?") }
            }
            AuthStep.SIGN_UP ->
                TextButton(onClick = { vm.goTo(AuthStep.SIGN_IN) }) { Text("Already have an account? Sign in") }
            AuthStep.CONFIRM_CODE, AuthStep.RESET_PASSWORD -> {
                TextButton(onClick = vm::resendCode, enabled = !vm.busy) { Text("Send a new code") }
                TextButton(onClick = { vm.goTo(AuthStep.SIGN_IN) }) { Text("Back to sign in") }
            }
        }
    }
    }
}

@Composable
private fun SignInFields(vm: AuthViewModel) {
    if (vm.isSignUp) {
        OutlinedTextField(
            value = vm.name,
            onValueChange = { vm.name = it },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    OutlinedTextField(
        value = vm.email,
        onValueChange = { vm.email = it },
        label = { Text("Email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
    PasswordField(vm, "Password")
}

/** The code from the email, plus a new password when resetting. */
@Composable
private fun CodeFields(vm: AuthViewModel, newPassword: Boolean) {
    Text(
        if (newPassword) "Choose a new password" else "Check your email",
        style = MaterialTheme.typography.titleLarge,
    )
    Text(
        "We sent a code to ${vm.email.trim()}. It can take a minute to arrive, so check spam too.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = vm.code,
        onValueChange = { typed -> vm.code = typed.filter(Char::isDigit).take(10) },
        label = { Text("Code from the email") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = if (newPassword) ImeAction.Next else ImeAction.Done,
        ),
        modifier = Modifier.fillMaxWidth().testTag("code"),
    )
    if (newPassword) PasswordField(vm, "New password")
}

/** Password box with an eye button to show or hide what was typed. */
@Composable
private fun PasswordField(vm: AuthViewModel, label: String) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = vm.password,
        onValueChange = { vm.password = it },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth(),
    )
}
