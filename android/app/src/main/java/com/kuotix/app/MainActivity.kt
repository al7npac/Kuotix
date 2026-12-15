package com.kuotix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.navigation.AppNavigation
import com.kuotix.app.ui.theme.KuotixTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KuotixTheme {
                AppNavigation(authRepository = authRepository)
            }
        }
    }
}