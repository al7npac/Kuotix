package com.kuotix.app.navigation

import com.kuotix.app.BuildConfig
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.feature.auth.AuthScreen
import com.kuotix.app.feature.auth.AuthViewModel
import com.kuotix.app.feature.currencies.CurrenciesScreen
import com.kuotix.app.feature.debts.DebtsScreen
import com.kuotix.app.feature.debts.DebtsViewModel
import com.kuotix.app.feature.home.HomeScreen
import com.kuotix.app.feature.home.HomeViewModel
import com.kuotix.app.feature.movements.MovementsScreen
import com.kuotix.app.feature.movements.MovementsViewModel
import com.kuotix.app.feature.settings.SettingsScreen
import com.kuotix.app.feature.settings.SettingsViewModel
import com.kuotix.app.feature.admin.AdminScreen
import com.kuotix.app.feature.admin.AdminViewModel
import kotlinx.coroutines.launch

sealed class Dest(val route: String, val label: String, val icon: ImageVector) {
    data object Home : Dest("home", "Inicio", Icons.Filled.Home)
    data object Movements : Dest("movements", "Movimientos", Icons.Filled.ReceiptLong)
    data object Currencies : Dest("currencies", "Monedas", Icons.Filled.CurrencyExchange)
    data object Debts : Dest("debts", "Deudas", Icons.Filled.AccountBalanceWallet)
    data object Admin : Dest("admin", "Dispositivos", Icons.Filled.Settings)
    data object Settings : Dest("settings", "Ajustes", Icons.Filled.Settings)
}

private fun bottomItemsFor(role: String?): List<Dest> = if (role == "owner") {
    listOf(Dest.Home, Dest.Movements, Dest.Currencies, Dest.Debts, Dest.Admin, Dest.Settings)
} else {
    listOf(Dest.Home, Dest.Movements, Dest.Currencies, Dest.Debts, Dest.Settings)
}

@Composable
fun AppNavigation(authRepository: AuthRepository) {
    var isLoggedIn by remember { mutableStateOf(authRepository.hasSession()) }
    val scope = rememberCoroutineScope()
    val deviceBlocked by authRepository.blocked.collectAsState()

    LaunchedEffect(deviceBlocked) {
        if (deviceBlocked) isLoggedIn = false
    }

    if (deviceBlocked) {
        val authVm: AuthViewModel = hiltViewModel()
        AuthScreen(
            viewModel = authVm,
            onAuthenticated = { isLoggedIn = true },
            onBlocked = { authRepository.acknowledgeBlocked() }
        )
        return
    }

    if (!isLoggedIn) {
        val authVm: AuthViewModel = hiltViewModel()
        AuthScreen(
            viewModel = authVm,
            onAuthenticated = { isLoggedIn = true },
            onBlocked = { authRepository.acknowledgeBlocked() }
        )
        return
    }

    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val homeVm: HomeViewModel = hiltViewModel()
    val movementsVm: MovementsViewModel = hiltViewModel()
    val items = bottomItemsFor(authRepository.getRole())

    Scaffold(
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        alwaysShowLabel = false
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Dest.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Dest.Home.route) { HomeScreen(viewModel = homeVm, onOpenMovements = { navController.navigate(Dest.Movements.route) }) }
            composable(Dest.Movements.route) { MovementsScreen(viewModel = movementsVm) }
            composable(Dest.Currencies.route) { CurrenciesScreen(viewModel = homeVm) }
            composable(Dest.Debts.route) { val debtsVm: DebtsViewModel = hiltViewModel(); DebtsScreen(viewModel = debtsVm) }
            composable(Dest.Admin.route) { val adminVm: AdminViewModel = hiltViewModel(); AdminScreen(viewModel = adminVm) }
            composable(Dest.Settings.route) {
                val settingsVm: SettingsViewModel = hiltViewModel()
                SettingsScreen(
                    viewModel = settingsVm,
                    userName = authRepository.getUserName(),
                    userEmail = authRepository.getUserEmail(),
                    role = authRepository.getRole(),
                    versionLabel = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    onOpenAdmin = if (authRepository.getRole() == "owner") {
                        { navController.navigate(Dest.Admin.route) { launchSingleTop = true } }
                    } else null,
                    onLogout = {
                        scope.launch {
                            authRepository.logout()
                            isLoggedIn = false
                        }
                    }
                )
            }
        }
    }
}