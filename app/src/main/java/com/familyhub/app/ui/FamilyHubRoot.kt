package com.familyhub.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.security.AppLock
import com.familyhub.app.ui.theme.KidTheme
import com.familyhub.app.ui.theme.ThemeStore
import androidx.compose.ui.platform.LocalContext
import com.familyhub.app.ui.auth.AuthScreen
import com.familyhub.app.ui.auth.IntroScreen
import com.familyhub.app.ui.auth.IntroStore
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.familyhub.app.ui.components.CelebrationHost
import com.familyhub.app.ui.components.LoadingScreen
import com.familyhub.app.ui.home.HomeScreen
import com.familyhub.app.ui.lock.LockScreen
import com.familyhub.app.ui.lock.OfferBiometricUnlock
import com.familyhub.app.ui.setup.FamilySetupScreen

@Composable
fun FamilyHubRoot(sessionViewModel: SessionViewModel = viewModel()) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
    val locked by AppLock.locked.collectAsStateWithLifecycle()
    // On the sign-in screen the password is the check, so drop any lock.
    LaunchedEffect(state) { if (state == SessionState.SignedOut) AppLock.unlock() }
    // Switch to the theme this person picked (it may have been picked on another phone).
    val context = LocalContext.current
    val pickedTheme = when (val s = state) {
        is SessionState.Ready -> s.profile.theme
        is SessionState.NeedsFamily -> s.profile.theme
        else -> ""
    }
    // The welcome screen shows once per phone, before the first sign-in.
    var introSeen by remember { mutableStateOf(IntroStore.seen(context)) }
    LaunchedEffect(pickedTheme) {
        if (pickedTheme.isNotEmpty()) ThemeStore.set(context, KidTheme.from(pickedTheme))
    }
    CelebrationHost {
        when (val s = state) {
            SessionState.Loading -> LoadingScreen()
            SessionState.SignedOut ->
                if (introSeen) AuthScreen()
                else IntroScreen(onDone = { IntroStore.markSeen(context); introSeen = true })
            is SessionState.NeedsFamily ->
                if (locked) LockScreen(s.profile.name) else FamilySetupScreen(profile = s.profile)
            is SessionState.Ready ->
                if (locked) LockScreen(s.profile.name)
                else {
                    HomeScreen(profile = s.profile, family = s.family)
                    OfferBiometricUnlock()
                }
        }
    }
}
