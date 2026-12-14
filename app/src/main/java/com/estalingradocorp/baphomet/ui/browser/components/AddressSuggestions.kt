package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.browser.HistoryEntry

@Composable
fun AddressSuggestions(
    state: BrowserState,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val query = state.editingText
    if (query.isBlank()) return

    val suggestions = rememberSuggestions(state, query)

    if (suggestions.isEmpty()) return

    DisposableEffect(Unit) {
        onDispose { state.addressSuggestionsBounds = null }
    }

    Surface(
        modifier = modifier
            .padding(horizontal = BaphometDimens.AddressBarMargin)
            .padding(bottom = BaphometDimens.SpaceS)
            .fillMaxWidth()
            .wrapContentHeight()
            .onGloballyPositioned { state.addressSuggestionsBounds = it.boundsInWindow() },
        shape = RoundedCornerShape(BaphometDimens.CornerMedium),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth()
        ) {
            items(suggestions) { entry ->
                SuggestionRow(
                    entry = entry,
                    onClick = { onSelect(entry.url) }
                )
                if (entry != suggestions.last()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = BaphometDimens.SpaceL),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberSuggestions(state: BrowserState, query: String): List<HistoryEntry> {
    // dataVersion cambia en cada mutación (alta/baja de favoritos, historial,
    // quick links): evita el bug del cacheo por tamaño de lista, donde
    // reemplazar un ítem por otro del mismo tamaño dejaba sugerencias viejas.
    return androidx.compose.runtime.remember(query, state.dataVersion) {
        val allSources = mutableListOf<HistoryEntry>()
        
        // Agregar favoritos
        state.favorites.forEach { 
            allSources.add(HistoryEntry(it.title, it.url, Long.MAX_VALUE)) // Máxima prioridad por ser favorito
        }
        
        // Agregar QuickLinks
        state.quickLinks.forEach { 
            allSources.add(HistoryEntry(it.first, it.second, Long.MAX_VALUE - 1))
        }
        
        // Agregar historial
        allSources.addAll(state.history)

        allSources
            .filter {
                it.title.contains(query, ignoreCase = true) ||
                it.url.contains(query, ignoreCase = true)
            }
            .distinctBy { it.url } // Evitar duplicados entre fuentes
            .sortedWith(compareByDescending<HistoryEntry> {
                // Prioridad 1: URL empieza exactamente con la consulta
                it.url.removePrefix("https://").removePrefix("http://").startsWith(query, ignoreCase = true)
            }.thenByDescending {
                // Prioridad 2: Título empieza exactamente con la consulta
                it.title.startsWith(query, ignoreCase = true)
            }.thenByDescending {
                // Prioridad 3: Recencia / Tipo de fuente
                it.timestamp
            })
            .take(5)
    }
}

@Composable
private fun SuggestionRow(
    entry: HistoryEntry,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = BaphometDimens.SpaceL, vertical = BaphometDimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier
                .padding(start = BaphometDimens.SpaceM)
                .weight(1f)
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
