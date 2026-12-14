package com.familyhub.app.ui.auth

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.R
import com.familyhub.app.data.ConfirmEmailException
import com.familyhub.app.data.GoogleSignIn
import com.familyhub.app.data.GoogleSignInCancelled
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.Supa
import com.familyhub.app.ui.components.BobbingEmoji
import com.familyhub.app.ui.components.ErrorText
import com.familyhub.app.ui.components.WigglyEmoji
import kotlinx.coroutines.launch

/** What the sign-in screen is showing. CHOOSE is the first view: Google, email or a new account. */
enum class AuthStep { CHOOSE, SIGN_IN, SIGN_UP, CONFIRM_CODE, RESET_PASSWORD }

class AuthViewModel : ViewModel() {
    private val repo = ServiceLocator.authRepository

    var step by mutableStateOf(AuthStep.CHOOSE)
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

    /** Whether this build can offer "Continue with Google". */
    val googleAvailable: Boolean get() = GoogleSignIn.isConfigured

    fun goTo(next: AuthStep) {
        step = next
        error = null
        info = null
        code = ""
    }

    fun submit() {
        val problem = when (step) {
            AuthStep.CHOOSE -> return
            AuthStep.SIGN_IN, AuthStep.SIGN_UP -> validate()
            AuthStep.CONFIRM_CODE -> codeProblem()
            AuthStep.RESET_PASSWORD -> codeProblem() ?: passwordProblem()
        }
        if (problem != null) {
            error = problem
            return
        }
        when (step) {
            AuthStep.CHOOSE -> Unit
            AuthStep.SIGN_IN -> action { repo.signIn(email, password) }
            AuthStep.SIGN_UP -> action { repo.signUp(name.trim(), email, password) }
            AuthStep.CONFIRM_CODE -> action { repo.confirmEmail(email, code) }
            AuthStep.RESET_PASSWORD -> action { repo.resetPassword(email, code, password) }
        }
    }

