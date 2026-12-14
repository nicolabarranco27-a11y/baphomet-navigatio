package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.ui.browser.DownloadItem
import com.estalingradocorp.baphomet.ui.browser.BrowserState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsSheet(
    state: BrowserState,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = stringResource(R.string.downloads_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = BaphometDimens.SpaceL)
        )
        if (state.downloads.isEmpty()) {
            Text(
                text = stringResource(R.string.downloads_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(BaphometDimens.SpaceXL)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(BaphometDimens.SpaceL)
            ) {
                items(state.downloads) { item ->
                    Column {
                        Text(
                            text = item.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = BaphometDimens.SpaceS),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
