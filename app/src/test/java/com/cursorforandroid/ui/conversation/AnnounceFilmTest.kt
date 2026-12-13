package com.cursorforandroid.ui.conversation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import com.cursorforandroid.ui.projects.NewProjectTags
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithTag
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
    @get:org.junit.Rule
    val testName = org.junit.rules.TestName()
    private var talking = false

    /** A voice's loudness as the film's clock has it: quiet between words, uneven while someone speaks. */
    private fun loudness(): Float =
        if (!talking) 0.02f else (0.22 + 0.7 * kotlin.math.abs(kotlin.math.sin(filmed * 0.23)) * kotlin.math.abs(kotlin.math.sin(filmed * 0.051 + 1.0))).toFloat()

    private val dialers = mutableListOf<com.cursorforandroid.ui.voice.ScriptedDialer>()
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
        val onCall = testName.methodName == "voice"
        if (onCall) shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>()).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val scene = testName.methodName
        graph = if (scene == "whatsnew") {
            val context = ApplicationProvider.getApplicationContext<android.app.Application>()
            val notes = com.cursorforandroid.domain.ReleaseNotes(
                tagName = "v0.5.0",
                versionName = "0.5.0",
                publishedAtMs = System.currentTimeMillis(),
                htmlUrl = "https://github.com/acme/mobile-app/releases/tag/v0.5.0",
                markdown = NOTES,
                lead = "Voice chat, right pane tabs, a simpler New Project, and a new name.",
            )
            val folder = java.io.File(context.cacheDir, "film-notes").apply { mkdirs() }
            AppGraph(context, appVersion = "0.5.0", releaseNotes = com.cursorforandroid.data.update.WhatsNewFixtures.repository(com.cursorforandroid.data.local.PreferencesStore(context), folder, versionName = "0.5.0", notes = notes))
        } else if (scene == "signin") {
            val context = ApplicationProvider.getApplicationContext<android.app.Application>()
            AppGraph(context, com.cursorforandroid.data.local.SecureKeyStore(context) { context.getSharedPreferences("stand-in-secure", android.content.Context.MODE_PRIVATE) })
        } else if (!onCall) AppGraph(ApplicationProvider.getApplicationContext()) else AppGraph(
            ApplicationProvider.getApplicationContext(),
            voiceInputOverride = true,
            voiceCallsOverride = com.cursorforandroid.ui.voice.VoiceCalls(
                newChat = { callScope, agentId, host ->
                    com.cursorforandroid.ui.voice.VoiceChat(
                        scope = callScope,
                        agentId = agentId,
                        api = com.cursorforandroid.ui.voice.ScriptedVoiceAccount(),
                        dialer = com.cursorforandroid.ui.voice.ScriptedDialer().also { dialers += it },
                        newMicrophone = { object : com.cursorforandroid.data.voice.CallMicrophone by com.cursorforandroid.ui.voice.ScriptedMicrophone() { override fun level() = loudness() } },
                        newSpeaker = { object : com.cursorforandroid.data.voice.CallSpeaker by com.cursorforandroid.ui.voice.ScriptedSpeaker() { override fun level() = loudness() } },
                        host = host,
                        clock = android.os.SystemClock::elapsedRealtime,
                        errorMessage = { it.message ?: "failed" },
                    )
                },
            ),
        )
        runBlocking { graph.prefs.setNewChatHome(NewChatHome.RECENT) }
        if (scene != "signin") runBlocking {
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
        if (scene == "signin") { compose.waitForIdle(); return }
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
        // Every window, in the order they were opened: menus, pickers and dialogs are windows of their own. The
        // activity's window goes through PixelCopy when a software canvas cannot draw it (a graphics layer's render
        // node, as while a row animates away).
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        var copy = false
        compose.runOnUiThread {
            val canvas = Canvas(bitmap)
            val count = canvas.save()
            try { root.draw(canvas) } catch (_: IllegalArgumentException) { copy = true }
            canvas.restoreToCount(count)
        }
        if (copy) {
            System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
            var result = -1
            compose.runOnUiThread { PixelCopy.request(compose.activity.window, bitmap, { result = it }, Handler(Looper.getMainLooper())) }
            shadowOf(Looper.getMainLooper()).idle()
            check(result == PixelCopy.SUCCESS) { "PixelCopy failed: $result" }
        }
        compose.runOnUiThread {
            val canvas = Canvas(bitmap)
            for (view in WindowInspector.getGlobalWindowViews()) {
                if (view === root) continue
                val params = view.layoutParams as? WindowManager.LayoutParams
                if (params != null && params.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0) {
                    canvas.drawColor(android.graphics.Color.argb((params.dimAmount * 255).toInt(), 0, 0, 0))
                }
                val at = IntArray(2)
                view.getLocationOnScreen(at)
                // A dialog smaller than the screen is centred by the window manager, which this runtime leaves out.
                if (params != null && at[0] == 0 && at[1] == 0 && params.gravity == android.view.Gravity.CENTER && (view.width < root.width || view.height < root.height)) {
                    at[0] = (root.width - view.width) / 2
                    at[1] = (root.height - view.height) / 2
                }
                val count = canvas.save()
                canvas.translate(at[0].toFloat(), at[1].toFloat())
                try { view.draw(canvas) } catch (_: IllegalArgumentException) { }
                canvas.restoreToCount(count)
            }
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

    private fun mark(what: String, matcher: SemanticsMatcher) {
        val bounds = compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInWindow
        log.append("$scene,$frame,$what,${bounds?.left},${bounds?.top},${bounds?.right},${bounds?.bottom}\n")
    }

    private fun first(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).onFirst()

    /** The match furthest left: the sidebar's row when the home list behind it holds the same chat. */
    private fun leftmost(matcher: SemanticsMatcher): androidx.compose.ui.test.SemanticsNodeInteraction {
        val nodes = compose.onAllNodes(matcher).fetchSemanticsNodes()
        val index = nodes.indices.minByOrNull { nodes[it].boundsInWindow.left } ?: 0
        return compose.onAllNodes(matcher)[index]
    }

    private fun tapLeft(what: String, matcher: SemanticsMatcher, lead: Int = 24, after: Int = 60) {
        frames(lead)
        val b = leftmost(matcher).fetchSemanticsNode().boundsInWindow
        log.append("$scene,$frame,tap:$what,${b.left},${b.top},${b.right},${b.bottom}\n")
        leftmost(matcher).performClick()
        frames(after)
    }

    private fun note(what: String) { log.append("$scene,$frame,$what,,,,\n") }

    /** A tap the film shows: a lead-in at rest, where the tap lands logged for the cursor, then what it sets off. */
    private fun tap(what: String, matcher: SemanticsMatcher, lead: Int = 24, after: Int = 60) {
        frames(lead)
        mark("tap:$what", matcher)
        first(matcher).performClick()
        frames(after)
    }

    private fun type(matcher: SemanticsMatcher, text: String) {
        mark("type", matcher)
        for (c in text) {
            compose.mainClock.autoAdvance = true
            first(matcher).performTextInput(c.toString())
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

    /** Frames until [text] is on screen, at most [max]. */
    private fun until(text: String, max: Int = 600) {
        var n = 0
        while (n < max && !onScreen(text)) { frames(1); n++ }
        note("seen:$text")
    }

    private fun film(name: String, body: () -> Unit) {
        scene = name
        compose.mainClock.autoAdvance = false
        try {
            body()
        } catch (t: Throwable) {
            File(dir, "$name-error.txt").writeText(t.stackTraceToString())
        }
        log.append("$scene,$frame,end,,,,\n")
        File(dir, "$scene.csv").writeText("scene,frame,what,left,top,right,bottom\n$log")
        File(dir, "$scene-timing.txt").writeText("frames=$frame averageMs=${spent / frame.coerceAtLeast(1)} realMs=$REAL_MS\n")
    }

    private val homeComposer = hasAnyAncestor(hasTestTag(NewChatHomeTags.COMPOSER))
    private val chatComposer = hasAnyAncestor(hasTestTag("follow-up-composer"))

    @Test
    fun start() = film("start") {
        val field = hasSetTextAction() and homeComposer
        val send = hasContentDescription("Send") and homeComposer
        frames(40)
        type(field, PROMPT)
        compose.mainClock.autoAdvance = true
        compose.waitUntil(20_000) { compose.onAllNodes(send and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tap("send", send, lead = 30, after = 1)
        var after = 0
        var steps = 0
        while (steps < MAX_FRAMES && after < 150) {
            frames(1)
            steps++
            if (after > 0 || onScreen("Tests pass")) after++
        }
    }

    @Test
    fun live() = film("live") {
        bringUp("Meridian Revenue Strategy")
        frames(20)
        tap("chat", hasText("Meridian Revenue Strategy"), after = 420)
        val field = hasSetTextAction() and chatComposer
        val send = hasContentDescription("Send") and chatComposer
        type(field, "Add a pricing table to the summary")
        tap("send", send, lead = 20, after = 80)
        type(field, "Then draft the launch post")
        tap("send", send, lead = 20, after = 120)
    }

    @Test
    fun modes() = film("modes") {
        val field = hasSetTextAction() and homeComposer
        frames(30)
        type(field, "/")
        frames(60)
        type(field, "go")
        frames(40)
        tap("goal", hasText("/goal"), after = 50)
        type(field, "Ship the release notes")
        frames(40)
        tap("plus", hasContentDescription("Add to prompt"), after = 60)
        tap("skills", hasText("Skills"), after = 90)
    }

    @Test
    fun pickers() = film("pickers") {
        frames(30)
        tap("model", hasText("Claude Fable 5.1", substring = true) and homeComposer, after = 80)
        tap("pick", hasText("GPT-5.6"), after = 60)
        tap("device", hasText("Cloud"), after = 60)
        tap("remote", hasText("Remote"), after = 70)
        tap("machine", hasText("dana"), after = 70)
    }

    @Test
    fun models() = film("models") {
        frames(30)
        tap("model", hasText("Claude Fable 5.1", substring = true) and homeComposer, after = 80)
        tap("variants", hasText("Cursor Grok 4.6"), after = 90)
        tap("effort", hasText("Extra High"), after = 70)
    }

    @Test
    fun queue() = film("queue") {
        val home = hasSetTextAction() and homeComposer
        val go = hasContentDescription("Send") and homeComposer
        frames(10)
        type(home, PROMPT)
        compose.mainClock.autoAdvance = true
        compose.waitUntil(20_000) { compose.onAllNodes(go and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tap("send", go, lead = 20, after = 170)
        val field = hasSetTextAction() and chatComposer
        val send = hasContentDescription("Send") and chatComposer
        type(field, "Also add it to the tablet layout")
        tap("queue1", send, lead = 20, after = 50)
        type(field, "Then update the changelog")
        tap("queue2", send, lead = 20, after = 60)
        frames(330)
    }

    @Test
    fun transcript() = film("transcript") {
        bringUp("Cli exploration")
        frames(20)
        tap("chat", hasText("Cli exploration"), after = 70)
        tap("group", hasText("2 commands", substring = true), after = 110)
        frames(40)
    }

    @Test
    fun whatsnew() = film("whatsnew") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 90)
        tap("card", hasTestTag("sidebar_whats_new_hint"), after = 150)
        tap("done", hasTestTag("whats_new_done"), after = 80)
        tap("account", hasText("Demo User"), after = 100)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("settings_alpha_channel").performScrollTo()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        note("scrolled")
        frames(40)
        tap("alpha", hasTestTag("settings_alpha_channel"), after = 120)
    }

    @Test
    fun signin() = film("signin") {
        frames(80)
        tap("demo", hasText("Try the demo"), after = 200)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w840dp-h600dp-notnight-320dpi")
    fun tablet() = film("tablet") {
        frames(40)
        tapLeft("chat", hasText("Billing Pipeline Research"), after = 90)
        tap("panel", hasContentDescription("Open panel"), after = 90)
        tap("pr", hasText("#214", substring = true), after = 100)
        tap("changes", hasText("Changes", substring = true), after = 100)
    }

    @Test
    fun pane() = film("pane") {
        bringUp("Billing Pipeline Research")
        frames(20)
        tap("chat", hasText("Billing Pipeline Research"), after = 70)
        tap("panel", hasContentDescription("Open panel"), after = 80)
        tap("files", hasText("Files"), after = 80)
        tap("plus", hasContentDescription("Open a tab"), after = 80)
        tap("changes", hasTestTag("panel-menu-changes") or hasText("Changes"), after = 90)
        tap("plus2", hasContentDescription("Open a tab"), after = 70)
        tap("pr", hasText("Pull request", substring = true), after = 100)
        tap("tab", hasText("Files"), after = 80)
    }

    @Test
    fun sidebar() = film("sidebar") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 80)
        tap("filter", hasContentDescription("Filter and group chats"), after = 80)
        back(40)
        tap("search", hasContentDescription("Search chats"), after = 50)
        type(hasSetTextAction() and homeComposer.not(), "release")
        frames(50)
        tapLeft("chat", hasText("Latest release process"), after = 90)
    }

    @Test
    fun pr() = film("pr") {
        bringUp("Billing Pipeline Research")
        frames(20)
        tap("chat", hasText("Billing Pipeline Research"), after = 70)
        tap("panel", hasContentDescription("Open panel"), after = 80)
        tap("pr", hasText("#214", substring = true), after = 90)
        tap("checks", hasText("Checks", substring = true), after = 80)
        tap("changes", hasText("Changes", substring = true), after = 80)
    }

    @Test
    fun files() = film("files") {
        bringUp("Cli exploration")
        frames(20)
        tap("chat", hasText("Cli exploration"), after = 70)
        tap("panel", hasContentDescription("Open panel"), after = 80)
        tap("files", hasText("Files"), after = 90)
        tap("file", hasText("NewAgentViewModel.kt"), after = 120)
    }

    @Test
    fun newproject() = film("newproject") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tap("new", hasContentDescription("New Project"), after = 70)
        type(hasSetTextAction() and hasAnyAncestor(hasTestTag(NewProjectTags.DIALOG)), "Billing launch")
        frames(40)
        tap("repos", hasTestTag("project-repos"), after = 80)
        tap("repo", hasText("storefront", substring = true) and hasAnyAncestor(hasTestTag("repo-picker-list")), after = 50)
        tap("done", hasTestTag("repo-picker-done"), after = 70)
        tap("create", hasTestTag(NewProjectTags.CREATE), after = 220)
    }

    @Test
    fun delete() = film("delete") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        val row = hasText("Latest release process")
        frames(20)
        val b = leftmost(row).fetchSemanticsNode().boundsInWindow
        log.append("$scene,$frame,hold,${b.left},${b.top},${b.right},${b.bottom}\n")
        compose.mainClock.autoAdvance = true
        leftmost(row).performTouchInput { longClick() }
        compose.mainClock.autoAdvance = false
        frames(70)
        tap("delete", hasText("Delete"), after = 60)
        tap("confirm", hasTestTag("delete-chat-confirm"), after = 150)
    }

    @Test
    fun settings() = film("settings") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tap("account", hasText("Demo User"), after = 110)
        tap("layout", hasText("Projects +", substring = true), after = 70)
        tap("layout2", hasText("Recent agents"), after = 70)
        tap("shorten", hasTestTag("settings_shorten_projects"), after = 60)
        tap("shortcuts", hasTestTag("settings_keyboard_shortcuts"), after = 120)
    }

    @Test
    fun projects() = film("projects") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tap("project", hasText("Meridian billing launch"), after = 240)
    }

    @Test
    fun goal() = film("goal") {
        bringUp("Hyper-realistic human limbs")
        frames(20)
        tap("chat", hasText("Hyper-realistic human limbs"), after = 420)
    }

    @Test
    fun voice() = film("voice") {
        bringUp("Cli exploration")
        frames(20)
        tap("chat", hasText("Cli exploration"), after = 70)
        tap("call", hasContentDescription("Start voice chat"), after = 50)
        val line = dialers.last()
        say { line.open(); line.ready() }
        frames(60)
        talking = true
        say { line.push("""{"type":"input_audio_buffer.speech_started"}""") }
        frames(85)
        talking = false
        say { line.push("""{"type":"conversation.item.input_audio_transcription.completed","item_id":"u1","transcript":"Which flags are worth mirroring in the app?"}""") }
        say { line.push("""{"type":"response.created","response":{"id":"r1"}}""") }
        frames(50)
        val audio = java.util.Base64.getEncoder().encodeToString(ByteArray(8))
        talking = true
        for (words in listOf("Three of them: ", "model, plan ", "and auto PR. ", "The notes are ", "on a branch.")) {
            say {
                line.push("""{"type":"response.output_audio_transcript.delta","item_id":"i1","delta":"$words"}""")
                line.push("""{"type":"response.output_audio.delta","item_id":"i1","content_index":0,"delta":"$audio"}""")
            }
            frames(24)
        }
        frames(20)
        talking = false
        frames(30)
        tap("transcript", hasContentDescription("View transcript"), after = 90)
        back(40)
        tap("hangup", hasContentDescription("Hang up"), after = 120)
    }

    private fun say(block: () -> Unit) {
        compose.mainClock.autoAdvance = true
        compose.runOnUiThread(block)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private companion object {
        const val PROMPT = "Add a dark mode toggle to the settings page"
        const val FRAME_MS = 16L
        val NOTES = """
            ### Voice chat
            - **Talk to a chat's agent.** You speak, the agent does the work, and the call tells you what it did.
            - **Leave the chat, keep talking.** A call keeps going after you leave its chat or switch to another app.
            - **Calls leave a card.** After you hang up, the chat keeps a "Voice chat · Ended" line. Tap it to read the transcript.

            ### Right pane
            - **Tabs you open, plus "+".** Add Project, Changes, Pull request, Files, a side chat or all files.
            - **Apps list.** With no tab open, the pane lists what the chat has.

            ### New Project
            - **A simple dialog.** Name it, pick its repositories, model, icon and colour, and create it.

            ### Chats
            - **Delete a chat.** It leaves the list at once and comes back if the server refuses.
            - **Fork a chat.** Start a new chat from another chat's conversation.
            - **Mark as unread.** Keep a chat bold until you come back to it.
        """.trimIndent()
        const val REAL_MS = 200L
        const val MAX_FRAMES = 1500
    }
}
