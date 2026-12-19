package com.cursorforandroid.ui.conversation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.getOrNull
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
    private var forceCopy = false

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
        } else if (scene == "dictate") {
            val context = ApplicationProvider.getApplicationContext<android.app.Application>()
            shadowOf(context).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
            com.cursorforandroid.FilmSeams.clock = { filmed * FRAME_MS }
            com.cursorforandroid.FilmSeams.capture = {
                object : com.cursorforandroid.data.media.AudioCapture {
                    override fun start() = Unit
                    override fun level(): Float = loudness()
                    override fun stop(): com.cursorforandroid.data.media.RecordedClip? = com.cursorforandroid.data.media.RecordedClip(ByteArray(64), "audio/webm", 3000L)
                    override fun cancel() = Unit
                }
            }
            AppGraph(
                context,
                transcriptionApi = com.cursorforandroid.data.api.TranscriptionApi { _, _, _ ->
                    kotlinx.coroutines.delay(700)
                    com.cursorforandroid.data.api.Transcription(PROMPT, null)
                },
                voiceInputOverride = true,
            )
        } else if (scene == "update") {
            val context = ApplicationProvider.getApplicationContext<android.app.Application>()
            shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
            AppGraph(context, appVersion = "0.4.37").also { scriptUpdates(context, it) }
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
        if (scene == "widgets") { compose.waitForIdle(); return }
        if (scene == "widgetsetup" || scene == "shortcutsetup") {
            runBlocking { graph.agents.refresh() }
            val snapshot = runBlocking { com.cursorforandroid.widget.WidgetData.snapshot(graph) }.copy(theme = ThemeMode.Light)
            compose.setContent {
                CursorTheme(mode = ThemeMode.Light) {
                    if (scene == "widgetsetup") {
                        var settings by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.cursorforandroid.domain.ChatsWidgetSettings()) }
                        com.cursorforandroid.widget.WidgetConfigureScreen(title = "Chats widget", onDone = {}, onClose = {}) {
                            com.cursorforandroid.widget.ChatsWidgetOptions(settings = settings, snapshot = snapshot, onChange = { settings = it })
                        }
                    } else {
                        var settings by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.cursorforandroid.domain.ShortcutWidgetSettings(com.cursorforandroid.domain.ShortcutStyle.Solid)) }
                        com.cursorforandroid.widget.WidgetConfigureScreen(title = "New chat button", onDone = {}, onClose = {}) {
                            com.cursorforandroid.widget.ShortcutWidgetOptions(
                                settings = settings,
                                variant = com.cursorforandroid.widget.ShortcutVariant.Button,
                                targets = com.cursorforandroid.widget.ShortcutTargets.from(snapshot),
                                appMode = ThemeMode.Light,
                                appOledBlack = false,
                                onChange = { settings = it },
                            )
                        }
                    }
                }
            }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            return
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
        com.cursorforandroid.FilmSeams.capture = null
        com.cursorforandroid.FilmSeams.clock = null
        com.cursorforandroid.FilmSeams.updates = null
        runCatching { server.shutdown() }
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
        if (copy || forceCopy) {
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

    private fun has(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    /** A tap only where its target is on screen; a miss is noted and the film goes on. */
    private fun tryTap(what: String, matcher: SemanticsMatcher, lead: Int = 24, after: Int = 60): Boolean {
        if (!has(matcher)) { frames(lead); note("miss:$what"); return false }
        tap(what, matcher, lead, after)
        return true
    }

    private fun untilNode(matcher: SemanticsMatcher, max: Int = 600) {
        var n = 0
        while (n < max && !has(matcher)) { frames(1); n++ }
        note("seen-node")
    }

    /** Everything on screen that says something, with where it stands: for writing the next scene. */
    private fun dump(what: String) {
        val sb = StringBuilder()
        for (n in compose.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()) {
            val c = n.config
            val text = c.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString("|") { it.text }
            val desc = c.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription)?.joinToString("|")
            val tag = c.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)
            if (text == null && desc == null && tag == null) continue
            val b = n.boundsInWindow
            sb.append("${b.left.toInt()},${b.top.toInt()},${b.right.toInt()},${b.bottom.toInt()} text=$text desc=$desc tag=$tag\n")
        }
        File(dir, "$scene-dump-$frame-$what.txt").writeText(sb.toString())
    }

    private val server = okhttp3.mockwebserver.MockWebServer()
    private var updater: com.cursorforandroid.data.update.UpdateManager? = null
    private var device: com.cursorforandroid.data.update.FakeUpdatePlatform? = null

    /** The updater over a release list with one alpha above the installed stable build, its APK served slowly enough to watch. */
    private fun scriptUpdates(context: android.content.Context, graph: AppGraph) {
        val apk = ByteArray(6_000_000) { (it % 251).toByte() }
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }
        val base = server.url("/download").toString().trimEnd('/')
        val published = java.time.Instant.now().minusSeconds(7200).toString()
        val list = """
            [
              {"tag_name":"v0.5.0-alpha.4","name":"v0.5.0-alpha.4","draft":false,"prerelease":true,"published_at":"$published",
               "html_url":"https://github.com/acme/mobile-app/releases/tag/v0.5.0-alpha.4","body":"Voice chat, right pane tabs and a simpler New Project.",
               "assets":[{"name":"cursor-for-android-0.5.0-alpha.4.apk","size":${apk.size},"content_type":"application/vnd.android.package-archive","browser_download_url":"$base/v0.5.0-alpha.4/cursor-for-android-0.5.0-alpha.4.apk","digest":"sha256:$sha"}]},
              {"tag_name":"v0.4.37","name":"v0.4.37","draft":false,"prerelease":false,"published_at":"2026-11-20T10:00:00Z",
               "html_url":"https://github.com/acme/mobile-app/releases/tag/v0.4.37","body":"Fixes.",
               "assets":[{"name":"cursor-for-android-0.4.37.apk","size":${apk.size},"content_type":"application/vnd.android.package-archive","browser_download_url":"$base/v0.4.37/cursor-for-android-0.4.37.apk"}]}
            ]
        """.trimIndent()
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): okhttp3.mockwebserver.MockResponse {
                val path = request.path ?: ""
                return when {
                    path.endsWith(".apk") -> okhttp3.mockwebserver.MockResponse().setBody(okio.Buffer().write(apk)).throttleBody(33_000, 100, java.util.concurrent.TimeUnit.MILLISECONDS)
                    path.contains("/releases") -> okhttp3.mockwebserver.MockResponse().setBody(list)
                    else -> okhttp3.mockwebserver.MockResponse().setResponseCode(404)
                }
            }
        }
        val platform = com.cursorforandroid.data.update.FakeUpdatePlatform(installedVersionCode = 43799, installedVersionName = "0.4.37")
        platform.visible = true
        platform.inspection = { com.cursorforandroid.data.update.ApkInfo(platform.applicationId, 50004L, platform.signatures, "0.5.0-alpha.4") }
        device = platform
        val manager = com.cursorforandroid.data.update.UpdateManager(
            client = com.cursorforandroid.data.update.GitHubReleasesClient(
                okhttp3.OkHttpClient.Builder().readTimeout(60, java.util.concurrent.TimeUnit.SECONDS).build(),
                "acme/mobile-app",
                apiBaseUrl = server.url("/").toString(),
                freeSpace = { Long.MAX_VALUE / 2 },
            ),
            prefs = graph.prefs,
            cache = com.cursorforandroid.data.update.UpdateCache(com.cursorforandroid.data.local.JsonDiskCache(File(context.cacheDir, "film-update-check"))),
            platform = platform,
            downloadDir = File(context.cacheDir, "film-updates").apply { mkdirs() },
        )
        updater = manager
        com.cursorforandroid.FilmSeams.updates = manager
    }

    /** Frames of a view tree that is not Compose's: the looper moved on a frame, then the picture. */
    private fun stills(count: Int) {
        repeat(count) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(FRAME_MS))
            filmed++
            capture()
        }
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

    @Test
    fun dictate() = film("dictate") {
        val send = hasContentDescription("Send") and homeComposer
        frames(30)
        dump("home")
        tap("mic", hasContentDescription("Voice input") and homeComposer, after = 10)
        talking = true
        frames(150)
        dump("recording")
        talking = false
        tap("stop", hasContentDescription("Stop recording"), lead = 10, after = 1)
        untilNode(send and isEnabled(), 300)
        frames(50)
        dump("typed")
        tap("send", send, lead = 20, after = 1)
        var after = 0
        var steps = 0
        while (steps < 700 && after < 60) {
            frames(1)
            steps++
            if (after > 0 || onScreen("Tests pass")) after++
        }
    }

    @Test
    fun update() = film("update") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tap("account", hasText("Demo User"), after = 100)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("settings_alpha_channel").performScrollTo()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        note("scrolled")
        frames(40)
        dump("settings")
        tap("alpha", hasTestTag("settings_alpha_channel"), after = 90)
        if (!has(hasText("Download"))) tryTap("check", hasText("Check for updates"), after = 10)
        untilNode(hasText("Download"), 400)
        frames(50)
        dump("available")
        tap("download", hasText("Download"), lead = 20, after = 1)
        untilNode(hasText("Install"), 900)
        frames(50)
        dump("downloaded")
        tap("install", hasText("Install"), lead = 20, after = 70)
        dump("installing")
        val manager = checkNotNull(updater)
        val session = checkNotNull(device).sessions.last()
        compose.mainClock.autoAdvance = true
        runBlocking { manager.onInstallStatus(50004, session, android.content.pm.PackageInstaller.STATUS_SUCCESS, null, null) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        frames(90)
        dump("installed")
    }

    @Test
    fun project() = film("project") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        dump("sidebar")
        tapLeft("project", hasText("Meridian billing launch"), after = 200)
        dump("project")
        tap("panel", hasContentDescription("Open panel"), after = 100)
        dump("panel")
        if (tryTap("worker", hasText("Stripe webhook handler"), after = 160)) dump("worker")
    }

    @Test
    fun delegate() = film("delegate") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tapLeft("project", hasText("Meridian billing launch"), after = 120)
        val field = hasSetTextAction() and chatComposer
        val send = hasContentDescription("Send") and chatComposer
        type(field, "Split the rollout plan across two workers")
        frames(20)
        tap("send", send, lead = 20, after = 500)
        dump("after")
    }

    @Test
    fun machines() = film("machines") {
        val field = hasSetTextAction() and homeComposer
        val send = hasContentDescription("Send") and homeComposer
        frames(30)
        tap("device", hasText("Cloud") and homeComposer, after = 70)
        dump("device")
        tryTap("windows", hasContentDescription("Windows"), after = 75)
        tryTap("macos", hasContentDescription("macOS"), after = 75)
        dump("macos")
        tap("remote", hasText("Remote"), after = 70)
        dump("remote")
        tap("machine", hasText("dana"), after = 70)
        dump("picked")
        type(field, "Profile the checkout bot under load")
        compose.mainClock.autoAdvance = true
        compose.waitUntil(20_000) { compose.onAllNodes(send and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tap("send", send, lead = 30, after = 420)
        dump("sent")
    }

    @Test
    fun running() = film("running") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 80)
        dump("sidebar")
        tap("filter", hasContentDescription("Filter and group chats"), after = 80)
        dump("filter")
        if (tryTap("status", hasText("Status"), after = 90)) dump("status")
    }

    @Test
    fun panemore() = film("panemore") {
        bringUp("Billing Pipeline Research")
        frames(20)
        tap("chat", hasText("Billing Pipeline Research"), after = 70)
        tap("panel", hasContentDescription("Open panel"), after = 80)
        dump("apps")
        tap("plus", hasContentDescription("Open a tab"), after = 80)
        dump("menu")
        back(40)
        for (name in listOf("Media", "Files", "Changes", "Project", "Side chat", "Agents", "All files")) {
            if (tryTap("row:$name", hasText(name), after = 90)) { dump("tab-$name"); tryTap("plus:$name", hasContentDescription("Open a tab"), after = 70); dump("menu-$name"); back(30) }
        }
    }

    @Test
    fun subagents() = film("subagents") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tapLeft("project", hasText("Meridian billing launch"), after = 120)
        dump("chat")
        if (tryTap("agent", hasText("Usage events aggregation"), after = 160)) dump("agent")
        tryTap("panel", hasContentDescription("Open panel"), after = 100)
        dump("panel")
    }

    @Test
    fun widgetsetup() = film("widgetsetup") {
        frames(40)
        dump("start")
        for (name in listOf("Running", "Pinned", "Projects", "Recent", "Large", "Small", "Medium", "Dark", "OLED", "App")) {
            tryTap(name, hasText(name), lead = 20, after = 50)
        }
        dump("end")
    }

    @Test
    fun shortcutsetup() = film("shortcutsetup") {
        frames(40)
        dump("start")
        for (name in listOf("App tint", "Glass", "Icon only", "Solid", "Search", "Project", "New chat")) {
            tryTap(name, hasText(name), lead = 20, after = 50)
        }
        dump("end")
    }

    /** The widgets as a launcher's host draws them from the app's own RemoteViews, side by side on a plain ground. */
    @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
    @Test
    @Config(sdk = [35], qualifiers = "w720dp-h405dp-land-notnight-420dpi")
    fun widgets() = film("widgets") {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        runBlocking { graph.agents.refresh() }
        val snapshot = runBlocking { com.cursorforandroid.widget.WidgetData.snapshot(graph) }.copy(theme = ThemeMode.Light)
        val activity = compose.activity
        val density = activity.resources.displayMetrics.density
        forceCopy = true
        val root = android.widget.FrameLayout(activity)
        root.background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
            intArrayOf(android.graphics.Color.rgb(206, 218, 236), android.graphics.Color.rgb(232, 214, 226)),
        )
        val names = mapOf(
            "Grok Build for Android" to "Mobile app",
            com.cursorforandroid.widget.ProjectsWidgetFixture.LONG_NAME to "Billing launch",
            "Visual engine" to "Design system",
            "Market replay" to "Order service",
            "Codex Poly Bot" to "Checkout bot",
            "Notes" to "Docs site",
        )
        val fixture = com.cursorforandroid.widget.ProjectsWidgetFixture.snapshot(ThemeMode.Light, AppClock.now())
        val projectsSnapshot = fixture.copy(agents = fixture.agents.map { it.copy(name = names[it.name] ?: it.name) })
        compose.runOnUiThread { activity.setContentView(root) }
        fun chats(settings: com.cursorforandroid.domain.ChatsWidgetSettings, w: Int, h: Int): android.widget.RemoteViews = runBlocking {
            androidx.glance.appwidget.GlanceRemoteViews().compose(context, androidx.compose.ui.unit.DpSize(w.dp, h.dp)) {
                com.cursorforandroid.widget.ChatsWidgetContent(snapshot, settings, android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID)
            }.remoteViews
        }
        fun projectList(settings: com.cursorforandroid.domain.ChatsWidgetSettings, w: Int, h: Int): android.widget.RemoteViews = runBlocking {
            androidx.glance.appwidget.GlanceRemoteViews().compose(context, androidx.compose.ui.unit.DpSize(w.dp, h.dp)) {
                com.cursorforandroid.widget.ChatsWidgetContent(projectsSnapshot, settings.copy(mode = com.cursorforandroid.domain.WidgetMode.Projects), android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID)
            }.remoteViews
        }
        fun shortcut(settings: com.cursorforandroid.domain.ShortcutWidgetSettings, variant: com.cursorforandroid.widget.ShortcutVariant, w: Int, h: Int): android.widget.RemoteViews = runBlocking {
            androidx.glance.appwidget.GlanceRemoteViews().compose(context, androidx.compose.ui.unit.DpSize(w.dp, h.dp)) {
                com.cursorforandroid.widget.ShortcutWidgetContent(settings, variant, appMode = ThemeMode.Light, appOledBlack = false)
            }.remoteViews
        }
        fun quiet(view: android.view.View) {
            if (view is android.widget.AbsListView) view.isVerticalScrollBarEnabled = false
            if (view is android.view.ViewGroup) for (i in 0 until view.childCount) quiet(view.getChildAt(i))
        }
        fun show(host: android.appwidget.AppWidgetHostView, views: android.widget.RemoteViews) = compose.runOnUiThread {
            host.removeAllViews()
            host.addView(views.apply(activity, host))
            quiet(host)
        }
        fun place(x: Int, y: Int, w: Int, h: Int): android.appwidget.AppWidgetHostView {
            val host = android.appwidget.AppWidgetHostView(activity)
            val params = android.widget.FrameLayout.LayoutParams((w * density).toInt(), (h * density).toInt())
            params.leftMargin = (x * density).toInt()
            params.topMargin = (y * density).toInt()
            compose.runOnUiThread { root.addView(host, params) }
            return host
        }
        val recent = com.cursorforandroid.domain.ChatsWidgetSettings()
        val solid = com.cursorforandroid.domain.ShortcutWidgetSettings(com.cursorforandroid.domain.ShortcutStyle.Solid)
        stills(6)
        val list = place(28, 68, 320, 268)
        show(list, chats(recent, 320, 268))
        stills(20)
        val projects = place(372, 68, 320, 172)
        show(projects, projectList(recent, 320, 172))
        stills(20)
        val bar = place(372, 264, 320, 72)
        show(bar, shortcut(solid, com.cursorforandroid.widget.ShortcutVariant.Bar, 320, 72))
        stills(60)
        note("running")
        show(list, chats(recent.copy(mode = com.cursorforandroid.domain.WidgetMode.Running), 320, 268))
        stills(20)
        note("pinned")
        show(list, chats(recent.copy(mode = com.cursorforandroid.domain.WidgetMode.Pinned), 320, 268))
        stills(20)
        note("recent")
        show(list, chats(recent, 320, 268))
        stills(10)
        note("dark")
        val dark = com.cursorforandroid.domain.WidgetAppearance(theme = com.cursorforandroid.domain.WidgetTheme.Dark)
        show(list, chats(recent.copy(appearance = dark), 320, 268))
        show(projects, projectList(recent.copy(appearance = dark), 320, 172))
        show(bar, shortcut(solid.copy(appearance = dark), com.cursorforandroid.widget.ShortcutVariant.Bar, 320, 72))
        stills(20)
        note("buttons")
        compose.runOnUiThread { root.removeAllViews() }
        val styles = com.cursorforandroid.domain.ShortcutStyle.entries
        styles.forEachIndexed { i, style ->
            show(place(120 + i * 136, 60, 72, 72), shortcut(com.cursorforandroid.domain.ShortcutWidgetSettings(style), com.cursorforandroid.widget.ShortcutVariant.Button, 72, 72))
        }
        show(place(200, 180, 320, 140), shortcut(solid, com.cursorforandroid.widget.ShortcutVariant.TallBar, 320, 140))
        stills(30)
        note("tall")
        compose.runOnUiThread { root.removeAllViews() }
        show(place(28, 28, 320, 349), chats(recent, 320, 349))
        show(place(372, 28, 320, 349), projectList(recent, 320, 349))
        stills(60)
    }

    @Test
    fun project2() = film("project2") {
        frames(30)
        tap("open", hasContentDescription("Open sidebar"), after = 70)
        tap("under", hasContentDescription("Show chats under Meridian billing launch"), after = 90)
        dump("under")
        tapLeft("project", hasText("Meridian billing launch"), after = 150)
        if (tryTap("stretch", hasText("2 agents", substring = true), after = 120)) dump("stretch")
        if (tryTap("header", hasContentDescription("Project") and hasAnyAncestor(hasTestTag("chat-header")), after = 100)) {
            dump("popup")
            back(50)
        }
        tap("panel", hasContentDescription("Open panel"), after = 100)
        tap("plus", hasContentDescription("Open a tab"), after = 80)
        dump("menu")
        if (tryTap("allfiles", hasTestTag("panel-menu-all-files"), after = 120)) dump("allfiles")
        back(60)
        back(60)
        dump("backed")
        if (tryTap("worker", hasText("Stripe webhook handler", substring = true), after = 180)) dump("worker")
    }

    @Test
    fun media() = film("media") {
        bringUp("Android mobile experience")
        frames(20)
        tap("chat", hasText("Android mobile experience"), after = 120)
        dump("chat")
        tap("panel", hasContentDescription("Open panel"), after = 100)
        dump("apps")
        tap("plus", hasContentDescription("Open a tab"), after = 80)
        dump("menu")
        back(40)
        for (name in listOf("Media", "Artifacts", "Recordings", "Files")) {
            if (tryTap("row:$name", hasText(name, substring = true) and hasAnyAncestor(hasTestTag("follow-up-composer")).not(), after = 120)) { dump("tab-$name"); break }
        }
    }

    @Test
    fun tabs() = film("tabs") {
        bringUp("Billing Pipeline Research")
        frames(20)
        tap("chat", hasText("Billing Pipeline Research"), after = 70)
        tap("panel", hasContentDescription("Open panel"), after = 80)
        tap("files", hasText("Files"), after = 80)
        tap("plus", hasContentDescription("Open a tab"), after = 70)
        tap("changes", hasTestTag("panel-menu-changes"), after = 90)
        tap("plus2", hasContentDescription("Open a tab"), after = 70)
        tap("pr", hasTestTag("panel-menu-pull-request"), after = 100)
        dump("three")
        tap("checks", hasText("Checks", substring = true), after = 80)
        tap("tab", hasText("Files"), after = 80)
        tryTap("close", hasContentDescription("Close Files"), after = 80)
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
