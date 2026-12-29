package com.kuotix.app.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kuotix.app.BuildConfig
import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.update.UpdateManager
import com.kuotix.app.core.update.UpdateUiState
import com.kuotix.app.data.repository.AuthRepository
import com.kuotix.app.feature.admin.AdminScreen
import com.kuotix.app.feature.admin.AdminViewModel
import com.kuotix.app.feature.auth.AuthScreen
import com.kuotix.app.feature.auth.AuthViewModel
import com.kuotix.app.feature.converter.ConverterScreen
import com.kuotix.app.feature.debts.DebtsScreen
import com.kuotix.app.feature.home.HomeScreen
import com.kuotix.app.feature.main.MainViewModel
import com.kuotix.app.feature.main.dueLabel
import com.kuotix.app.feature.main.todayHeaderLabel
import com.kuotix.app.feature.movements.MovementsScreen
import com.kuotix.app.feature.settings.SettingsScreen
import com.kuotix.app.feature.update.UpdateAccordionStrip
import com.kuotix.app.ui.components.EmptyState
import com.kuotix.app.ui.theme.LocalKuotixPalette
import kotlinx.coroutines.launch

sealed class Dest(val route: String, val label: String, val icon: ImageVector) {
    data object Home : Dest("home", "Inicio", Icons.Filled.Home)
    data object Movements : Dest("movements", "Movimientos", Icons.Filled.ReceiptLong)
    data object Converter : Dest("converter", "Conversor", Icons.Filled.CurrencyExchange)
    data object Debts : Dest("debts", "Deudas", Icons.Filled.AccountBalanceWallet)
    data object Settings : Dest("settings", "Configuración", Icons.Filled.Settings)
    data object Devices : Dest("devices", "Dispositivos", Icons.Filled.Settings)
}

