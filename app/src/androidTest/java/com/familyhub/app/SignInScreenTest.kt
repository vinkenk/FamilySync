package com.familyhub.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.familyhub.app.ui.auth.AuthScreen
import com.familyhub.app.ui.auth.AuthStep
import com.familyhub.app.ui.auth.AuthViewModel
import com.familyhub.app.ui.auth.IntroScreen
import com.familyhub.app.ui.theme.FamilyHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for the sign-in screen, run on an Android emulator. Every test stops at the
 * screen's own checks, so none of them signs in, creates an account or sends an email.
 */
@RunWith(AndroidJUnit4::class)
class SignInScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun show(step: AuthStep = AuthStep.SIGN_IN): AuthViewModel {
        val vm = AuthViewModel()
        vm.goTo(step)
        compose.setContent { FamilyHubTheme { AuthScreen(vm) } }
        return vm
    }

    /**
     * What the text box draws, after any password dots. (Newer Compose also reports the typed
     * text itself as InputText, so finding "secret123" anywhere doesn't mean it's on screen.)
     */
    private fun showsOnScreen(text: String) = SemanticsMatcher("shows \"$text\" on screen") { node ->
        node.config.getOrNull(SemanticsProperties.EditableText)?.text == text
    }

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test fun password_is_hidden_until_the_eye_is_tapped() {
        show()
        field("Password").performTextInput("secret123")
        field("Password").assert(showsOnScreen("•••••••••"))

        compose.onNodeWithContentDescription("Show password").performClick()
        field("Password").assert(showsOnScreen("secret123"))

        compose.onNodeWithContentDescription("Hide password").performClick()
        field("Password").assert(showsOnScreen("•••••••••"))
        compose.onNodeWithContentDescription("Show password").assertIsDisplayed()
    }

    @Test fun sign_in_needs_a_real_email() {
        show()
        field("Email").performTextInput("not-an-email")
        field("Password").performTextInput("longenough")
        tap("Sign in")
        compose.onNodeWithText("Please enter a valid email.").assertIsDisplayed()
    }

    @Test fun passwords_need_at_least_eight_characters() {
        show()
        field("Email").performTextInput("kid@example.com")
        field("Password").performTextInput("short")
        tap("Sign in")
        compose.onNodeWithText("Password must be at least 8 characters.").assertIsDisplayed()
    }

    @Test fun creating_an_account_asks_for_a_name() {
        show()
        tap("New here? Create an account")
        field("Your name").assertIsDisplayed()
        field("Email").performTextInput("kid@example.com")
        field("Password").performTextInput("longenough")
        tap("Create account")
        compose.onNodeWithText("Please enter your name.").assertIsDisplayed()

        tap("Already have an account? Sign in")
        compose.onNodeWithText("Your name").assertDoesNotExist()
    }

    @Test fun forgot_password_needs_the_email_first() {
        show()
        tap("Forgot password?")
        compose.onNodeWithText("Enter your email first.").assertIsDisplayed()
    }

    @Test fun the_email_code_takes_digits_only() {
        val vm = show(AuthStep.CONFIRM_CODE)
        compose.onNodeWithText("Check your email").assertIsDisplayed()
        compose.onNodeWithTag("code").performTextInput("12ab34")
        compose.runOnIdle { assertEquals("1234", vm.code) }

        tap("Confirm")
        compose.onNodeWithText("Type the code from the email.").assertIsDisplayed()

        tap("Back to sign in")
        compose.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test fun resetting_asks_for_the_code_and_a_new_password() {
        show(AuthStep.RESET_PASSWORD)
        compose.onNodeWithText("Choose a new password").assertIsDisplayed()
        compose.onNodeWithTag("code").performTextInput("123456")
        field("New password").performTextInput("short")
        tap("Save new password")
        compose.onNodeWithText("Password must be at least 8 characters.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show password").assertIsDisplayed()
    }

    @Test fun first_view_offers_email_and_a_new_account() {
        show(AuthStep.CHOOSE)
        compose.onNodeWithText("Calendar, lists and chat for your whole family").assertIsDisplayed()
        field("Email").assertDoesNotExist()

        tap("Continue with email")
        field("Email").assertIsDisplayed()
        compose.onNodeWithText("Welcome back").assertIsDisplayed()

        tap("Other ways to sign in")
        tap("New here? Create an account")
        field("Your name").assertIsDisplayed()
    }

    @Test fun a_new_view_model_starts_on_the_choices() {
        assertEquals(AuthStep.CHOOSE, AuthViewModel().step)
    }

    @Test fun the_welcome_screen_moves_on_with_next() {
        var done = false
        compose.setContent { FamilyHubTheme { IntroScreen(onDone = { done = true }) } }
        compose.onNodeWithText("Your family, in sync").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next").performClick()
        compose.runOnIdle { assertTrue(done) }
    }
}
