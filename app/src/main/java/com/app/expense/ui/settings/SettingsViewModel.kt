package com.app.expense.ui.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currencyCode: String = CurrencyCatalog.VND.code,
    val cycleStartDay: Int = 1,
    val seededCategoriesCount: Int = 0,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    categoryRepository: CategoryRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.userPreferences,
        categoryRepository.observeActiveCategories(),
    ) { prefs, categories ->
        SettingsUiState(
            themeMode = prefs.themeMode,
            currencyCode = prefs.currencyCode,
            cycleStartDay = prefs.cycleStartDay,
            seededCategoriesCount = categories.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(themeMode)
        }
    }
}
