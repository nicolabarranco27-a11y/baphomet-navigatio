package com.estalingradocorp.baphomet.ui.browser.components

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Gestos de navegación en la PillBar:
 * - Swipe horizontal derecha → pestaña anterior
 * - Swipe horizontal izquierda → pestaña siguiente
 * - Swipe hacia arriba → abrir listado de pestañas
 *
 * Modificador nombrado para mantener legible la construcción de la barra.
 */
fun Modifier.browserGestures(
    onNextTab: () -> Unit,
    onPrevTab: () -> Unit,
    onOpenTabs: () -> Unit
): Modifier = composed {

    var horizontalAccum by remember { mutableFloatStateOf(0f) }
    var verticalAccum by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 60.dp.toPx() }

    this
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (horizontalAccum > threshold) onPrevTab()
                    else if (horizontalAccum < -threshold) onNextTab()
                    horizontalAccum = 0f
                },
                onDragCancel = { horizontalAccum = 0f },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    horizontalAccum += dragAmount
                }
            )
        }
        .pointerInput(Unit) {
            detectVerticalDragGestures(
                onDragEnd = {
                    if (verticalAccum < -threshold) onOpenTabs()
                    verticalAccum = 0f
                },
                onDragCancel = { verticalAccum = 0f },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    verticalAccum += dragAmount
                }
            )
        }
}
