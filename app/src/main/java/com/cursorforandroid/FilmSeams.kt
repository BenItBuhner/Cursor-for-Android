package com.cursorforandroid

import com.cursorforandroid.data.media.AudioCapture
import com.cursorforandroid.data.update.UpdateManager

/** TEMPORARY, announcement films only (never merge): the device's side of things a film cannot have. */
object FilmSeams {
    /** A microphone for the composer's dictation, and the clock its timer reads. */
    @Volatile var capture: (() -> AudioCapture)? = null
    @Volatile var clock: (() -> Long)? = null

    /** The updater, over a scripted release list and device. */
    @Volatile var updates: UpdateManager? = null
}
