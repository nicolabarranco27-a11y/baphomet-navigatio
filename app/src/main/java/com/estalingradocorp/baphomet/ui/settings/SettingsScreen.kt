package com.estalingradocorp.baphomet.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.estalingradocorp.baphomet.BuildConfig
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.browser.SearchEngine
import com.estalingradocorp.baphomet.ui.browser.ThemeMode
import com.estalingradocorp.baphomet.ui.components.ScreenHeader

@Composable
fun SettingsScreen(
    state: BrowserState,
    onBack: () -> Unit
) {
    var showThemeDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            ScreenHeader(
                title = stringResource(R.string.settings_title),
                onBack = onBack
            )

            SettingsCategory(
                icon = Icons.Outlined.Palette,
                title = stringResource(R.string.settings_appearance)
            ) {
                SettingsRow(
                    title = stringResource(R.string.settings_theme),
                    subtitle = when (state.themeMode) {
                        ThemeMode.System -> stringResource(R.string.settings_theme_system)
                        ThemeMode.Dark -> stringResource(R.string.settings_theme_dark)
                        ThemeMode.Light -> stringResource(R.string.settings_theme_light)
                    },
                    onClick = { showThemeDialog = true }
                )
            }

            SettingsCategory(
                icon = Icons.Outlined.Search,
                title = stringResource(R.string.settings_search)
            ) {
                SettingsRow(
                    title = stringResource(R.string.settings_search_engine),
                    subtitle = state.selectedSearchEngine.label,
                    onClick = { showEngineDialog = true }
                )
            }

            SettingsCategory(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.settings_privacy)
            ) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_adblock),
                    subtitle = stringResource(R.string.settings_adblock_hint),
                    checked = state.isAdBlockEnabled,
                    onCheckedChange = { state.isAdBlockEnabled = it }
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_https_only),
                    subtitle = stringResource(R.string.settings_https_only_hint),
                    checked = state.httpsOnly,
                    onCheckedChange = { state.updateHttpsOnly(it) }
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_clear_on_exit),
                    subtitle = null,
                    checked = state.clearHistoryOnExit,
                    onCheckedChange = { state.updateClearHistoryOnExit(it) }
                )
                SettingsRow(
                    title = stringResource(R.string.settings_clear_history_now),
                    subtitle = null,
                    onClick = { showClearHistoryDialog = true }
                )
            }

            SettingsCategory(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.settings_about)
            ) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.onSurface) },
                    supportingContent = { Text(stringResource(R.string.settings_about_tagline), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_version), color = MaterialTheme.colorScheme.onSurface) },
                    supportingContent = { Text(BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        }
    }

    if (showEngineDialog) {
        AlertDialog(
            onDismissRequest = { showEngineDialog = false },
            title = { Text(stringResource(R.string.settings_search_engine)) },
            text = {
                Column {
                    SearchEngine.entries.forEach { engine ->
                        TextButton(
                            onClick = {
                                state.selectedSearchEngine = engine
                                showEngineDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = state.selectedSearchEngine == engine,
                                onClick = null
                            )
                            Text(
                                text = engine.label,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = BaphometDimens.SpaceS)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEngineDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text(stringResource(R.string.settings_theme)) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.System -> stringResource(R.string.settings_theme_system)
                            ThemeMode.Dark -> stringResource(R.string.settings_theme_dark)
                            ThemeMode.Light -> stringResource(R.string.settings_theme_light)
                        }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                state.updateThemeMode(mode)
                                showThemeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(selected = state.themeMode == mode, onClick = null)
                            Text(
                                text = label,
                                modifier = Modifier.padding(start = BaphometDimens.SpaceS)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.settings_clear_history_now)) },
            text = { Text(stringResource(R.string.settings_clear_history_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    state.clearHistory()
                    showClearHistoryDialog = false
                }) {
                    Text(stringResource(R.string.action_clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsCategory(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = BaphometDimens.SpaceS)) {
        RowHeader(icon = icon, title = title)
        content()
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = BaphometDimens.SpaceL),
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun RowHeader(icon: ImageVector, title: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BaphometDimens.SpaceL, vertical = BaphometDimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = BaphometDimens.SpaceM)
        )
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Surface(onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BaphometDimens.SpaceL, vertical = BaphometDimens.SpaceM)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BaphometDimens.SpaceXS)
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BaphometDimens.SpaceL, vertical = BaphometDimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = BaphometDimens.SpaceXS)
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
