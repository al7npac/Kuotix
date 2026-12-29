package com.kuotix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.core.theme.ThemeStore
import com.kuotix.app.core.update.UpdateManager
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.feature.update.UpdateDialog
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
            val updateState by updateManager.state.collectAsState()
            val themeSettings by themeStore.settings.collectAsState(initial = ThemeSettings())
            val scope = rememberCoroutineScope()
            val context = LocalContext.current

            KuotixTheme(settings = themeSettings) {
                Box(Modifier.fillMaxSize()) {
                    AppNavigation(authRepository = authRepository)
                    UpdateDialog(
                        state = updateState,
                        onUpdate = { scope.launch { updateManager.downloadAndInstall() } },
                        onLater = { scope.launch { updateManager.snooze() } },
                        onRetry = { scope.launch { updateManager.retryCheck() } },
                        onPermission = { context.startActivity(updateManager.installPermissionIntent()) },
                        onDismiss = { scope.launch { updateManager.dismiss() } }
                    )
                }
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
