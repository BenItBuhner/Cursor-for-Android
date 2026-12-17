package com.cursorforandroid.ui.voice

import com.cursorforandroid.data.voice.RealtimeDialer
import com.cursorforandroid.data.voice.RealtimeLineListener
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Date

/**
 * A call when things go wrong mid-way: the line dropping, a job that never shows up or runs for ever, and the
 * device taking the audio away for a phone call.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceChatResilienceTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private val account = ScriptedVoiceAccount()
    private val dialers = mutableListOf<ScriptedDialer>()
    private val mics = mutableListOf<ScriptedMicrophone>()
    private val speakers = mutableListOf<ScriptedSpeaker>()
    private val tasks = mutableListOf<String>()
    private var lines = listOf(WrittenLine("u1", true, "Fix the login bug"))

    private val host = object : VoiceChat.Host {
        override fun sendTask(request: String): VoiceChat.TaskSent {
            tasks += request
            return VoiceChat.TaskSent.UnderWay
        }

        override fun writtenLines(): List<WrittenLine> = lines
    }

    private val dialer get() = dialers.last()
    private val speaker get() = speakers.last()

    private fun chat() = VoiceChat(
        scope = scope.backgroundScope,
        agentId = "bc-1",
        api = account,
        dialer = object : RealtimeDialer {
            override fun dial(address: String, clientSecret: String, listener: RealtimeLineListener) =
                ScriptedDialer().also { dialers += it }.dial(address, clientSecret, listener)
        },
        newMicrophone = { ScriptedMicrophone().also { mics += it } },
        newSpeaker = { ScriptedSpeaker().also { speakers += it } },
        host = host,
        clock = { scope.testScheduler.currentTime },
        errorMessage = { it.message ?: "failed" },
        now = { Date(0) },
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.connected(chat: VoiceChat = chat()): VoiceChat {
        chat.start()
        runCurrent()
        dialer.open()
        runCurrent()
        dialer.ready()
        runCurrent()
        return chat
    }

    private fun sendTask(request: String) {
        val arguments = JsonPrimitive("""{"request":"$request"}""")
        dialer.push(
            """{"type":"response.function_call_arguments.done","call_id":"call-1",""" +
                """"name":"send_task","arguments":$arguments}""",
        )
    }

    private fun landedText(): List<String> = dialer.frames("async_update.add").map {
        val payload = it["async_update"]!!.jsonObject["payload"]!!.jsonArray.single().jsonObject
        payload["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
    }

    @Test
    fun `a dropped line dials again and resumes the conversation, without greeting again`() = scope.runTest {
        val chat = connected()
        dialer.push("""{"type":"conversation.created","conversation":{"id":"conv-7"}}""")
        dialer.push(
            """{"type":"conversation.item.input_audio_transcription.completed",""" +
                """"item_id":"i1","transcript":"Run the tests"}""",
        )
        runCurrent()

        dialer.listener.onClosed(1006, null)
        runCurrent()

        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Connecting)
        assertThat(account.mints).hasSize(2)
        assertThat(mics.first().stopped).isEqualTo(1)
        assertThat(speakers.first().released).isEqualTo(1)
        assertThat(dialers).hasSize(2)
        assertThat(dialer.dialled.single().first).contains("conversation_id=conv-7")
        assertThat(chat.state.value.turns).containsExactly(VoiceTurn(fromUser = true, text = "Run the tests"))

        dialer.open()
        runCurrent()
        dialer.ready()
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Listening())
        advanceTimeBy(VoiceChat.GreetingGraceMillis + 100)
        runCurrent()
        assertThat(dialer.frames("response.create")).isEmpty()
        chat.end()
    }

    @Test
    fun `a line that keeps dropping says so, keeps the transcript, and a tap calls again`() = scope.runTest {
        val chat = connected()
        dialer.push(
            """{"type":"conversation.item.input_audio_transcription.completed",""" +
                """"item_id":"i1","transcript":"Run the tests"}""",
        )
        runCurrent()

        repeat(VoiceChat.MaxRedials) {
            dialer.listener.onClosed(1006, null)
            runCurrent()
            dialer.open()
            runCurrent()
            dialer.ready()
            runCurrent()
        }
        dialer.listener.onClosed(1006, null)
        runCurrent()

        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Failed("The call dropped."))
        assertThat(mics.last().stopped).isEqualTo(1)
        assertThat(speakers.last().released).isEqualTo(1)
        assertThat(chat.state.value.turns).containsExactly(VoiceTurn(fromUser = true, text = "Run the tests"))

        chat.tap()
        runCurrent()
        assertThat(account.mints).hasSize(VoiceChat.MaxRedials + 2)
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Connecting)
        assertThat(chat.state.value.turns).containsExactly(VoiceTurn(fromUser = true, text = "Run the tests"))
        chat.end()
    }

    @Test
    fun `a drop's reason is said, and a late word from the dropped line changes nothing`() = scope.runTest {
        val chat = connected()
        val couldNotConnect = VoiceChatPhase.Failed("Couldn't connect to Grok Voice: server_error")
        // A redial that never comes up is a failed connection, not another redial.
        dialer.listener.onClosed(1011, "server_error")
        runCurrent()
        val dropped = dialer
        dropped.listener.onClosed(1011, "server_error")
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(couldNotConnect)

        dropped.push("""{"type":"input_audio_buffer.speech_started"}""")
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(couldNotConnect)
    }

    @Test
    fun `the server closing the line itself ends in a dropped call, not a redial`() = scope.runTest {
        val chat = connected()
        dialer.listener.onClosed(1000, "session_expired")
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Failed("The call dropped: session_expired"))
        assertThat(account.mints).hasSize(1)
    }

    @Test
    fun `a job whose message never reaches the chat stops holding the call on Working`() = scope.runTest {
        val chat = connected()
        sendTask("Deploy it")
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Working("Deploy it"))

        advanceTimeBy(VoiceChat.JobUnseenMillis - 1_000)
        runCurrent()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Working("Deploy it"))

        advanceTimeBy(2_000)
        runCurrent()
        assertThat(landedText()).containsExactly(VoiceChat.JobUnseenLine)
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Listening())
        chat.end()
    }

    @Test
    fun `a job the agent is on is waited for, but not for ever`() = scope.runTest {
        val chat = connected()
        sendTask("Refactor the app")
        runCurrent()
        lines = lines + WrittenLine("u2", true, "Refactor the app")
        chat.agent(running = true, lines = lines)
        runCurrent()

        advanceTimeBy(VoiceChat.JobUnseenMillis * 2)
        runCurrent()
        assertThat(landedText()).isEmpty()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Working("Refactor the app"))

        advanceTimeBy(VoiceChat.JobLimitMillis)
        runCurrent()
        assertThat(landedText()).containsExactly(VoiceChat.JobStillRunningLine)
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Listening())

        // The agent's late reply no longer lands: the call let go of that job.
        chat.agent(running = false, lines = lines + WrittenLine("a2", false, "Done."))
        runCurrent()
        assertThat(landedText()).hasSize(1)
        chat.end()
    }

    @Test
    fun `a phone call holds the call, mutes the caller and plays nothing until it ends`() = scope.runTest {
        val chat = connected()
        dialer.push("""{"type":"response.output_audio.delta","item_id":"r1","content_index":0,"delta":"AAAA"}""")
        runCurrent()
        assertThat(speaker.busy()).isTrue()

        speaker.hold(true)
        runCurrent()
        assertThat(speaker.busy()).isFalse()
        assertThat(dialer.frames("conversation.item.truncate")).hasSize(1)
        assertThat(chat.state.value.muted).isTrue()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Muted)
        val playedBefore = speaker.played.size
        dialer.push("""{"type":"response.output_audio.delta","item_id":"r2","content_index":0,"delta":"AAAA"}""")
        runCurrent()
        assertThat(speaker.played).hasSize(playedBefore)

        speaker.hold(false)
        runCurrent()
        assertThat(chat.state.value.muted).isFalse()
        assertThat(chat.state.value.phase).isEqualTo(VoiceChatPhase.Listening())
        chat.end()
    }

    @Test
    fun `a caller who muted themselves stays muted after the phone call`() = scope.runTest {
        val chat = connected()
        chat.toggleMute()
        runCurrent()
        speaker.hold(true)
        runCurrent()
        speaker.hold(false)
        runCurrent()
        assertThat(chat.state.value.muted).isTrue()
        chat.end()
    }

    @Test
    fun `a call left while a phone call held it starts again unmuted`() = scope.runTest {
        val chat = connected()
        speaker.hold(true)
        runCurrent()
        assertThat(chat.state.value.muted).isTrue()
        chat.end()
        runCurrent()
        chat.start()
        runCurrent()
        assertThat(chat.state.value.muted).isFalse()
        chat.end()
    }
}