private val TABS = listOf(Dest.Home, Dest.Movements, Dest.Converter, Dest.Debts)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(
    authRepository: AuthRepository,
    updateManager: UpdateManager,
    mainViewModel: MainViewModel
) {
    var isLoggedIn by remember { mutableStateOf(authRepository.hasSession()) }
    val deviceBlocked by authRepository.blocked.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(deviceBlocked) {
        if (deviceBlocked) isLoggedIn = false
    }

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) mainViewModel.refresh(initial = true) else mainViewModel.clear()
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val state by mainViewModel.uiState.collectAsState()
    val theme by mainViewModel.theme.collectAsState()
    val updateState by updateManager.state.collectAsState()
    val p = LocalKuotixPalette.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Dest.Home.route
    val isSecondary = currentRoute == Dest.Settings.route || currentRoute == Dest.Devices.route

    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { expanded = updateManager.expanded() }

    var showAlerts by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val upcoming = state.dashboard?.upcoming.orEmpty()
    val greeting = state.dashboard?.profile?.name?.substringBefore(' ')
        ?: authRepository.getUserName().substringBefore(' ')
    val headerTitle = if (currentRoute == Dest.Home.route) {
        if (greeting.isBlank()) "Hola 👋" else "Hola, $greeting 👋"
    } else {
        TABS.firstOrNull { it.route == currentRoute }?.label
            ?: if (currentRoute == Dest.Devices.route) "Dispositivos" else "Configuración"
    }

    Scaffold(
        containerColor = p.background,
        topBar = {
            Surface(color = p.background, modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isSecondary) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                todayHeaderLabel(),
                                style = MaterialTheme.typography.labelMedium,
                                color = p.muted
                            )
                            Text(
                                headerTitle,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = {
                            mainViewModel.setThemeMode(if (theme.mode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK)
                        }) {
                            Icon(
                                if (theme.mode == ThemeMode.DARK) Icons.Filled.Brightness7 else Icons.Filled.Brightness4,
                                contentDescription = if (theme.mode == ThemeMode.DARK) "Modo claro" else "Modo oscuro",
                                tint = if (theme.mode == ThemeMode.DARK) p.warning else p.muted
                            )
                        }
                        BadgedBox(
                            badge = {
                                if (upcoming.isNotEmpty()) {
                                    Badge(containerColor = p.danger) { Text("${upcoming.size}") }
                                }
                            }
                        ) {
                            IconButton(onClick = { showAlerts = true }) {
                                Icon(Icons.Filled.Notifications, contentDescription = "Notificaciones")
                            }
                        }
                        IconButton(onClick = {
                            navController.navigate(Dest.Settings.route) { launchSingleTop = true }
                        }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Configuración")
                        }
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.navigationBarsPadding(),
                containerColor = p.surface,
                contentColor = p.muted
            ) {
                TABS.forEach { item ->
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
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (BuildConfig.ENABLE_SELF_UPDATE) {
                UpdateAccordionStrip(
                    state = updateState,
                    expanded = expanded,
                    onToggleExpanded = {
                        expanded = !expanded
                        scope.launch { updateManager.setExpanded(expanded) }
                    },
                    onUpdate = { scope.launch { updateManager.downloadAndInstall() } },
                    onDismiss = { scope.launch { updateManager.dismiss() } },
                    onRetry = { scope.launch { updateManager.retryCheck() } },
                    onPermission = { context.startActivity(updateManager.installPermissionIntent()) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            NavHost(
                navController = navController,
                startDestination = Dest.Home.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Dest.Home.route) {
                    HomeScreen(
                        viewModel = mainViewModel,
                        state = state,
                        privacy = theme.privacy,
                        onOpenMovements = { navController.navigate(Dest.Movements.route) },
                        onOpenDebts = { navController.navigate(Dest.Debts.route) },
                        onOpenSettings = { navController.navigate(Dest.Settings.route) }
                    )
                }
                composable(Dest.Movements.route) {
                    MovementsScreen(viewModel = mainViewModel, state = state, privacy = theme.privacy)
                }
                composable(Dest.Converter.route) {
                    ConverterScreen(viewModel = mainViewModel, state = state, privacy = theme.privacy)
                }
                composable(Dest.Debts.route) {
                    DebtsScreen(viewModel = mainViewModel, state = state, privacy = theme.privacy)
                }
                composable(Dest.Settings.route) {
                    SettingsScreen(
                        viewModel = mainViewModel,
                        state = state,
                        theme = theme,
                        updateManager = updateManager,
                        userName = state.dashboard?.profile?.name ?: authRepository.getUserName(),
                        userEmail = state.dashboard?.profile?.email ?: authRepository.getUserEmail(),
                        role = state.dashboard?.profile?.role ?: authRepository.getRole(),
                        onOpenDevices = if (state.dashboard?.profile?.role == "owner" || authRepository.getRole() == "owner") {
                            { navController.navigate(Dest.Devices.route) { launchSingleTop = true } }
                        } else null,
                        onLogout = {
                            scope.launch {
                                authRepository.logout()
                                mainViewModel.clear()
                                isLoggedIn = false
                            }
                        }
                    )
                }
                composable(Dest.Devices.route) {
                    val adminVm: AdminViewModel = hiltViewModel()
                    AdminScreen(viewModel = adminVm)
                }
            }
        }
    }

    if (showAlerts) {
        ModalBottomSheet(onDismissRequest = { showAlerts = false }, sheetState = sheetState, containerColor = p.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vencimientos próximos", style = MaterialTheme.typography.titleMedium)
                if (upcoming.isEmpty()) {
                    EmptyState(title = "Sin alertas", message = "No tienes cuotas próximas en los próximos 7 días.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(upcoming, key = { it.installmentUuid }) { item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text("Cuota ${item.number} · ${dueLabel(item.daysLeft, item.dueDate)}", style = MaterialTheme.typography.bodySmall, color = p.muted)
                                }
                                Text(item.amount, style = MaterialTheme.typography.titleSmall, color = if (item.daysLeft <= 1) p.warning else p.onBackground)
                            }
                        }
                    }
                }
            }
        }
    }
}
