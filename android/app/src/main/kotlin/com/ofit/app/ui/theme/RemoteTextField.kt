package com.ofit.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * A text field on a TV remote (issue #2). Moving the remote's focus through a search box must not
 * throw a keyboard over the screen, nor trap the remote (a text field takes the arrows for its
 * cursor). So until OK is pressed on it, the field is just a stop on the way: the arrows move on,
 * and OK opens the keyboard. While typing, left and right move the cursor and up and down leave.
 * Touch is unchanged.
 */
fun Modifier.remoteTextField(): Modifier = composed {
    val keyboard = LocalSoftwareKeyboardController.current
    val inputMode = LocalInputModeManager.current
    val focusManager = LocalFocusManager.current
    var typing by remember { mutableStateOf(false) }
    this
        .onFocusChanged { state ->
            if (!state.isFocused) typing = false
            else if (inputMode.inputMode == InputMode.Keyboard && !typing) keyboard?.hide()
        }
        .onPreviewKeyEvent { e ->
            if (inputMode.inputMode != InputMode.Keyboard) return@onPreviewKeyEvent false
            val direction = when (e.key) {
                Key.DirectionUp -> FocusDirection.Up
                Key.DirectionDown -> FocusDirection.Down
                Key.DirectionLeft -> if (typing) null else FocusDirection.Left
                Key.DirectionRight -> if (typing) null else FocusDirection.Right
                else -> null
            }
            val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
            when {
                direction != null -> {
                    if (e.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                    true
                }
                ok && !typing -> {
                    if (e.type == KeyEventType.KeyUp) { typing = true; keyboard?.show() }
                    true
                }
                else -> false
            }
        }
}

/**
 * A slider on a TV remote (issue #5): Material's slider takes Up and Down to change its value, so a
 * remote that reached it could never leave, and the music apps listed below the sound sliders were
 * out of reach. With the remote, Up and Down move on and Left and Right still change the value.
 * Touch is unchanged.
 */
fun Modifier.remoteSlider(): Modifier = composed {
    val inputMode = LocalInputModeManager.current
    val focusManager = LocalFocusManager.current
    this.onPreviewKeyEvent { e ->
        if (inputMode.inputMode != InputMode.Keyboard) return@onPreviewKeyEvent false
        val direction = when (e.key) {
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onPreviewKeyEvent false
        }
        if (e.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
        true
    }
}
