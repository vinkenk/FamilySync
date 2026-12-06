package com.familyhub.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.ui.auth.AuthScreen
import com.familyhub.app.ui.components.CelebrationHost
import com.familyhub.app.ui.components.LoadingScreen
import com.familyhub.app.ui.home.HomeScreen
import com.familyhub.app.ui.setup.FamilySetupScreen

@Composable
fun FamilyHubRoot(sessionViewModel: SessionViewModel = viewModel()) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()
    CelebrationHost {
        when (val s = state) {
            SessionState.Loading -> LoadingScreen()
            SessionState.SignedOut -> AuthScreen()
            is SessionState.NeedsFamily -> FamilySetupScreen(profile = s.profile)
            is SessionState.Ready -> HomeScreen(profile = s.profile, family = s.family)
        }
    }
}
