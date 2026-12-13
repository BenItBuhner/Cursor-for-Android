package com.cursorforandroid.ui.conversation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.AppGraph
import com.cursorforandroid.domain.NewChatHome
import com.cursorforandroid.ui.CursorRoot
import com.cursorforandroid.ui.components.SendMotion
import com.cursorforandroid.ui.components.SendMotionHost
import com.cursorforandroid.ui.home.NewChatHomeCopy
import com.cursorforandroid.ui.home.NewChatHomeTags
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.ThemeMode
import com.cursorforandroid.util.AppClock
import com.cursorforandroid.util.RetryOnLeakedExceptions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.ByteBuffer

/**
 * TEMPORARY, announcement films only (never merge). The whole app on the demo, filmed a 16 ms frame at a time on a
 * held clock, in the light theme: a prompt typed on New Chat, sent, and the agent's run played out in the chat it
 * starts. Runs only with `ANNOUNCE_FILM_DIR` set; every frame is written there as a JPEG, with a CSV of where the
 * things a viewer's eye follows stood.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-notnight-560dpi")
class AnnounceFilmTest {

    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RetryOnLeakedExceptions()).around(compose)

    private val dir = System.getenv("ANNOUNCE_FILM_DIR")?.let(::File)
    private lateinit var graph: AppGraph
    private val motion = SendMotion(animatorsEnabled = { true })
    private var scene = ""
    private var frame = 0
    private var filmed = 0L
    private val base = System.currentTimeMillis()
    private val log = StringBuilder()
    private var spent = 0L

    @Before
    fun setUp() {
        assumeTrue(dir != null)
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(ByteBuffer.allocate(4))
        // The app's "now" follows the film's clock, so elapsed labels tick at the film's speed.
        AppClock.nowMillis = { base + filmed * FRAME_MS }
        graph = AppGraph(ApplicationProvider.getApplicationContext())
        runBlocking { graph.prefs.setNewChatHome(NewChatHome.RECENT) }
        runBlocking {
            graph.session.enterDemo()
            graph.drafts.clear()
        }
        compose.setContent {
            CursorTheme(mode = ThemeMode.Light) {
                SendMotionHost(motion) {
                    CursorRoot(graph = graph, deepLinkAgentId = null, onDeepLinkConsumed = {})
                }
            }
        }
        waitForText(NewChatHomeCopy.PLACEHOLDER, 30_000)
        compose.waitUntil(30_000) { graph.agents.state.value.let { it.hasLoaded && !it.isRefreshing } }
        compose.waitForIdle()
    }

    @After
    fun tearDown() {
        compose.mainClock.autoAdvance = true
        AppClock.nowMillis = System::currentTimeMillis
        if (dir != null) runBlocking { graph.drafts.clear() }
    }

    private fun onScreen(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String, timeoutMillis: Long = 20_000) = compose.waitUntil(timeoutMillis) { onScreen(text) }

    private fun capture() {
        val out = File(File(checkNotNull(dir), scene).apply { mkdirs() }, "f_%05d.jpg".format(frame++))
        val root = compose.activity.window.decorView
        val bitmap = try {
            Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888).also { compose.runOnUiThread { root.draw(Canvas(it)) } }
        } catch (_: IllegalArgumentException) {
            System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
            val copy = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            var result = -1
            compose.runOnUiThread { PixelCopy.request(compose.activity.window, copy, { result = it }, Handler(Looper.getMainLooper())) }
            shadowOf(Looper.getMainLooper()).idle()
            check(result == PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
            copy
        }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
    }

    /** [count] frames, each a 16 ms step of the app's clock given [REAL_MS] of real time for the demo's own pace. */
    private fun frames(count: Int) {
        repeat(count) {
            val started = System.nanoTime()
            compose.mainClock.advanceTimeByFrame()
            filmed++
            compose.waitForIdle()
            capture()
            val took = (System.nanoTime() - started) / 1_000_000
            spent += took
            if (took < REAL_MS) Thread.sleep(REAL_MS - took)
        }
    }

    private fun mark(what: String, matcher: androidx.compose.ui.test.SemanticsMatcher) {
        val bounds = compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInWindow
        log.append("$scene,$frame,$what,${bounds?.left},${bounds?.top},${bounds?.right},${bounds?.bottom}\n")
    }

    @Test
    fun `start an agent`() {
        scene = "start"
        val inComposer = hasAnyAncestor(hasTestTag(NewChatHomeTags.COMPOSER))
        val field = hasSetTextAction() and inComposer
        val send = hasContentDescription("Send") and inComposer
        compose.mainClock.autoAdvance = false
        frames(40)
        mark("field", field)
        for (c in PROMPT) {
            compose.mainClock.autoAdvance = true
            compose.onNode(field).performTextInput(c.toString())
            compose.mainClock.autoAdvance = false
            frames(if (c == ' ') 3 else 2)
        }
        compose.mainClock.autoAdvance = true
        compose.waitUntil(20_000) { compose.onAllNodes(send and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        frames(30)
        mark("send", send)
        compose.onNode(send).performClick()
        var after = 0
        var steps = 0
        while (steps < MAX_FRAMES && after < 150) {
            frames(1)
            steps++
            if (after > 0 || onScreen("Done. I handled")) after++
        }
        log.append("$scene,$frame,end,,,,\n")
        File(dir, "$scene.csv").writeText("scene,frame,what,left,top,right,bottom\n$log")
        File(dir, "$scene-timing.txt").writeText("frames=$frame averageMs=${spent / frame.coerceAtLeast(1)} realMs=$REAL_MS\n")
    }

    private companion object {
        const val PROMPT = "Add a dark mode toggle to the settings page"
        const val FRAME_MS = 16L
        const val REAL_MS = 200L
        const val MAX_FRAMES = 1500
    }
}
