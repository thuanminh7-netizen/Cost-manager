package com.app.expense.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.data.security.AppLockManager
import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
data class MainUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isOnboardingCompleted: Boolean = false,
    val isLocked: Boolean = false,
    val canUseBiometricUnlock: Boolean = false,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    private val appLockManager: AppLockManager,
) : ViewModel() {

    private val unlockedForSession = MutableStateFlow(false)

    val uiState: StateFlow<MainUiState> = combine(
        userPreferencesRepository.userPreferences,
        unlockedForSession,
    ) { prefs, isUnlocked ->
        val lockRequired = prefs.isAppLockEnabled && appLockManager.hasPinConfigured() && !isUnlocked
        MainUiState(
            isLoading = false,
            themeMode = prefs.themeMode,
            isOnboardingCompleted = prefs.isOnboardingCompleted,
            isLocked = lockRequired,
            canUseBiometricUnlock = prefs.isBiometricEnabled && appLockManager.canUseBiometrics(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )

    fun verifyPin(pin: String): Boolean = appLockManager.verifyPin(pin)

    fun onUnlocked() {
        unlockedForSession.value = true
    }
}
