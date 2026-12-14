package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.estalingradocorp.baphomet.R
import com.estalingradocorp.baphomet.core.theme.BaphometDimens
import com.estalingradocorp.baphomet.core.theme.BaphometNeutralIcon
import com.estalingradocorp.baphomet.ui.browser.BrowserState

/**
 * Interruptor visual del Escudo Baphomet.
 * Solo maneja el estado ON/OFF del bloqueador (sin lógica de bloqueo adicional).
 */
@Composable
fun ShieldButton(
    state: BrowserState,
    onToggled: (Boolean) -> Unit
) {
    val active = state.isAdBlockEnabled
    IconButton(
        onClick = {
            state.isAdBlockEnabled = !active
            onToggled(state.isAdBlockEnabled)
        }
    ) {
        Icon(
            imageVector = Icons.Outlined.Shield,
            contentDescription = stringResource(
                if (active) R.string.shield_on else R.string.shield_off
            ),
            tint = if (active) MaterialTheme.colorScheme.primary else BaphometNeutralIcon
        )
    }
}

/**
 * Tarjeta de confirmación: muestra el último estado del escudo durante ~1s.
 * Reutiliza una sola tarjeta, actualizando el mensaje al estado más reciente.
 */
@Composable
fun ShieldToast(
    isActive: Boolean?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isActive != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 }
    ) {
        Surface(
            shape = RoundedCornerShape(BaphometDimens.CornerMedium),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Text(
                text = stringResource(
                    if (isActive == true) R.string.shield_on else R.string.shield_off
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    horizontal = BaphometDimens.SpaceL,
                    vertical = BaphometDimens.SpaceM
                )
            )
        }
    }
}
