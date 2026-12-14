package com.estalingradocorp.baphomet.ui.browser.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.privacy.BiometricGate
import com.estalingradocorp.baphomet.core.theme.BaphometBorderSubtle
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.core.theme.BaphometObsidian
import com.estalingradocorp.baphomet.ui.browser.AppScreen
import com.estalingradocorp.baphomet.ui.browser.BrowserState

private val MenuShape = RoundedCornerShape(20.dp)

@Composable
fun BrowserMenu(
    expanded: Boolean,
    state: BrowserState,
    webView: android.webkit.WebView?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showFindDialog by remember { mutableStateOf(false) }
    val tab = state.currentTab

    if (expanded) {
        Popup(
            alignment = Alignment.TopEnd,
            onDismissRequest = onDismiss,
            properties = PopupProperties(focusable = true)
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandIn(expandFrom = Alignment.TopEnd),
                exit = fadeOut() + shrinkOut(shrinkTowards = Alignment.TopEnd)
            ) {
                Column(
                    modifier = Modifier
                        .width(260.dp)
                        .padding(end = BaphometDimens.SpaceL, top = BaphometDimens.SpaceL)
                        .clip(MenuShape)
                        .background(BaphometObsidian)
                        .border(1.dp, BaphometBorderSubtle, MenuShape)
                        .padding(BaphometDimens.SpaceS)
                ) {
                    MenuRow(
                        icon = { Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_new_tab),
                        onClick = {
                            state.newTab()
                            onDismiss()
                        }
                    )
                    MenuRow(
                        icon = { Icon(Icons.Outlined.VisibilityOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_new_private_tab),
                        onClick = {
                            val activity = context as? android.app.Activity
                            if (activity != null) {
                                BiometricGate.requireAuth(activity) { state.newTab(private = true) }
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    R.string.biometric_unavailable,
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                            onDismiss()
                        }
                    )
                    MenuDivider()
                    MenuRow(
                        icon = { Icon(Icons.Outlined.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_history),
                        onClick = { state.currentScreen = AppScreen.History; onDismiss() }
                    )
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Star, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_favorites),
                        onClick = { state.currentScreen = AppScreen.Favorites; onDismiss() }
                    )
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_downloads),
                        onClick = { state.showDownloads = true; onDismiss() }
                    )
                    MenuDivider()
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Bookmark, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = if (state.isFavorite(tab.url))
                            stringResource(R.string.menu_remove_favorite)
                        else
                            stringResource(R.string.menu_add_favorite),
                        enabled = !tab.isHome && !tab.isPrivate,
                        onClick = {
                            state.toggleFavorite(tab.title, tab.url)
                            onDismiss()
                        }
                    )
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Share, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_share),
                        enabled = !tab.isHome,
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, tab.url)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                            onDismiss()
                        }
                    )
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_find_in_page),
                        enabled = !tab.isHome,
                        onClick = {
                            showFindDialog = true
                            onDismiss()
                        }
                    )
                    MenuDivider()
                    MenuRow(
                        icon = { Icon(Icons.Outlined.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        label = stringResource(R.string.menu_settings),
                        onClick = { state.currentScreen = AppScreen.Settings; onDismiss() }
                    )
                }
            }
        }
    }

    if (showFindDialog) {
        FindInPageDialog(
            onFind = { query ->
                if (query.isBlank()) webView?.clearMatches() else webView?.findAllAsync(query)
            },
            onClear = { webView?.clearMatches() },
            onDismiss = {
                // Siempre limpiar el resaltado al cerrar el diálogo.
                webView?.clearMatches()
                showFindDialog = false
            }
        )
    }
}

@Composable
private fun MenuRow(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BaphometDimens.CornerMedium))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = BaphometDimens.SpaceM, vertical = BaphometDimens.SpaceM),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled)
                MaterialTheme.colorScheme.onSurface
            else
                MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = BaphometDimens.SpaceM)
        )
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        color = BaphometBorderSubtle,
        modifier = Modifier.padding(vertical = BaphometDimens.SpaceXS)
    )
}

@Composable
private fun FindInPageDialog(
    onFind: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_find_in_page)) },
        text = {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onFind(it)
                },
                singleLine = true,
                label = { Text(stringResource(R.string.find_in_page_hint)) }
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                query = ""
                onClear()
                onDismiss()
            }) {
                Text(stringResource(R.string.action_clear))
            }
        }
    )
}
