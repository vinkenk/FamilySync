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

class AuthViewModel : ViewModel() {
    private val repo = ServiceLocator.authRepository

    var isSignUp by mutableStateOf(false)
    var name by mutableStateOf("")
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var info by mutableStateOf<String?>(null)
        private set

    fun submit() {
        val problem = validate()
        if (problem != null) {
            error = problem
            return
        }
        action { if (isSignUp) repo.signUp(name.trim(), email, password) else repo.signIn(email, password) }
    }

    fun resetPassword() {
        if (email.isBlank()) {
            error = "Enter your email first."
            return
        }
        action {
            repo.sendPasswordReset(email)
            info = "Password reset email sent."
        }
    }

    private fun validate(): String? = when {
        isSignUp && name.isBlank() -> "Please enter your name."
        !email.contains('@') -> "Please enter a valid email."
        password.length < 6 -> "Password must be at least 6 characters."
        else -> null
    }

    private fun action(block: suspend () -> Unit) {
        busy = true
        error = null
        info = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: ConfirmEmailException) {
                // Not an error: the account exists, it just needs the email link.
                info = e.message
                isSignUp = false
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
        OutlinedTextField(
            value = vm.password,
            onValueChange = { vm.password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )

        if (!Supa.isConfigured) {
            ErrorText("This copy of the app isn't connected to a Supabase project yet. See the setup steps in the README.")
        }
        ErrorText(vm.error)
        vm.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Button(onClick = vm::submit, enabled = !vm.busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            if (vm.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (vm.isSignUp) "Create account" else "Sign in")
        }
        TextButton(onClick = { vm.isSignUp = !vm.isSignUp }) {
            Text(if (vm.isSignUp) "Already have an account? Sign in" else "New here? Create an account")
        }
        if (!vm.isSignUp) {
            TextButton(onClick = vm::resetPassword, enabled = !vm.busy) { Text("Forgot password?") }
        }
    }
    }
}
