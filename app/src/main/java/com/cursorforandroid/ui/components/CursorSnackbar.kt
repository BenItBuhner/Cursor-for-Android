package com.cursorforandroid.ui.components

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cursorforandroid.ui.theme.CursorTheme

/** The app's toast: one line on the elevated surface, as the chat screen's own (see ConversationScreen). */
@Composable
fun CursorSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    SnackbarHost(state, modifier) { data ->
        Snackbar(
            snackbarData = data,
            containerColor = colors.elevated,
            contentColor = colors.textPrimary,
            shape = CursorTheme.shapes.lg,
        )
    }
}
