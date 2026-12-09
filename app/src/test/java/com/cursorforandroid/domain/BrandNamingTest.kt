package com.cursorforandroid.domain

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.data.local.PreferencesStore
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Cursor naming switch: off, the app says Grok Build (formerly Cursor); on, it says Cursor and drops the
 * "formerly". The choice is kept on the device, and copy on screen turns the moment the switch moves.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BrandNamingTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() {
        Brand.cursorNaming = false
    }

    @Test
    fun `off, the app says Grok Build, formerly Cursor`() {
        Brand.cursorNaming = false
        assertThat(Brand.name).isEqualTo("Grok Build")
        assertThat(Brand.formerly).isEqualTo(" (formerly Cursor)")
        assertThat(Brand.words("Ask Grok Build anything")).isEqualTo("Ask Grok Build anything")
    }

    @Test
    fun `on, the app says Cursor everywhere, with no formerly`() {
        Brand.cursorNaming = true
        assertThat(Brand.name).isEqualTo("Cursor")
        assertThat(Brand.formerly).isEmpty()
        val said = Brand.words("Grok Build is working. Grok Build will tell you.")
        assertThat(said).isEqualTo("Cursor is working. Cursor will tell you.")
        assertThat(Brand.words("Nothing branded here")).isEqualTo("Nothing branded here")
    }

    @Test
    fun `the choice is kept on the device, off until set`() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesStore(context)
        assertThat(prefs.cursorNaming.first()).isFalse()
        prefs.setCursorNaming(true)
        assertThat(PreferencesStore(context).cursorNaming.first()).isTrue()
        prefs.setCursorNaming(false)
        assertThat(prefs.cursorNaming.first()).isFalse()
    }

    @Test
    fun `copy on screen turns as soon as the switch moves`() {
        Brand.cursorNaming = false
        compose.setContent { Text("Use your ${Brand.name} account${Brand.formerly}.") }
        waitForText("Use your Grok Build account (formerly Cursor).")

        compose.runOnIdle { Brand.cursorNaming = true }
        waitForText("Use your Cursor account.")
    }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}
