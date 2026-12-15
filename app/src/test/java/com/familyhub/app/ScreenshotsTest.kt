package com.familyhub.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.familyhub.app.ui.auth.AuthScreen
import com.familyhub.app.ui.auth.AuthStep
import com.familyhub.app.ui.auth.AuthViewModel
import com.familyhub.app.ui.auth.IntroScreen
import com.familyhub.app.ui.theme.FamilyHubTheme
import org.junit.Rule
import org.junit.Test

/** Pictures of the welcome and sign-in screens. `./gradlew recordPaparazziDebug` saves them. */
class ScreenshotsTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    private fun auth(step: AuthStep) {
        val vm = AuthViewModel()
        vm.goTo(step)
        paparazzi.snapshot { FamilyHubTheme(darkTheme = false) { AuthScreen(vm) } }
    }

    @Test fun welcome() = paparazzi.snapshot { FamilyHubTheme(darkTheme = false) { IntroScreen(onDone = {}) } }

    @Test fun sign_in_choices() = auth(AuthStep.CHOOSE)

    @Test fun sign_in_with_email() = auth(AuthStep.SIGN_IN)

    @Test fun create_account() = auth(AuthStep.SIGN_UP)
}
