package com.familyhub.app.ui.auth

import com.familyhub.app.data.ConfirmEmailException
import com.familyhub.app.data.Supa
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.familyhub.app.ui.components.BobbingEmoji
import com.familyhub.app.ui.components.GradientButton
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
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.primaryContainer, lerp(colors.secondaryContainer, colors.primaryContainer, 0.5f), colors.background),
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Hero()
            Text("FamilySync", style = MaterialTheme.typography.displaySmall, color = colors.primary)
            Text(
                "Calendar, lists and chat for your whole family",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Card(
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLowest),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
            ) {
                Column(
                    Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (vm.step) {
                        AuthStep.SIGN_IN -> CardTitle("Welcome back!", "Sign in to continue")
                        AuthStep.SIGN_UP -> CardTitle("Join your family", "Create your account")
                        AuthStep.CONFIRM_CODE -> CardTitle("Check your email", "We sent a code to ${vm.email.trim()}")
                        AuthStep.RESET_PASSWORD -> CardTitle("Choose a new password", "We sent a code to ${vm.email.trim()}")
                    }
                    when (vm.step) {
                        AuthStep.SIGN_IN, AuthStep.SIGN_UP -> SignInFields(vm)
                        AuthStep.CONFIRM_CODE -> CodeFields(vm, newPassword = false)
                        AuthStep.RESET_PASSWORD -> CodeFields(vm, newPassword = true)
                    }
                    if (vm.step == AuthStep.SIGN_IN) {
                        Box(Modifier.fillMaxWidth()) {
                            TextButton(onClick = vm::forgotPassword, enabled = !vm.busy, modifier = Modifier.align(Alignment.CenterEnd)) {
                                Text("Forgot password?")
                            }
                        }
                    }

                    if (!Supa.isConfigured) {
                        ErrorText("This copy of the app isn't connected to a Supabase project yet. See the setup steps in the README.")
                    }
                    ErrorText(vm.error)
                    vm.info?.let { Text(it, color = colors.primary, textAlign = TextAlign.Center) }

                    val label = when (vm.step) {
                        AuthStep.SIGN_IN -> "Sign in"
                        AuthStep.SIGN_UP -> "Create account"
                        AuthStep.CONFIRM_CODE -> "Confirm"
                        AuthStep.RESET_PASSWORD -> "Save new password"
                    }
                    GradientButton(label, onClick = vm::submit, enabled = !vm.busy, busy = vm.busy)

                    when (vm.step) {
                        AuthStep.SIGN_IN -> SwitchLine("New here?", "Create an account") { vm.goTo(AuthStep.SIGN_UP) }
                        AuthStep.SIGN_UP -> SwitchLine("Already have an account?", "Sign in") { vm.goTo(AuthStep.SIGN_IN) }
                        AuthStep.CONFIRM_CODE, AuthStep.RESET_PASSWORD -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = vm::resendCode, enabled = !vm.busy) { Text("Send a new code") }
                                TextButton(onClick = { vm.goTo(AuthStep.SIGN_IN) }) { Text("Back to sign in") }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The house in a soft bubble, with little icon bubbles floating around it. */
@Composable
private fun Hero() {
    Box(Modifier.size(width = 240.dp, height = 170.dp)) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(140.dp).align(Alignment.Center),
        ) {
            Box(contentAlignment = Alignment.Center) { WigglyEmoji("🏡", fontSize = 72) }
        }
        IconBubble("💬", Modifier.align(Alignment.TopStart), delay = 0)
        IconBubble("🔒", Modifier.align(Alignment.TopEnd), delay = 400)
        IconBubble("⭐", Modifier.align(Alignment.BottomStart), delay = 800)
        IconBubble("✅", Modifier.align(Alignment.BottomEnd), delay = 1200)
    }
}

@Composable
private fun IconBubble(emoji: String, modifier: Modifier, delay: Int) {
    Surface(shape = CircleShape, color = Color.White, shadowElevation = 4.dp, modifier = modifier.size(52.dp)) {
        Box(contentAlignment = Alignment.Center) { BobbingEmoji(emoji, fontSize = 24, delayMillis = delay) }
    }
}

@Composable
private fun CardTitle(title: String, subtitle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** "New here? Create an account" with the action in bold colour. */
@Composable
private fun SwitchLine(question: String, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(question, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onClick) { Text(action, style = MaterialTheme.typography.labelLarge, fontSize = 15.sp) }
    }
}

/** A soft, pill-shaped text box with an icon in front. */
@Composable
private fun PillField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = colors.primary) },
        trailingIcon = trailingIcon,
        singleLine = true,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = colors.surfaceContainer,
            focusedContainerColor = colors.surfaceContainerLow,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = colors.primary,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun SignInFields(vm: AuthViewModel) {
    if (vm.isSignUp) {
        PillField(
            value = vm.name,
            onValueChange = { vm.name = it },
            label = "Your name",
            icon = Icons.Filled.Person,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
    }
    PillField(
        value = vm.email,
        onValueChange = { vm.email = it },
        label = "Email",
        icon = Icons.Filled.Email,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
    )
    PasswordField(vm, "Password")
}

/** The code from the email, plus a new password when resetting. */
@Composable
private fun CodeFields(vm: AuthViewModel, newPassword: Boolean) {
    Text(
        "It can take a minute to arrive, so check spam too.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    PillField(
        value = vm.code,
        onValueChange = { typed -> vm.code = typed.filter(Char::isDigit).take(10) },
        label = "Code from the email",
        icon = Icons.Filled.Pin,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = if (newPassword) ImeAction.Next else ImeAction.Done,
        ),
        modifier = Modifier.testTag("code"),
    )
    if (newPassword) PasswordField(vm, "New password")
}

/** Password box with an eye button to show or hide what was typed. */
@Composable
private fun PasswordField(vm: AuthViewModel, label: String) {
    var visible by remember { mutableStateOf(false) }
    PillField(
        value = vm.password,
        onValueChange = { vm.password = it },
        label = label,
        icon = Icons.Filled.Lock,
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
    )
}
