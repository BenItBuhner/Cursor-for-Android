package com.cursorforandroid.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The name the app's copy gives the service: "Grok Build" since the 2026-12-01 rename, or "Cursor" again while
 * Settings › Appearance › "Cursor naming" is on. Snapshot state, so a screen that read [name] while composing redraws
 * the moment the switch flips; copy built off the UI thread reads the value of the moment.
 *
 * Only words change. Hosts, package names, RPC names and the server's own model names ("Cursor Grok 4.6") are the
 * service's and stay as they are either way; so does the launcher label, which Android reads from the manifest.
 */
object Brand {
    private const val GROK_BUILD = "Grok Build"
    private const val CURSOR = "Cursor"

    /** Set from the stored preference at start and whenever the switch moves (see `AppGraph`). */
    var cursorNaming: Boolean by mutableStateOf(false)

    /** "Grok Build", or "Cursor" with Cursor naming on. */
    val name: String get() = if (cursorNaming) CURSOR else GROK_BUILD

    /** [text] with "Grok Build" said as [name], for copy written down once, ahead of the switch (an enum's label). */
    fun words(text: String): String = if (cursorNaming) text.replace(GROK_BUILD, CURSOR) else text

    /** " (formerly Cursor)" after the name while it is Grok Build; nothing once the name is Cursor itself. */
    val formerly: String get() = if (cursorNaming) "" else " (formerly Cursor)"
}
