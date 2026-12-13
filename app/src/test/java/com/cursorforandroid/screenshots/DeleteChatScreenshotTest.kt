package com.cursorforandroid.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.ui.agents.AgentsViewModel
import com.cursorforandroid.ui.agents.DeleteChatDialog
import com.cursorforandroid.ui.components.CursorSnackbarHost
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.ThemeMode
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Deleting a chat: the confirmation, dark and light, and the toast once the server has removed it. */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-notnight-840dpi")
class DeleteChatScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val outDir = File(System.getProperty("user.dir"), "../screenshots").normalize()

    private fun frame(name: String, mode: ThemeMode = ThemeMode.Dark, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CursorTheme(mode = mode) {
                CompositionLocalProvider(LocalRippleConfiguration provides null) {
                    Box(Modifier.fillMaxSize().background(CursorTheme.colors.canvas)) { content() }
                }
            }
        }
        compose.mainClock.advanceTimeBy(900)
        captureScreenRoboImage(File(outDir, "$name.png").path, RoborazziOptions())
    }

    @Test
    fun dialog() = frame("1189_delete_chat_dialog") { DeleteChatDialog(CHAT, onConfirm = {}, onDismiss = {}) }

    @Test
    fun dialogLight() = frame("1190_delete_chat_dialog_light", ThemeMode.Light) {
        DeleteChatDialog(CHAT, onConfirm = {}, onDismiss = {})
    }

    @Test
    fun deletedToast() = frame("1191_chat_deleted_toast") {
        val state = remember { SnackbarHostState() }
        LaunchedEffect(Unit) { state.showSnackbar(AgentsViewModel.DELETED_NOTICE) }
        Box(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
            CursorSnackbarHost(state, Modifier.align(Alignment.BottomCenter))
        }
    }

    private companion object {
        const val CHAT = "Fix flaky checkout test"
    }
}
