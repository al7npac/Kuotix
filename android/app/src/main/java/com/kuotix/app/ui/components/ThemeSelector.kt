package com.kuotix.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.kuotix.app.core.theme.ThemeMode
import com.kuotix.app.core.theme.ThemePalette
import com.kuotix.app.core.theme.ThemeRules
import com.kuotix.app.core.theme.ThemeSettings
import com.kuotix.app.ui.theme.description
import com.kuotix.app.ui.theme.label
import com.kuotix.app.ui.theme.swatch

@Composable
fun ThemeSelector(
    settings: ThemeSettings,
    onModeChange: (ThemeMode) -> Unit,
    onPaletteChange: (ThemePalette) -> Unit,
    modifier: Modifier = Modifier
) {
    val darkTheme = ThemeRules.useDarkTheme(settings.mode, isSystemInDarkTheme())

    AppCard(modifier = modifier) {
        Text("Apariencia", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.values().forEach { mode ->
                FilterChip(
                    selected = settings.mode == mode,
                    onClick = { onModeChange(mode) },
                    label = { Text(mode.label()) },
                    leadingIcon = if (settings.mode == mode) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else {
                        null
                    }
                )
            }
        }

        Spacer(Modifier.padding(top = 4.dp))
        Text("Paleta", style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ThemePalette.values().forEach { palette ->
                PaletteOption(
                    palette = palette,
                    selected = settings.palette == palette,
                    darkTheme = darkTheme,
                    onClick = { onPaletteChange(palette) }
                )
            }
        }
    }
}

@Composable
private fun PaletteOption(
    palette: ThemePalette,
    selected: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = palette.swatch(darkTheme),
                shape = CircleShape,
                modifier = Modifier.size(24.dp)
            ) { }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(palette.label(), style = MaterialTheme.typography.titleSmall)
                Text(
                    palette.description(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Seleccionada",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
