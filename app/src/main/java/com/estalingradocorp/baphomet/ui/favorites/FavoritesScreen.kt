package com.estalingradocorp.baphomet.ui.favorites

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.core.theme.BaphometSurfaceElevated
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.components.EmptyState
import com.estalingradocorp.baphomet.ui.components.ScreenHeader
import java.net.URI

@Composable
fun FavoritesScreen(
    state: BrowserState,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader(
                title = stringResource(R.string.favorites_title),
                onBack = onBack
            )

            if (state.favorites.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.favorites_empty),
                    hint = stringResource(R.string.favorites_empty_hint)
                )
            } else {
                // Accesos rápidos (fila superior)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BaphometDimens.SpaceL)
                ) {
                    items(state.favorites) { fav ->
                        Card(
                            onClick = { state.navigate(fav.url); onBack() },
                            shape = MaterialTheme.shapes.small,
                            colors = CardDefaults.cardColors(containerColor = BaphometSurfaceElevated),
                            modifier = Modifier
                                .padding(end = BaphometDimens.SpaceS)
                                .size(width = 120.dp, height = 48.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(BaphometDimens.SpaceS),
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                            ) {
                                Text(
                                    text = hostOf(fav.url),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = BaphometDimens.SpaceL)
                ) {
                    items(state.favorites) { fav ->
                        Surface(onClick = { state.navigate(fav.url); onBack() }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = BaphometDimens.SpaceL,
                                    vertical = BaphometDimens.SpaceS
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = BaphometDimens.SpaceM)
                            ) {
                                Text(fav.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                Text(
                                    fav.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            IconButton(onClick = { state.removeFavorite(fav.url) }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

private fun hostOf(url: String): String = try {
    URI(url).host ?: url
} catch (e: Exception) {
    url
}
