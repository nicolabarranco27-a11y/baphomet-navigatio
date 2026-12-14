package com.estalingradocorp.baphomet.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometCharcoal
import com.estalingradocorp.baphomet.core.theme.BaphometDimText
import com.estalingradocorp.baphomet.core.theme.BaphometNeutralIcon
import com.estalingradocorp.baphomet.core.theme.BaphometBorderSubtle
import com.estalingradocorp.baphomet.core.theme.BaphometPrivateSurface
import com.estalingradocorp.baphomet.core.theme.BaphometSuccess
import com.estalingradocorp.baphomet.ui.browser.BrowserState

private val PurgeRed = Color(0xFFFF5252)
private val CounterCyan = Color(0xFF00E5FF)
private val CounterViolet = Color(0xFF6E56CF)

private data class BrandTile(
    val label: String,
    val url: String,
    val background: Color,
    val letter: String,
    val letterColor: Color
)

private val defaultTiles = listOf(
    BrandTile("EstalingradoCorp", "https://estalingradocorp.github.io/EstalingradoCorp/index.html#", Color(0xFF1F262C), "E", Color.White)
)

/** Color de marca reconocible según dominio conocido; gris neutro si es desconocido. */
private fun tileFor(label: String, url: String): BrandTile {
    defaultTiles.firstOrNull { url.contains(it.url.removePrefix("https://").removePrefix("www."), ignoreCase = true) }
        ?.let { return it.copy(label = label) }
    return BrandTile(
        label = label.ifBlank { url },
        url = url,
        background = BaphometCharcoal,
        letter = (label.firstOrNull() ?: '?').uppercaseChar().toString(),
        letterColor = Color.White
    )
}

@Composable
fun HomeScreen(
    isPrivate: Boolean,
    state: BrowserState? = null
) {
    val bgColor = if (isPrivate) BaphometPrivateSurface else MaterialTheme.colorScheme.background

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgColor,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // La app es edge-to-edge: el Inicio respeta sus propios insets
                // para no quedar tapado por la barra de estado ni la de navegación.
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- IDENTIDAD DE MARCA con resplandor ambiental ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 88.dp),
                contentAlignment = Alignment.Center
            ) {
                // Glow radial sutil detrás del hexágono
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                radius = 240f
                            )
                        )
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(72.dp)
                            .alpha(0.20f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = BaphometNeutralIcon
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.home_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = BaphometDimText
                    )
                }
            }

            // --- PRIVACY DASHBOARD con gradiente ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 40.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(BaphometCharcoal, Color(0xFF121820))
                        )
                    )
                    .border(1.dp, BaphometBorderSubtle, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DashboardMetric(
                        label = stringResource(R.string.home_ads_blocked),
                        value = state?.adsBlockedCount ?: 0,
                        accent = CounterCyan,
                        modifier = Modifier.weight(1f)
                    )
                    DashboardMetric(
                        label = stringResource(R.string.home_trackers_blocked),
                        value = state?.trackersBlockedCount ?: 0,
                        accent = CounterViolet,
                        modifier = Modifier.weight(1f)
                    )
                    // Purga rápida
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { state?.requestPurge() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .border(1.dp, BaphometBorderSubtle, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalFireDepartment,
                                contentDescription = stringResource(R.string.home_purge),
                                tint = PurgeRed
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_purge),
                            style = MaterialTheme.typography.labelSmall,
                            color = BaphometDimText,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            var showAddDialog by remember { mutableStateOf(false) }
            var editingLink by remember { mutableStateOf<Pair<String, String>?>(null) }
            val links = state?.quickLinks?.map { tileFor(it.first, it.second) } ?: emptyList()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 32.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                links.forEach { tile ->
                    BrandTileItem(
                        tile = tile,
                        onOpen = { state?.navigate(tile.url) },
                        onRemove = {
                            // Mantener presionado abre el diálogo de edición;
                            // nunca se borra sin confirmación del usuario.
                            state?.quickLinks
                                ?.firstOrNull { it.second == tile.url }
                                ?.let { editingLink = it }
                        }
                    )
                }
                // Los accesos creados en privado no se escriben en el perfil normal.
                if (!isPrivate) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { showAddDialog = true }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(Color(0xFF1F262C), CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.home_quick_add),
                                tint = BaphometNeutralIcon
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_quick_add),
                            style = MaterialTheme.typography.labelSmall,
                            color = BaphometDimText
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(120.dp))

            if (showAddDialog) {
                AddQuickLinkDialog(
                    onAdd = { title, url -> state?.addQuickLink(title, url) },
                    onDismiss = { showAddDialog = false }
                )
            }

            editingLink?.let { link ->
                EditQuickLinkDialog(
                    link = link,
                    onSave = { title, url -> state?.updateQuickLink(link, title, url) },
                    onDelete = { state?.removeQuickLink(link) },
                    onDismiss = { editingLink = null }
                )
            }
        }
    }
}

@Composable
private fun AddQuickLinkDialog(
    onAdd: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_quick_add)) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.quicklink_name)) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.quicklink_url)) }
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    if (url.isNotBlank()) {
                        onAdd(title.ifBlank { url }, url.trim())
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.home_quick_add))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun EditQuickLinkDialog(
    link: Pair<String, String>,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(link.first) }
    var url by remember { mutableStateOf(link.second) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quicklink_edit)) },
        text = {
            Column {
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.quicklink_name)) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.quicklink_url)) }
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = {
                    if (url.isNotBlank()) {
                        onSave(title, url.trim())
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDelete) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.error
                )
            }
        }
    )
}

@Composable
private fun DashboardMetric(label: String, value: Int, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = BaphometDimText,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BrandTileItem(tile: BrandTile, onOpen: () -> Unit, onRemove: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .combinedClickable(onClick = onOpen, onLongClick = onRemove)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(tile.background, CircleShape)
                .border(1.dp, BaphometBorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tile.letter,
                color = tile.letterColor,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = tile.label,
            style = MaterialTheme.typography.labelSmall,
            color = BaphometDimText
        )
    }
}