    /** Shows Google's account picker, then signs in. [context] must be the Activity. */
    fun continueWithGoogle(context: Context) = action {
        try {
            repo.signInWithGoogle(GoogleSignIn.requestToken(context))
        } catch (e: GoogleSignInCancelled) {
            // They closed the picker: just stay on this screen.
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

/** Sign-in: a white sheet on a sky-blue background, with a little family scene below. */
@Composable
fun AuthScreen(vm: AuthViewModel = viewModel()) = WelcomeTheme {
    Box(
        Modifier
            .fillMaxSize()
            .background(Welcome.Sky),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp)
                        .padding(top = 28.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ShieldLogo()
                    TwoToneTitle()
                    if (vm.step == AuthStep.CHOOSE) {
                        Text(
                            "Calendar, lists and chat for your whole family",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    when (vm.step) {
                        AuthStep.CHOOSE -> ChooseOptions(vm)
                        AuthStep.SIGN_IN, AuthStep.SIGN_UP -> SignInFields(vm)
                        AuthStep.CONFIRM_CODE -> CodeFields(vm, newPassword = false)
                        AuthStep.RESET_PASSWORD -> CodeFields(vm, newPassword = true)
                    }

                    if (!Supa.isConfigured) {
                        ErrorText("This copy of the app isn't connected to a Supabase project yet. See the setup steps in the README.")
                    }
                    ErrorText(vm.error)
                    vm.info?.let { Text(it, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center) }

                    if (vm.step != AuthStep.CHOOSE) FormButtons(vm)
                }
            }
            FamilyScene(Modifier.fillMaxWidth().navigationBarsPadding())
        }
    }
}

/** The first view: Google, email, or a new account. */
@Composable
private fun ChooseOptions(vm: AuthViewModel) {
    val context = LocalContext.current
    if (vm.googleAvailable) {
        OptionRow(
            text = "Continue with Google",
            onClick = { vm.continueWithGoogle(context) },
            enabled = !vm.busy,
            busy = vm.busy,
        ) {
            Icon(painterResource(R.drawable.ic_google), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(22.dp))
        }
    }
    Button(
        onClick = { vm.goTo(AuthStep.SIGN_IN) },
        enabled = !vm.busy,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Welcome.Blue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(58.dp),
    ) {
        Icon(Icons.Outlined.Email, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text("Continue with email", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.weight(1f))
    }
    OptionRow(
        text = "New here? Create an account",
        onClick = { vm.goTo(AuthStep.SIGN_UP) },
        enabled = !vm.busy,
    ) {
        Icon(Icons.Outlined.PersonAddAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A soft grey pill with an icon on the left, like the Google and "new account" choices. */
@Composable
private fun OptionRow(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    busy: Boolean = false,
    icon: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(CircleShape)
            .background(Welcome.Field)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else icon()
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = Welcome.Ink)
    }
}

/** The main button and the links under the email form. */
@Composable
private fun FormButtons(vm: AuthViewModel) {
    val label = when (vm.step) {
        AuthStep.CHOOSE, AuthStep.SIGN_IN -> "Sign in"
        AuthStep.SIGN_UP -> "Create account"
        AuthStep.CONFIRM_CODE -> "Confirm"
        AuthStep.RESET_PASSWORD -> "Save new password"
    }
    Button(
        onClick = vm::submit,
        enabled = !vm.busy,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Welcome.Blue, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(58.dp),
    ) {
        if (vm.busy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
    when (vm.step) {
        AuthStep.CHOOSE -> Unit
        AuthStep.SIGN_IN -> {
            TextButton(onClick = { vm.goTo(AuthStep.SIGN_UP) }) { Text("New here? Create an account") }
            TextButton(onClick = vm::forgotPassword, enabled = !vm.busy) { Text("Forgot password?") }
            TextButton(onClick = { vm.goTo(AuthStep.CHOOSE) }) { Text("Other ways to sign in") }
        }
        AuthStep.SIGN_UP -> {
            TextButton(onClick = { vm.goTo(AuthStep.SIGN_IN) }) { Text("Already have an account? Sign in") }
            TextButton(onClick = { vm.goTo(AuthStep.CHOOSE) }) { Text("Other ways to sign in") }
        }
        AuthStep.CONFIRM_CODE, AuthStep.RESET_PASSWORD -> {
            TextButton(onClick = vm::resendCode, enabled = !vm.busy) { Text("Send a new code") }
            TextButton(onClick = { vm.goTo(AuthStep.SIGN_IN) }) { Text("Back to sign in") }
        }
    }
}

/** A small, decorative family scene on the sky: the family, flowers and clouds. */
@Composable
private fun FamilyScene(modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(240.dp)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(170.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.35f)),
        )
        BobbingEmoji("☁️", fontSize = 34, modifier = Modifier.align(Alignment.TopStart).offset(x = 48.dp, y = 28.dp))
        BobbingEmoji("☁️", fontSize = 26, delayMillis = 600, modifier = Modifier.align(Alignment.TopEnd).offset(x = (-56).dp, y = 52.dp))
        BobbingEmoji("🌼", fontSize = 28, delayMillis = 300, modifier = Modifier.align(Alignment.CenterStart).offset(x = 40.dp, y = 30.dp))
        BobbingEmoji("🌸", fontSize = 26, delayMillis = 900, modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-44).dp, y = 10.dp))
        WigglyEmoji("👨‍👩‍👧‍👦", fontSize = 92)
    }
}

@Composable
private fun SignInFields(vm: AuthViewModel) {
    Text(
        if (vm.isSignUp) "Create your account" else "Welcome back",
        style = MaterialTheme.typography.titleLarge,
        color = Welcome.Ink,
    )
    if (vm.isSignUp) {
        OutlinedTextField(
            value = vm.name,
            onValueChange = { vm.name = it },
            label = { Text("Your name") },
            singleLine = true,
            shape = FieldShape,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    OutlinedTextField(
        value = vm.email,
        onValueChange = { vm.email = it },
        label = { Text("Email") },
        singleLine = true,
        shape = FieldShape,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
    PasswordField(vm, "Password")
}

private val FieldShape = RoundedCornerShape(18.dp)

/** The code from the email, plus a new password when resetting. */
@Composable
private fun CodeFields(vm: AuthViewModel, newPassword: Boolean) {
    Text(
        if (newPassword) "Choose a new password" else "Check your email",
        style = MaterialTheme.typography.titleLarge,
        color = Welcome.Ink,
    )
    Text(
        "We sent a code to ${vm.email.trim()}. It can take a minute to arrive, so check spam too.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    OutlinedTextField(
        value = vm.code,
        onValueChange = { typed -> vm.code = typed.filter(Char::isDigit).take(10) },
        label = { Text("Code from the email") },
        singleLine = true,
        shape = FieldShape,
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
        shape = FieldShape,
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
