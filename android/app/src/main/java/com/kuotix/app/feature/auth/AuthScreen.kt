package com.kuotix.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kuotix.app.ui.components.AppCard
import com.kuotix.app.ui.components.AppField
import com.kuotix.app.ui.components.InlineMessage
import com.kuotix.app.ui.components.PrimaryButton
import com.kuotix.app.ui.components.SecondaryButton
import com.kuotix.app.ui.theme.LocalKuotixPalette

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    onAuthenticated: () -> Unit,
    onBlocked: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val p = LocalKuotixPalette.current

    if (state.blocked) {
        BlockedScreen(onContinue = onBlocked)
        return
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Kuotix",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = p.accent
            )
            Text("Finanzas personales multimoneda", style = MaterialTheme.typography.bodySmall, color = p.muted)
            Spacer(Modifier.height(24.dp))

            AppCard(accent = p.accent) {
                Text(
                    if (state.isLoginMode) "Inicia sesión" else "Crea tu cuenta",
                    style = MaterialTheme.typography.titleLarge
                )
                if (!state.isLoginMode) {
                    AppField(value = state.name, onValueChange = viewModel::onNameChange, label = "Nombre")
                }
                AppField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "Correo",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                AppField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "Contraseña",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation()
                )
                state.error?.let { InlineMessage(it, isError = true, onDismiss = viewModel::clearError) }
                state.message?.let { InlineMessage(it) }
                if (state.pendingApproval) {
                    Text(
                        "Cuando el propietario apruebe este dispositivo podrás entrar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = p.warning
                    )
                }
                if (state.loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = p.accent)
                } else {
                    PrimaryButton(
                        text = if (state.isLoginMode) "Entrar" else "Registrarme",
                        onClick = { viewModel.submit(onAuthenticated) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                text = if (state.isLoginMode) "¿No tienes cuenta? Regístrate" else "¿Ya tienes cuenta? Inicia sesión",
                onClick = viewModel::toggleMode
            )
        }
    }
}

@Composable
private fun BlockedScreen(onContinue: () -> Unit) {
    val p = LocalKuotixPalette.current
    Surface(modifier = Modifier.fillMaxSize(), color = p.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppCard(accent = p.danger) {
                Text(
                    "Dispositivo bloqueado",
                    style = MaterialTheme.typography.headlineSmall,
                    color = p.danger
                )
                Text(
                    "Este dispositivo fue bloqueado por el propietario. Contacta para solicitar el desbloqueo.",
                    style = MaterialTheme.typography.bodyMedium
                )
                PrimaryButton("Entendido", onContinue, containerColor = p.danger)
            }
        }
    }
}
