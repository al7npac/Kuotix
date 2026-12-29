package com.kuotix.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.theme.ThemePalette
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.core.theme.ThemeStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val themeStore: ThemeStore
) : ViewModel() {

    val theme: StateFlow<ThemeSettings> = themeStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeSettings()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeStore.setMode(mode) }
    }

    fun setThemePalette(palette: ThemePalette) {
        viewModelScope.launch { themeStore.setPalette(palette) }
    }
}
