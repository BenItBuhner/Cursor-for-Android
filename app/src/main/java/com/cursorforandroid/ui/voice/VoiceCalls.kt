package com.cursorforandroid.ui.voice

import android.content.Context
import android.os.SystemClock
import com.cursorforandroid.data.api.RealtimeVoiceApi
import com.cursorforandroid.data.api.userMessage
import com.cursorforandroid.data.voice.AndroidCallMicrophone
import com.cursorforandroid.data.voice.AndroidCallSpeaker
import com.cursorforandroid.data.voice.RealtimeDialer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.cursorforandroid.util.AppClock

/**
 * The one voice chat the app holds, outside any screen: a call is bound to one chat ([Line]) and lives in the app's
 * scope, so it goes on with the screen off, with the app in the background (where [VoiceCallService] keeps the
 * microphone and the notification), and while the user reads another chat (which shows the call's strip to come
 * back to). Starting a call on another chat ends the one under way, as a phone does.
 *
 * The call itself is Cursor's realtime voice call ([VoiceChat]). What it hands the agent and reads of the chat goes
 * through [chats], the app's side of every chat, which needs no screen: the chat is kept current for as long as the
 * call is up ([Chats.hold]), so a job sent after its screen closed still goes, and its answer is still told back.
 */
class VoiceCalls(
    private val newChat: (scope: CoroutineScope, agentId: String, host: VoiceChat.Host) -> VoiceChat,
    /** Called with true when a call starts and false when it ends, for the foreground service. */
    private val onLive: (Boolean) -> Unit = {},
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    /** Where the call's voice, speed and language are kept between calls. */
    private val store: VoiceSettingsStore = VoiceSettingsStore.InMemory(),
    /** Keeps a voice picked in the menu on the account, as the desktop's menu does (`SetRealtimeVoice`). */
    private val saveVoice: suspend (agentId: String, voiceId: String) -> Unit = { _, _ -> },
    /** Opens the browser sign-in with the given opener and returns once the account session for calls is kept. */
    private val connect: suspend (open: (String) -> Unit) -> Unit = { error("Connecting the account is not available.") },
    /** The chats' side of a call, screen or no screen. */
    private val chats: Chats = Chats.None,
) {
    /** The chat a call is bound to, what it is called, and when the call started ([clock] time, for the timer). */
    data class Line(val agentId: String, val title: String, val startedAtMs: Long)

    /** The chat's side of the call (see [VoiceChat.Host]). */
    interface Host {
        fun sendTask(request: String): VoiceChat.TaskSent
        fun writtenLines(): List<WrittenLine>
    }

    /** Where the agent's turn stands: whether it is on one, and the written chat, oldest first. */
    data class AgentTurn(val running: Boolean, val lines: List<WrittenLine>)

    /** Every chat's side of a call, kept by the app rather than a screen, so a call outlives the chat's screen. */
    interface Chats {
        /** Hands jobs to [agentId]'s agent and reads its chat. */
        fun host(agentId: String): Host

        /** [agentId]'s agent turn as it changes, for as long as it is collected. */
        fun agent(agentId: String): Flow<AgentTurn>

        /** Keeps [agentId]'s chat current with no screen on it, until [release]. */
        fun hold(agentId: String)

        fun release(agentId: String)

        /** No chats: every job is refused (tests, and the calls of a graph with no account). */
        object None : Chats {
            override fun host(agentId: String): Host = object : Host {
                override fun sendTask(request: String): VoiceChat.TaskSent = VoiceChat.TaskSent.Refused
                override fun writtenLines(): List<WrittenLine> = emptyList()
            }
            override fun agent(agentId: String): Flow<AgentTurn> = emptyFlow()
            override fun hold(agentId: String) = Unit
            override fun release(agentId: String) = Unit
        }
    }

    /**
     * One call of a chat, for its card in the transcript and its transcript once it is over, as Cursor's call records
     * are: the written line it started after ([anchorId], null when the chat had none yet), when it started (wall
     * clock, for the transcript's heading), when its line came up and when it ended ([clock] time), and what was said.
     * [endedAtMs] is also set while the call stands failed; a call that comes back up clears it.
     */
    data class Record(
        val id: String,
        val agentId: String,
        val anchorId: String?,
        val startedAtWallMs: Long,
        val connectedAtMs: Long? = null,
        val endedAtMs: Long? = null,
        val turns: List<VoiceTurn> = emptyList(),
    ) {
        val ended: Boolean get() = endedAtMs != null

        /** How long the line was up, once the call is over; null for one that never connected. */
        val durationMs: Long? get() = connectedAtMs?.let { up -> endedAtMs?.let { (it - up).coerceAtLeast(0) } }
    }

    private val _line = MutableStateFlow<Line?>(null)
    val line: StateFlow<Line?> = _line.asStateFlow()
    private val _state = MutableStateFlow(VoiceChatState())
    val state: StateFlow<VoiceChatState> = _state.asStateFlow()

    private val _settings = MutableStateFlow(store.load())
    /** The call's voice, speed and language, as its tray's settings menu sets them; they hold for later calls too. */
    val settings: StateFlow<VoiceCallSettings> = _settings.asStateFlow()

    private val _sentByVoice = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
    /** By chat, the jobs its calls sent as follow-ups: those messages wear Cursor's "Voice call" label. */
    val sentByVoice: StateFlow<Map<String, Set<String>>> = _sentByVoice.asStateFlow()

    private var chat: VoiceChat? = null
    private var callScope: CoroutineScope? = null
    private var mirror: Job? = null
    private var host: Host? = null
    private var held: String? = null
    private var recordId: String? = null
    private var recordSeq = 0

    private val _records = MutableStateFlow<Map<String, List<Record>>>(emptyMap())
    /** By chat, its calls in this run of the app, oldest first: the live one too, which its card follows. */
    val records: StateFlow<Map<String, List<Record>>> = _records.asStateFlow()

    /** Called once for each phase the call enters, for the haptics. */
    var onPhase: (VoiceChatPhase) -> Unit = {}

    /** Whether the call under way is [agentId]'s. */
    fun isOn(agentId: String): Boolean = _line.value?.agentId == agentId && _state.value.active

    /**
     * Starts a call with [agentId]'s agent, through [host] or else the chat's own side in [chats]; a call with another
     * chat is ended first. The microphone permission is the caller's to have asked for.
     */
    fun start(agentId: String, title: String, host: Host = chats.host(agentId)) {
        if (isOn(agentId) && _state.value.phase !is VoiceChatPhase.Failed) return
        val next = bind(agentId, title, host)
        onLive(true)
        next.start()
    }

    /**
     * Ends any call and binds a new one to [agentId], with its line, record and the chat's feed, but dials nothing:
     * [start] dials it, and a refused microphone permission only shows its failure on it.
     */
    private fun bind(agentId: String, title: String, host: Host): VoiceChat {
        end()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val chatHost = object : VoiceChat.Host {
            override fun sendTask(request: String): VoiceChat.TaskSent {
                val sent = this@VoiceCalls.host?.sendTask(request) ?: VoiceChat.TaskSent.Refused
                if (sent != VoiceChat.TaskSent.Refused) _sentByVoice.update { it + (agentId to (it[agentId].orEmpty() + request.trim())) }
                return sent
            }

            override fun writtenLines(): List<WrittenLine> = this@VoiceCalls.host?.writtenLines().orEmpty()
        }
        val next = newChat(scope, agentId, chatHost)
        next.settings = _settings.value
        next.onPhase = { phase ->
            onPhase(phase)
            if (phase == VoiceChatPhase.Off) scope.launch { closeLine(next) }
        }
        chat = next
        callScope = scope
        this.host = host
        _line.value = Line(agentId, title.ifBlank { VoiceChatCopy.UntitledChat }, clock())
        openRecord(agentId, host.writtenLines().lastOrNull()?.id)
        mirror = scope.launch {
            next.state.collect {
                _state.value = it
                noteRecord(it)
            }
        }
        chats.hold(agentId)
        held = agentId
        // Where the agent stands reaches the call from the chat itself, whether its screen is open or not.
        scope.launch { chats.agent(agentId).collect { next.agent(it.running, it.lines) } }
        return next
    }

    /** Calls the chat of the call on the tray again, after a failure; the microphone permission is the caller's. */
    fun retry() {
        val current = _line.value ?: return
        start(current.agentId, current.title, host ?: chats.host(current.agentId))
    }

    /** Where [agentId]'s agent stands; ignored unless the call is that chat's. The chat's own feed is [Chats.agent]. */
    fun agent(agentId: String, running: Boolean, lines: List<WrittenLine>) {
        if (_line.value?.agentId != agentId) return
        chat?.agent(running, lines)
    }

    fun title(agentId: String, title: String) {
        val line = _line.value ?: return
        if (line.agentId == agentId && title.isNotBlank() && title != line.title) _line.value = line.copy(title = title)
    }

    fun tap() { chat?.tap() }

    /** Connects the Cursor account the call needs, opening its sign-in page with [open], then calls again. */
    fun connectAccount(open: (String) -> Unit) { chat?.connectAccount { connect(open) } }

    fun toggleMute() { chat?.toggleMute() }

    /** The call's voice, speed and language from now on, this call's and the next. */
    fun setSettings(settings: VoiceCallSettings) {
        val before = _settings.value
        _settings.value = settings
        store.save(settings)
        chat?.settings = settings
        val voice = settings.voice
        val agentId = _line.value?.agentId
        if (voice != null && voice != before.voice && agentId != null) callScope?.launch { runCatching { saveVoice(agentId, voice) } }
    }

    /** The voices the account offers this call; empty until it is minted. */
    fun voices(): List<VoiceOption> = chat?.voices.orEmpty().map { VoiceOption(it.id, it.label) }

    /**
     * The microphone permission was refused for a call with [agentId]: the tray shows why, with no call dialled and no
     * call service started, since neither may run without the microphone.
     */
    fun permissionDenied(agentId: String, title: String, permanently: Boolean, host: Host = chats.host(agentId)) {
        val current = chat?.takeIf { _line.value?.agentId == agentId && _state.value.phase is VoiceChatPhase.Failed }
        (current ?: bind(agentId, title, host)).permissionDenied(permanently)
    }

    /** Hangs up, from wherever: the call's tray, another chat's strip, the notification. */
    fun end() {
        val current = chat ?: return
        current.end()
        closeLine(current)
    }

    private fun closeLine(ended: VoiceChat) {
        if (chat !== ended) return
        chat = null
        host = null
        mirror?.cancel()
        mirror = null
        ended.release()
        callScope?.cancel()
        callScope = null
        held?.let(chats::release)
        held = null
        closeRecord()
        _line.value = null
        _state.value = VoiceChatState()
        onLive(false)
    }

    private fun openRecord(agentId: String, anchorId: String?) {
        val record = Record("call-${clock()}-${recordSeq++}", agentId, anchorId, AppClock.now())
        recordId = record.id
        _records.update { all -> all + (agentId to (all[agentId].orEmpty() + record).takeLast(KeptRecords)) }
    }

    private fun updateRecord(change: (Record) -> Record) {
        val id = recordId ?: return
        _records.update { all ->
            all.mapValues { (_, calls) ->
                if (calls.none { it.id == id }) calls else calls.map { if (it.id == id) change(it) else it }
            }
        }
    }

    /** What the call's state says of its record: when its line came up, when it failed or came back, what was said. */
    private fun noteRecord(state: VoiceChatState) {
        val phase = state.phase
        val now = clock()
        updateRecord { record ->
            val up = phase !in Down && phase !is VoiceChatPhase.Failed
            record.copy(
                connectedAtMs = record.connectedAtMs ?: now.takeIf { up },
                endedAtMs = when {
                    phase is VoiceChatPhase.Failed -> record.endedAtMs ?: now
                    up -> null
                    else -> record.endedAtMs
                },
                turns = if (phase == VoiceChatPhase.Off) record.turns else state.turns,
            )
        }
    }

    private fun closeRecord() {
        val now = clock()
        updateRecord { it.copy(endedAtMs = it.endedAtMs ?: now) }
        recordId = null
    }

    companion object {
        /** The phases with no line up. */
        private val Down = setOf(VoiceChatPhase.Off, VoiceChatPhase.Connecting)

        /** The calls a chat keeps for its cards. */
        private const val KeptRecords = 20

        /** The app's calls: Cursor's realtime voice line, the device's microphone and loudspeaker. */
        fun create(
            context: Context,
            api: () -> RealtimeVoiceApi,
            dialer: () -> RealtimeDialer,
            onLive: (Boolean) -> Unit,
            connect: suspend (open: (String) -> Unit) -> Unit,
            chats: Chats,
        ): VoiceCalls {
            val app = context.applicationContext
            return VoiceCalls(
                newChat = { scope, agentId, host ->
                    VoiceChat(
                        scope = scope,
                        agentId = agentId,
                        api = api(),
                        dialer = dialer(),
                        newMicrophone = { AndroidCallMicrophone() },
                        newSpeaker = { AndroidCallSpeaker(app) },
                        host = host,
                        clock = SystemClock::elapsedRealtime,
                        errorMessage = { it.userMessage() },
                    )
                },
                onLive = onLive,
                store = VoiceSettingsStore.Prefs(app),
                saveVoice = { agentId, voiceId -> api().setVoice(agentId, voiceId) },
                connect = connect,
                chats = chats,
            )
        }
    }
}
