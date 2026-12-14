package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.clickable
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.core.theme.BaphometPrivateSurface
import com.estalingradocorp.baphomet.core.theme.BaphometSurfaceElevated
import com.estalingradocorp.baphomet.ui.browser.BrowserState
import com.estalingradocorp.baphomet.ui.browser.BrowserTab
import java.net.URI

@Composable
fun AddressBar(
    state: BrowserState,
    tab: BrowserTab,
    onNextTab: () -> Unit,
    onPrevTab: () -> Unit,
    onOpenTabs: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // Texto editable: mientras se edita, es la fuente de verdad.
    // No se sincroniza automáticamente con tab.url — sólo se inicializa al entrar en
    // modo edición por primera vez en esta sesión de edición.
    var textValue by remember(tab.id) {
        mutableStateOf(TextFieldValue(text = tab.url, selection = TextRange(tab.url.length)))
    }

    // Rastrea si el usuario ya interactuó en esta sesión de edición para no restaurar
    // automáticamente tab.url y pisar lo que el usuario está escribiendo.
    var editingInProgress by remember(tab.id) { mutableStateOf(false) }

    // Al entrar en modo edición (false -> true) sincronizamos UNA vez con tab.url,
    // solicitamos foco y marcamos que el usuario aún no ha tocado el texto.
    LaunchedEffect(state.addressEditing, tab.id) {
        if (state.addressEditing) {
            if (!editingInProgress) {
                textValue = TextFieldValue(
                    text = tab.url,
                    selection = TextRange(0, tab.url.length)
                )
                state.editingText = textValue.text
                focusRequester.requestFocus()
                editingInProgress = true
            }
        } else {
            editingInProgress = false
        }
    }

    // La barra mantiene tamaño y posición constantes; no se expande al ganar foco.

    val surfaceColor =
        if (tab.isPrivate) BaphometPrivateSurface else BaphometSurfaceElevated

    Column {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = BaphometDimens.AddressBarMargin,
                    vertical = 0.dp
                )
                .height(BaphometDimens.AddressBarHeight)
                .onGloballyPositioned { coords ->
                    state.addressBarBounds = coords.boundsInWindow()
                }
                .then(
                    if (state.addressEditing) {
                        Modifier
                    } else {
                        Modifier
                            .browserGestures(
                                onNextTab = onNextTab,
                                onPrevTab = onPrevTab,
                                onOpenTabs = onOpenTabs
                            )
                            .clickable { state.addressEditing = true }
                    }
                ),
            shape = CircleShape,
            color = surfaceColor,
            // Color de contenido explícito: con colores propios el Surface no
            // puede derivarlo del esquema y los iconos quedan invisibles.
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BaphometDimens.SpaceM),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    tab.isPrivate -> Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = stringResource(R.string.tabs_private)
                    )
                    tab.url.startsWith("https://") -> Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null
                    )
                }

                if (state.addressEditing) {
                    BasicTextField(
                        value = textValue,
                        onValueChange = { newValue ->
                            textValue = newValue
                            state.editingText = newValue.text
                            editingInProgress = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(BaphometDimens.AddressBarHeight)
                            .padding(horizontal = BaphometDimens.SpaceM)
                            .focusRequester(focusRequester)
                            .wrapContentHeight(Alignment.CenterVertically),
                        textStyle = TextStyle(
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                state.navigate(textValue.text)
                                focusManager.clearFocus()
                            }
                        )
                    )
                    // X: borra el texto editable, mantiene el modo edición y el foco.
                    IconButton(onClick = {
                        textValue = TextFieldValue(text = "", selection = TextRange(0))
                        state.editingText = ""
                        editingInProgress = true
                        focusRequester.requestFocus()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                } else {
                    Text(
                        text = when {
                            tab.isHome -> if (tab.isPrivate)
                                stringResource(R.string.address_bar_private_hint)
                            else
                                stringResource(R.string.address_bar_hint)
                            else -> displayHost(tab.url)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = BaphometDimens.SpaceM),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (tab.isHome)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else
                            MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun displayHost(url: String): String =
    try {
        URI(url).host ?: url
    } catch (e: Exception) {
        url
    }
