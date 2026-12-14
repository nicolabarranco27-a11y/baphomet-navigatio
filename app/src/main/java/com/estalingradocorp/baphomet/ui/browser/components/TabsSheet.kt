package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.estalingradocorp.baphomet.R
import androidx.compose.ui.platform.LocalContext
import com.estalingradocorp.baphomet.core.privacy.BiometricGate
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.core.theme.BaphometPrivateSurface
import com.estalingradocorp.baphomet.core.theme.BaphometSurfaceElevated
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.browser.BrowserTab
import java.net.URI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsSheet(
    state: BrowserState,
    onDismiss: () -> Unit
) {
    val tabsContext = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.7f)
                .padding(horizontal = BaphometDimens.SpaceL)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tabs_open),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (state.tabs.size > 1) {
                    TextButton(onClick = {
                        state.closeAllTabs()
                        BiometricGate.reset()
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.tabs_close_all))
                    }
                }
                IconButton(onClick = {
                    state.newTab()
                    onDismiss()
                }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.tabs_new_tab))
                }
            }

            Spacer(modifier = Modifier.height(BaphometDimens.SpaceS))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = BaphometDimens.SpaceL),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(state.tabs, key = { it.id }) { tab ->
                    TabCard(
                        tab = tab,
                        isActive = tab.id == state.currentTabId,
                        onSelect = {
                            if (tab.isPrivate) {
                                val activity = tabsContext as? android.app.Activity
                                if (activity != null) {
                                    BiometricGate.requireAuth(activity) {
                                        state.selectTab(tab.id)
                                        onDismiss()
                                    }
                                } else {
                                    android.widget.Toast.makeText(
                                        tabsContext,
                                        R.string.biometric_unavailable,
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            } else {
                                state.selectTab(tab.id)
                                onDismiss()
                            }
                        },
                        onClose = {
                            state.closeTab(tab.id)
                            if (state.tabs.none { it.isPrivate }) BiometricGate.reset()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCard(
    tab: BrowserTab,
    isActive: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit
) {
    val containerColor =
        if (tab.isPrivate) BaphometPrivateSurface else BaphometSurfaceElevated

    Card(
        onClick = onSelect,
        modifier = Modifier
            .padding(BaphometDimens.SpaceS)
            .fillMaxWidth()
            .height(120.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = if (isActive)
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        else
            null,
        shape = MaterialTheme.shapes.small
    ) {
        Column(modifier = Modifier.padding(BaphometDimens.SpaceM)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tab.isPrivate) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = stringResource(R.string.tabs_private),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(BaphometDimens.SpaceS))
                    Text(
                        text = stringResource(R.string.tabs_private),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.padding(0.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (tab.title.isNotBlank()) tab.title else hostOrPlaceholder(tab),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun hostOrPlaceholder(tab: BrowserTab): String = try {
    if (tab.url.isBlank()) "" else URI(tab.url).host ?: tab.url
} catch (e: Exception) {
    tab.url
}
