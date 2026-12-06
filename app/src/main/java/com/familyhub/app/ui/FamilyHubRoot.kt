package com.familyhub.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.security.AppLock
import com.familyhub.app.ui.auth.AuthScreen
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
    CelebrationHost {
        when (val s = state) {
            SessionState.Loading -> LoadingScreen()
            SessionState.SignedOut -> AuthScreen()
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
