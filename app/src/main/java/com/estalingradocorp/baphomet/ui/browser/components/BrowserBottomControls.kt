package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.ui.browser.BrowserState

@Composable
fun BrowserBottomControls(
    state: BrowserState,
    webView: android.webkit.WebView,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit
) {
    val tab = state.currentTab

    // Contenido compacto: el fondo (píldora translúcida) lo aporta el contenedor.
    Row(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .height(BaphometDimens.TouchTargetMin),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onHome,
            enabled = !tab.isHome
        ) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = stringResource(R.string.action_home)
            )
        }
        IconButton(
            onClick = {
                if (webView.canGoBack()) webView.goBack()
                tab.updateNavState(webView)
            },
            enabled = tab.canGoBack
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back)
            )
        }
        IconButton(
            onClick = {
                if (webView.canGoForward()) webView.goForward()
                tab.updateNavState(webView)
            },
            enabled = tab.canGoForward
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.action_forward)
            )
        }
        IconButton(
            onClick = {
                webView.reload()
                tab.updateNavState(webView)
            },
            enabled = !tab.isHome
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = stringResource(R.string.action_refresh)
            )
        }

        // Contador de pestañas
        val tabsDescription = stringResource(R.string.tabs_open)
        IconButton(
            onClick = onOpenTabs,
            modifier = Modifier.semantics { contentDescription = tabsDescription }
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = state.tabs.size.toString(),
                    modifier = Modifier.padding(
                        horizontal = BaphometDimens.SpaceS,
                        vertical = 2.dp
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
