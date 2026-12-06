package com.familyhub.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familyhub.app.data.Family
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class NeedsFamily(val profile: UserProfile) : SessionState
    data class Ready(val profile: UserProfile, val family: Family) : SessionState
}

/** Works out which part of the app to show: sign-in, family setup, or home. */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel : ViewModel() {
    private val authRepo = ServiceLocator.authRepository
    private val familyRepo = ServiceLocator.familyRepository

    val state: StateFlow<SessionState> = authRepo.authState()
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(SessionState.SignedOut)
            } else {
                familyRepo.userProfile(user.uid).flatMapLatest { stored ->
                    // Right after sign-up the users/{uid} doc may not exist yet.
                    val profile = stored ?: UserProfile(user.uid, user.displayName.orEmpty(), user.email.orEmpty(), null)
                    val fid = profile.familyId
                    if (fid == null) {
                        flowOf(SessionState.NeedsFamily(profile))
                    } else {
                        familyRepo.observeFamily(fid).map { family ->
                            if (family == null) SessionState.NeedsFamily(profile) else SessionState.Ready(profile, family)
                        }
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionState.Loading)
}
