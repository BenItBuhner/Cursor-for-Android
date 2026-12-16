package com.cursorforandroid.ui.conversation

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.MainActivity
import com.cursorforandroid.appGraph
import com.cursorforandroid.domain.NewChatHome
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val INNER = "w841dp-h701dp-land-notnight-360dpi"
private const val COVER = "w411dp-h797dp-port-notnight-360dpi"

/**
 * TEMPORARY, announcement films only (never merge). The running app as a foldable opens and shuts under it: the
 * window changes without the activity being made again, and every 16 ms frame is written as a JPEG at whatever size
 * the window then is.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = COVER)
class AnnounceFoldFilmTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val dir = System.getenv("ANNOUNCE_FILM_DIR")?.let(::File)
    private var controller: ActivityController<MainActivity>? = null
    private var scene = ""
    private var frame = 0
    private val log = StringBuilder()

    @After
    fun tearDown() {
        compose.mainClock.autoAdvance = true
        controller?.pause()?.stop()?.destroy()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun launch() {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.ByteBuffer.allocate(4))
        runBlocking {
            app.appGraph.prefs.setNewChatHome(NewChatHome.RECENT)
            app.appGraph.session.enterDemo()
        }
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        compose.waitUntil(30_000) { onScreen("Ask Grok Build") }
        compose.waitUntil(30_000) { app.appGraph.agents.state.value.let { it.hasLoaded && !it.isRefreshing } }
        compose.waitForIdle()
    }

    private fun window(qualifiers: String) {
        note("window:$qualifiers")
        RuntimeEnvironment.setQualifiers(qualifiers)
        controller!!.configurationChange()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun has(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun onScreen(text: String) = has(hasText(text, substring = true))

    private fun capture() {
        val activity = controller!!.get()
        val out = File(File(checkNotNull(dir), scene).apply { mkdirs() }, "f_%05d.jpg".format(frame++))
        val root = activity.window.decorView
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        var copy = false
        run {
            val canvas = Canvas(bitmap)
            val count = canvas.save()
            try { root.draw(canvas) } catch (_: IllegalArgumentException) { copy = true }
            canvas.restoreToCount(count)
        }
        if (copy) {
            System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
            var result = -1
            PixelCopy.request(activity.window, bitmap, { result = it }, Handler(Looper.getMainLooper()))
            shadowOf(Looper.getMainLooper()).idle()
            check(result == PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
        }
        val canvas = Canvas(bitmap)
        for (view in WindowInspector.getGlobalWindowViews()) {
            if (view === root) continue
            val params = view.layoutParams as? WindowManager.LayoutParams
            if (params != null && params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                canvas.drawColor(android.graphics.Color.argb((params.dimAmount * 255).toInt(), 0, 0, 0))
            }
            val at = IntArray(2)
            view.getLocationOnScreen(at)
            if (params != null && at[0] == 0 && at[1] == 0 && params.gravity == android.view.Gravity.CENTER && (view.width < root.width || view.height < root.height)) {
                at[0] = (root.width - view.width) / 2
                at[1] = (root.height - view.height) / 2
            }
            val count = canvas.save()
            canvas.translate(at[0].toFloat(), at[1].toFloat())
            try { view.draw(canvas) } catch (_: IllegalArgumentException) { }
            canvas.restoreToCount(count)
        }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
    }

    private fun frames(count: Int) {
        repeat(count) {
            val started = System.nanoTime()
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            capture()
            val took = (System.nanoTime() - started) / 1_000_000
            if (took < REAL_MS) Thread.sleep(REAL_MS - took)
        }
    }

    private fun note(what: String) { log.append("$scene,$frame,$what,,,,\n") }

    private fun leftmost(matcher: SemanticsMatcher): androidx.compose.ui.test.SemanticsNodeInteraction {
        val nodes = compose.onAllNodes(matcher).fetchSemanticsNodes()
        val index = nodes.indices.filter { nodes[it].boundsInWindow.width > 4f }.minByOrNull { nodes[it].boundsInWindow.left } ?: 0
        return compose.onAllNodes(matcher)[index]
    }

    private fun tap(what: String, matcher: SemanticsMatcher, lead: Int = 24, after: Int = 60): Boolean {
        frames(lead)
        if (compose.onAllNodes(matcher).fetchSemanticsNodes().none { it.boundsInWindow.width > 4f }) { note("miss:$what"); return false }
        val b = leftmost(matcher).fetchSemanticsNode().boundsInWindow
        log.append("$scene,$frame,tap:$what,${b.left},${b.top},${b.right},${b.bottom}\n")
        leftmost(matcher).performClick()
        frames(after)
        return true
    }

    private fun type(matcher: SemanticsMatcher, text: String) {
        if (!has(matcher)) { note("miss:type"); return }
        for (c in text) {
            compose.mainClock.autoAdvance = true
            compose.onAllNodes(matcher).onFirst().performTextInput(c.toString())
            compose.mainClock.autoAdvance = false
            frames(if (c == ' ') 3 else 2)
        }
    }

    private fun back(after: Int = 40) {
        note("back")
        compose.mainClock.autoAdvance = true
        Espresso.pressBack()
        compose.mainClock.autoAdvance = false
        frames(after)
    }

    private fun bringUp(text: String) {
        compose.mainClock.autoAdvance = true
        compose.waitUntil(30_000) {
            runCatching { compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true)) }.isSuccess
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun dump(what: String) {
        val sb = StringBuilder()
        for (n in compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()) {
            val c = n.config
            val text = c.getOrNull(SemanticsProperties.Text)?.joinToString("|") { it.text }
            val desc = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString("|")
            val tag = c.getOrNull(SemanticsProperties.TestTag)
            if (text == null && desc == null && tag == null) continue
            val b = n.boundsInWindow
            sb.append("${b.left.toInt()},${b.top.toInt()},${b.right.toInt()},${b.bottom.toInt()} text=$text desc=$desc tag=$tag\n")
        }
        File(dir, "$scene-dump-$frame-$what.txt").writeText(sb.toString())
    }

    private fun film(name: String, body: () -> Unit) {
        assumeTrue(dir != null)
        scene = name
        try {
            launch()
            compose.mainClock.autoAdvance = false
            body()
        } catch (t: Throwable) {
            File(dir, "$name-error.txt").writeText(t.stackTraceToString())
        }
        log.append("$scene,$frame,end,,,,\n")
        File(dir, "$scene.csv").writeText("scene,frame,what,left,top,right,bottom\n$log")
    }

    private val chatComposer = hasAnyAncestor(hasTestTag("follow-up-composer"))
    private val search = hasSetTextAction() and chatComposer.not() and hasAnyAncestor(hasTestTag("new_chat_composer")).not()

    private val rail = hasContentDescription("Toggle sidebar") or hasContentDescription("Open sidebar")

    /** Folded in a chat, opened out, the rail, the pane and the pull request beside it, search over it all, then shut and open again. */
    @Test
    fun fold() = film("fold") {
        bringUp("Billing Pipeline Research")
        frames(20)
        tap("chat", hasText("Billing Pipeline Research"), after = 90)
        window(INNER)
        frames(90)
        tap("panel", hasContentDescription("Open panel"), after = 100)
        tap("pr", hasText("#214", substring = true), after = 100)
        tap("changes", hasText("Changes", substring = true), after = 90)
        tap("rail", rail, after = 100)
        dump("rail")
        tap("search", hasContentDescription("Search chats"), after = 70)
        dump("search")
        type(search, "bill")
        frames(60)
        back(50)
        dump("closed")
        window(COVER)
        frames(70)
        window(INNER)
        frames(90)
    }

    /** Opened out on Home: the rail, the list, and the dialogs over them. */
    @Test
    fun foldhome() = film("foldhome") {
        frames(50)
        window(INNER)
        frames(90)
        tap("rail", rail, after = 100)
        tap("search", hasContentDescription("Search chats"), after = 70)
        type(search, "release")
        frames(60)
        back(50)
        if (tap("new", hasTestTag("new-project"), after = 100)) {
            dump("newproject")
            back(50)
        }
        if (tap("model", hasText("Claude Fable 5.1", substring = true), after = 90)) back(50)
        if (tap("device", hasText("Cloud"), after = 80)) back(50)
        tap("chat", hasText("Meridian billing launch"), after = 140)
        tap("panel", hasContentDescription("Open panel"), after = 110)
        dump("project")
        tap("chat2", hasText("Cli exploration"), after = 120)
    }

    /** A tablet's width: the rail, the chat and the pane side by side, and the dialogs over them. */
    @Test
    @Config(sdk = [35], qualifiers = "w1024dp-h640dp-land-notnight-300dpi")
    fun wide() = film("wide") {
        frames(40)
        dump("home")
        if (!has(hasText("Meridian Revenue Strategy"))) tap("rail", rail, after = 100)
        tap("chat", hasText("Billing Pipeline Research"), after = 110)
        tap("panel", hasContentDescription("Open panel"), after = 100)
        dump("three")
        tap("pr", hasText("#214", substring = true), after = 100)
        tap("changes", hasText("Changes", substring = true), after = 100)
        dump("changes")
        if (!has(hasText("Meridian Revenue Strategy"))) tap("rail2", rail, after = 100)
        tap("chat2", hasText("Meridian billing launch"), after = 140)
        dump("project")
        tap("chat3", hasText("Cli exploration"), after = 120)
        tap("chat4", hasText("Checkout-Bot Scaling"), after = 120)
        tap("search", hasContentDescription("Search chats"), after = 70)
        type(search, "bill")
        frames(60)
        back(50)
        if (tap("new", hasTestTag("new-project"), after = 100)) {
            type(hasSetTextAction() and hasAnyAncestor(hasTestTag(com.cursorforandroid.ui.projects.NewProjectTags.DIALOG)), "Billing launch")
            frames(50)
            back(50)
        }
        tap("newchat", hasContentDescription("New chat"), after = 100)
        if (tap("model", hasText("Claude Fable 5.1", substring = true), after = 90)) back(50)
        if (tap("device", hasText("Cloud"), after = 80)) back(50)
    }

    private companion object {
        const val REAL_MS = 200L
    }
}
