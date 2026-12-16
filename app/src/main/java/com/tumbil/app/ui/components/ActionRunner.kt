package com.tumbil.app.ui.components

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Runs a mutating action and reports failures in [snackbar] instead of
 * crashing the screen.
 *
 * Use it for every UI write that can throw a domain `require`.
 */
fun CoroutineScope.runAction(
    snackbar: SnackbarHostState,
    action: () -> Unit,
) {
    launch {
        runCatching { action() }
            .onFailure { snackbar.showSnackbar(it.message ?: "Something went wrong") }
    }
}
