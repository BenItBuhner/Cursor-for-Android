package com.cursorforandroid.screenshots

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.domain.Capabilities
import com.cursorforandroid.domain.RunStatus
import com.cursorforandroid.ui.components.CursorButton
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.CursorMenu
import com.cursorforandroid.ui.components.CursorMenuItem
import com.cursorforandroid.ui.components.CursorToggle
import com.cursorforandroid.ui.panel.ConversationPanel
import com.cursorforandroid.ui.panel.PanelActions
import com.cursorforandroid.ui.panel.PanelFixtures
import com.cursorforandroid.ui.panel.PanelState
import com.cursorforandroid.ui.panel.PanelTab
import com.cursorforandroid.ui.panel.PanelTabsState
import com.cursorforandroid.ui.panel.selecting
import com.cursorforandroid.ui.projects.NewProjectDialog
import com.cursorforandroid.ui.settings.SegmentedSwitch
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.ThemeMode
import com.cursorforandroid.util.AppClock
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * Review clips for the polish pass, drawn a frame at a time (16 ms of the clock each) and written under
 * `app/build/outputs/roborazzi/motion-demo/<scenario>/frame-NNN.png`, a tap marked on the frames it lasts: the right
 * pane's tabs, the agent tab's composer, the springier controls, and the New Project dialog. Asserts nothing; it is the
 * camera for the clips the pull request shows, and goes before it merges.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-night-420dpi")
class MotionDemoScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val root = File("build/outputs/roborazzi/motion-demo")
    private var scenario = ""
    private var kept = 0
    private var tap: Offset? = null
    private var tapFrames = 0

    @Before
    fun pinClock() {
        AppClock.nowMillis = { PanelFixtures.NOW }
    }

    @After
    fun restoreClock() {
        AppClock.nowMillis = System::currentTimeMillis
    }

    private fun begin(name: String) {
        scenario = name
        kept = 0
        File(root, name).deleteRecursively()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun frame() {
        compose.mainClock.advanceTimeByFrame()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MS))
        compose.waitForIdle()
        val file = File.createTempFile("motion-demo", ".png").apply { deleteOnExit() }
        captureScreenRoboImage(file.path, RoborazziOptions(taskType = RoborazziTaskType.Record))
        val bitmap = checkNotNull(BitmapFactory.decodeFile(file.path)).copy(Bitmap.Config.ARGB_8888, true)
        file.delete()
        tap?.takeIf { tapFrames > 0 }?.let { at ->
            tapFrames--
            Canvas(bitmap).drawCircle(at.x, at.y, 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66FFFFFF })
        }
        val dir = File(root, scenario).apply { mkdirs() }
        File(dir, "frame-%03d.png".format(kept++)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun frames(n: Int) = repeat(n) { frame() }

    /** A finger on [tag]'s centre, held for a few frames so the press shows, then lifted. */
    private fun tapOn(tag: String, hold: Int = 5, after: Int = 36) = tapOn(hasTestTag(tag), hold, after)

    private fun tapOn(matcher: SemanticsMatcher, hold: Int = 5, after: Int = 36) {
        val node = compose.onAllNodes(matcher, useUnmergedTree = true)[0]
        tap = node.fetchSemanticsNode().boundsInRoot.center
        tapFrames = hold + 8
        node.performTouchInput { down(center) }
        frames(hold)
        node.performTouchInput { up() }
        frames(after)
    }

    private fun tapText(text: String, hold: Int = 5, after: Int = 36) {
        val node = compose.onNodeWithText(text, useUnmergedTree = true)
        tap = node.fetchSemanticsNode().boundsInRoot.center
        tapFrames = hold + 8
        node.performTouchInput { down(center) }
        frames(hold)
        node.performTouchInput { up() }
        frames(after)
    }

    /** The panel over the whole phone, its tabs driven by the taps as the view model would drive them. */
    @OptIn(ExperimentalMaterial3Api::class)
    private fun showPanel(initial: PanelState) {
        var state by mutableStateOf(initial)
        val actions = object : PanelActions by PanelActions.None {
            override fun selectTab(tab: PanelTab) {
                state = state.copy(tabs = state.tabs.selecting(tab))
            }
            override fun closeTab(tab: PanelTab) {
                val tabs = state.tabs
                state = state.copy(tabs = PanelTabsState(tabs.open.filterNot { it.key == tab.key }, tabs.selectedKey.takeUnless { it == tab.key }))
            }
        }
        compose.setContent {
            CursorTheme(mode = ThemeMode.Dark) {
                CompositionLocalProvider(LocalRippleConfiguration provides null) {
                    Box(Modifier.fillMaxSize().background(CursorTheme.colors.canvas)) { ConversationPanel(state, actions, onClose = {}) }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun panelTabs() {
        showPanel(PanelFixtures.loaded().copy(capabilities = Capabilities.EXTENDED))
        begin("panel-tabs")
        frames(30)
        tapOn("app-changes", after = 48)
        frames(12)
        tapOn("changed-file-header", after = 40)
        tapOn("changed-file-header", after = 44)
        tapOn("panel-tab-add", after = 40)
        tapOn("panel-menu-pull-request", after = 52)
        tapOn("pr-pane-Changes", after = 40)
        tapOn("pr-pane-Checks", after = 40)
        tapOn("pr-pane-Reviews", after = 40)
        tapOn("panel-tab-add", after = 40)
        tapOn("panel-menu-files", after = 44)
        tapOn("files-tab-Repository", after = 40)
        tapOn(hasContentDescription("Close Files"), after = 44)
        tapOn("panel-tab-pull-request", after = 30)
        tapOn(hasContentDescription("Close PR", substring = true), after = 44)
        tapOn("panel-tab-changes", after = 30)
        tapOn(hasContentDescription("Close Changes"), after = 50)
    }

    @Test
    fun agentComposer() {
        val side = PanelFixtures.sideChats.first().copy(runStatus = RunStatus.RUNNING)
        val tab = PanelTab.Agent(side.id)
        showPanel(PanelFixtures.loaded().copy(tabs = PanelTabsState(open = listOf(tab), selectedKey = tab.key), tabAgents = mapOf(side.id to side)))
        begin("agent-composer")
        frames(30)
        val field = hasSetTextAction() and hasAnyAncestor(hasTestTag("agent-composer"))
        tapOn(field, after = 12)
        compose.onNode(field).performTextInput("Also cover the widget, please")
        frames(40)
        tapOn(hasTestTag("composer-main") and hasAnyAncestor(hasTestTag("agent-composer")), after = 50)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun controls() {
        compose.setContent {
            CursorTheme(mode = ThemeMode.Dark) {
                CompositionLocalProvider(LocalRippleConfiguration provides null) {
                    var on by remember { mutableStateOf(false) }
                    var segment by remember { mutableStateOf("Dark") }
                    var menu by remember { mutableStateOf(false) }
                    Column(Modifier.fillMaxSize().background(CursorTheme.colors.canvas).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                        Text("Springier controls", style = CursorTheme.typography.title, color = CursorTheme.colors.textPrimary)
                        Row(Modifier.fillMaxWidth()) {
                            Text("OLED black", style = CursorTheme.typography.base, color = CursorTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                            CursorToggle(on, { on = it }, modifier = Modifier.testTag("demo-toggle"))
                        }
                        SegmentedSwitch(listOf("System", "Light", "Dark"), segment, { it }, { segment = it }, optionTag = { "demo-seg-$it" })
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CursorButton("Primary", {}, primary = true, modifier = Modifier.testTag("demo-primary"))
                            Box {
                                CursorButton("Open menu", { menu = true }, icon = CursorIcons.More, modifier = Modifier.testTag("demo-menu"))
                                CursorMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    CursorMenuItem("Rename", CursorIcons.Pencil) { menu = false }
                                    CursorMenuItem("Pin", CursorIcons.Pin) { menu = false }
                                    CursorMenuItem("Archive", CursorIcons.Archive) { menu = false }
                                }
                            }
                        }
                        Spacer(Modifier.height(240.dp))
                    }
                }
            }
        }
        begin("controls")
        frames(20)
        tapOn("demo-toggle", after = 40)
        tapOn("demo-toggle", after = 40)
        tapOn("demo-seg-Light", after = 40)
        tapOn("demo-seg-System", after = 40)
        tapOn("demo-primary", hold = 10, after = 30)
        tapOn("demo-menu", after = 50)
        tapText("Pin", after = 40)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun newProject() {
        compose.setContent {
            CursorTheme(mode = ThemeMode.Dark) {
                CompositionLocalProvider(LocalRippleConfiguration provides null) {
                    NewProjectDialog(
                        initialName = "",
                        initialAppearance = null,
                        repositories = emptyList(),
                        repositoriesLoading = false,
                        busy = false,
                        error = null,
                        onRefreshRepositories = {},
                        onConfirm = {},
                        onDismiss = {},
                        model = null,
                        modelsLoading = false,
                        modelsUnavailable = false,
                        onOpenModels = {},
                    )
                }
            }
        }
        compose.mainClock.autoAdvance = false
        begin("new-project")
        frames(30)
        compose.onNodeWithTag("project-name").performTextInput("Billing launch")
        frames(30)
        tapOn("new-project-icon", after = 40)
        tapOn(hasContentDescription("Colour Purple"), after = 30)
        tapOn(hasContentDescription("Colour Orange"), after = 30)
        tapOn(hasContentDescription("Icon Bug"), after = 50)
    }

    private companion object {
        const val FRAME_MS = 16L
    }
}
