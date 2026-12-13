package com.cursorforandroid.ui.projects

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.ThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The New Project dialog's behaviour: what closes it, what keeps it, and the model list's retry. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-night-420dpi")
class NewProjectDialogTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var dismissed = 0
    private var retried = 0

    private fun show(modelsUnavailable: Boolean = false) {
        compose.setContent {
            CursorTheme(mode = ThemeMode.Dark) {
                NewProjectDialog(
                    initialName = "",
                    initialAppearance = null,
                    repositories = emptyList(),
                    repositoriesLoading = false,
                    busy = false,
                    error = null,
                    onRefreshRepositories = {},
                    onConfirm = {},
                    onDismiss = { dismissed++ },
                    model = null,
                    modelsLoading = false,
                    modelsUnavailable = modelsUnavailable,
                    onOpenModels = {},
                    onRetryModels = { retried++ },
                )
            }
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(NewProjectTags.DIALOG).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun tapOffCard() = compose.onNodeWithTag(NewProjectTags.SCRIM).performTouchInput { click(Offset(8f, 8f)) }

    @Test
    fun `Create Project stays off until the Project has a name and a repository`() {
        show()
        val create = compose.onAllNodes(hasText(NewProjectCopy.CREATE)).fetchSemanticsNodes()
        assertThat(create).isNotEmpty()
        compose.onAllNodes(hasText(NewProjectCopy.CREATE)).onFirst().assertIsNotEnabled()

        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Billing launch")
        compose.onAllNodes(hasText(NewProjectCopy.CREATE)).onFirst().assertIsNotEnabled()
    }

    @Test
    fun `a tap off an untouched card closes the dialog`() {
        show()
        tapOffCard()
        compose.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun `a tap off the card keeps a name that was typed`() {
        show()
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Billing launch")
        tapOffCard()
        compose.waitForIdle()
        tapOffCard()
        compose.waitForIdle()
        assertThat(dismissed).isEqualTo(0)
        compose.onNodeWithTag(NewProjectTags.DIALOG).assertIsDisplayed()
    }

    @Test
    fun `a model list that failed to load offers Retry`() {
        show(modelsUnavailable = true)
        compose.onAllNodes(hasText(NewProjectCopy.MODELS_FAILED)).onFirst().assertIsDisplayed()
        compose.onNodeWithTag(NewProjectTags.RETRY_MODELS).assertIsEnabled().performClick()
        assertThat(retried).isEqualTo(1)
    }
}
