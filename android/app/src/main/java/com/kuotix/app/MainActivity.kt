package com.kuotix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.lifecycleScope
import com.kuotix.app.core.theme.ThemeRules
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.core.theme.ThemeStore
import com.kuotix.app.core.update.UpdateManager
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.navigation.AppNavigation
import com.kuotix.app.ui.theme.KuotixTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var authRepository: AuthRepository
    @Inject lateinit var updateManager: UpdateManager
    @Inject lateinit var themeStore: ThemeStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeSettings by themeStore.settings.collectAsState(initial = ThemeSettings())
            val dark = ThemeRules.useDarkTheme(themeSettings.mode, isSystemInDarkTheme())
            // Keep the system bars consistent with the strict palette.
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            val mainVm: MainViewModel = hiltViewModel()
            KuotixTheme(settings = themeSettings) {
                AppNavigation(
                    authRepository = authRepository,
                    updateManager = updateManager,
                    mainViewModel = mainVm
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            updateManager.resumePendingInstall()
            updateManager.checkIfNeeded()
        }
    }
}
