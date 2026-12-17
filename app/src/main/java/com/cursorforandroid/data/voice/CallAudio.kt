package com.cursorforandroid.data.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.concurrent.LinkedBlockingQueue
import kotlin.math.ln
import kotlin.math.sqrt

/** The call's microphone: 16-bit mono PCM at [RealtimeWire.SAMPLE_RATE], handed over in short chunks as it comes. */
interface CallMicrophone {
    /** Opens the microphone; throws when the device will not hand it over. [onChunk] is called off the main thread. */
    fun start(onChunk: (ByteArray) -> Unit)

    /** The loudness of the latest chunk, 0 to 1 on a meter's log scale. */
    fun level(): Float

    fun stop()
}

/** The call's speaker: the voice agent's PCM, played in the order it comes. */
interface CallSpeaker {
    /** Queues [pcm] of the reply item [itemId] (content [contentIndex]). */
    fun play(pcm: ByteArray, itemId: String, contentIndex: Int)

    /**
     * Stops at once and drops what is queued (the caller cut in); returns what was being said and how much of it
     * had been heard, for `conversation.item.truncate`, or null when nothing was playing.
     */
    fun interrupt(): Heard?

    /** Whether anything queued is still to be heard. */
    fun busy(): Boolean

    /** The loudness of what is being played, 0 to 1. */
    fun level(): Float

    fun release()

    /**
     * Tells [listener] when the device takes the call's audio away (true: a phone call, another app's call) and when
     * it gives it back (false). Off the main thread. Nothing by default.
     */
    fun onHold(listener: (held: Boolean) -> Unit) = Unit

    data class Heard(val itemId: String, val contentIndex: Int, val audioEndMs: Long)
}

/** 0..1 from 16-bit samples, on the log scale the composer's meter reads (about -60 dB to 0). */
internal fun pcmLevel(pcm: ByteArray, length: Int = pcm.size): Float {
    val samples = length / 2
    if (samples == 0) return 0f
    var sum = 0.0
    for (i in 0 until samples) {
        val s = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xFF)).toShort().toDouble() / 32768.0
        sum += s * s
    }
    val rms = sqrt(sum / samples)
    if (rms <= 1e-4) return 0f
    val db = 20 * ln(rms) / ln(10.0)
    return ((db + 60) / 60).toFloat().coerceIn(0f, 1f)
}

/**
 * [CallMicrophone] on [AudioRecord] with the voice-communication source, so the platform's echo canceller keeps the
 * voice agent's own words, played by [AndroidCallSpeaker], out of what it hears.
 */
class AndroidCallMicrophone : CallMicrophone {
    @Volatile private var running = false
    @Volatile private var lastLevel = 0f
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    private var echo: AcousticEchoCanceler? = null
    private var noise: NoiseSuppressor? = null

    @SuppressLint("MissingPermission") // The call asks for RECORD_AUDIO before it starts.
    @Suppress("TooGenericExceptionCaught") // Whatever stops the recorder, it is undone and passed on as it came.
    override fun start(onChunk: (ByteArray) -> Unit) {
        val rate = RealtimeWire.SAMPLE_RATE
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(min > 0) { "This device cannot record at $rate Hz." }
        val next = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, CHUNK_BYTES * 4))
        if (next.state != AudioRecord.STATE_INITIALIZED) {
            next.release()
            error("The microphone could not be opened.")
        }
        try {
            val session = next.audioSessionId
            if (AcousticEchoCanceler.isAvailable()) {
                echo = AcousticEchoCanceler.create(session)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) noise = NoiseSuppressor.create(session)?.apply { enabled = true }
            next.startRecording()
            val recording = next.recordingState == AudioRecord.RECORDSTATE_RECORDING
            check(recording) { "The microphone is in use by another app." }
        } catch (e: Exception) {
            // A recorder that never started leaves nothing open: the effects on its session go with it.
            echo?.let { runCatching { it.release() } }; echo = null
            noise?.let { runCatching { it.release() } }; noise = null
            next.release()
            throw e
        }
        record = next
        running = true
        thread = Thread({
            val buffer = ByteArray(CHUNK_BYTES)
            while (running) {
                val n = next.read(buffer, 0, buffer.size)
                if (n <= 0) {
                    // An error (the device took the microphone back, a dead audio server) returns at once: wait a
                    // moment rather than spin a core flat out until the call ends.
                    if (n < 0) runCatching { Thread.sleep(MIC_RETRY_MILLIS) }
                    continue
                }
                lastLevel = pcmLevel(buffer, n)
                onChunk(buffer.copyOf(n))
            }
        }, "call-microphone").apply { isDaemon = true; start() }
    }

    override fun level(): Float = lastLevel

    override fun stop() {
        running = false
        thread?.join(500)
        thread = null
        record?.let { runCatching { it.stop() }; it.release() }
        record = null
        echo?.release(); echo = null
        noise?.release(); noise = null
        lastLevel = 0f
    }

    companion object {
        /** 40 ms of audio a chunk, near the desktop's capture worklet's frames. */
        const val CHUNK_BYTES = RealtimeWire.SAMPLE_RATE / 25 * 2

        /** How long the reader waits after a failed read before trying again. */
        private const val MIC_RETRY_MILLIS = 20L
    }
}

/**
 * [CallSpeaker] on a streaming [AudioTrack] for voice communication, routed to the loudspeaker unless a headset or
 * Bluetooth device is on: a call held at arm's length, as Cursor's is at the desk. Written from its own thread so
 * the socket's thread never waits on the audio.
 *
 * It holds the audio focus a call takes for as long as it is open, and tells [onHold] when the device takes the audio
 * away for a while (a phone call ringing or answered, another app's call) and when it is back. A headset or Bluetooth
 * device that comes or goes mid-call moves the call's audio to it, or back to the loudspeaker.
 */
// Opening and closing the call's audio are split out so a failed open can undo exactly what it took; whatever stops
// the track is undone and passed on as it came.
@Suppress("TooManyFunctions", "TooGenericExceptionCaught")
class AndroidCallSpeaker(context: Context) : CallSpeaker {
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val previousMode = audio.mode
    private val track: AudioTrack
    private val queue = LinkedBlockingQueue<Chunk>()
    @Volatile private var running = true
    @Volatile private var lastLevel = 0f
    /** Frames handed to the track so far, and where the current item started in them. */
    @Volatile private var framesWritten = 0L
    @Volatile private var current: Item? = null
    private val writer: Thread

    private class Chunk(val pcm: ByteArray, val itemId: String, val contentIndex: Int, val generation: Int)
    private class Item(val itemId: String, val contentIndex: Int, val startFrame: Long)
    @Volatile private var generation = 0

    private val main = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    @Volatile private var holdListener: ((Boolean) -> Unit)? = null
    /** Focus lost for a while (a ringtone, a phone call, another app's call); a permanent loss is not a hold. */
    @Volatile private var focusAway = false
    /** The phone itself is ringing or on a call (Android 12 and later say so without any permission). */
    @Volatile private var phoneBusy = false
    @Volatile private var heldNow = false

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener({ change -> onFocusChange(change) }, main)
        .build()

    private val devices = object : AudioDeviceCallback() {
        // A headset or Bluetooth device came or went: the call's audio follows it, or goes back to the loudspeaker.
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (running) runCatching { routeToLoudspeaker() }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (running) runCatching { routeToLoudspeaker() }
        }
    }

    private val modeListener: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AudioManager.OnModeChangedListener { mode ->
            phoneBusy = mode in PHONE_MODES
            publishHold()
        }
    } else {
        null
    }

    init {
        // A track that can't be built leaves no call mode, focus or listener behind: the caller gets an exception and
        // never an object to release.
        track = try {
            takeAudio()
            buildTrack()
        } catch (e: Exception) {
            giveAudioBack()
            throw e
        }
        writer = Thread({
            while (running) {
                val chunk = try { queue.take() } catch (e: InterruptedException) { break }
                if (chunk.generation != generation || !running) continue
                val item = current
                if (item == null || item.itemId != chunk.itemId || item.contentIndex != chunk.contentIndex) current = Item(chunk.itemId, chunk.contentIndex, framesWritten)
                lastLevel = pcmLevel(chunk.pcm)
                var offset = 0
                while (offset < chunk.pcm.size && running && chunk.generation == generation) {
                    val n = track.write(chunk.pcm, offset, chunk.pcm.size - offset)
                    if (n <= 0) break
                    offset += n
                    framesWritten += n / 2
                }
            }
        }, "call-speaker").apply { isDaemon = true; start() }
    }

    /** The call mode, the route, focus, and the device and mode listeners, as a call takes them. */
    private fun takeAudio() {
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        routeToLoudspeaker()
        runCatching { audio.requestAudioFocus(focusRequest) }
        runCatching { audio.registerAudioDeviceCallback(devices, main) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = modeListener as AudioManager.OnModeChangedListener
            runCatching { audio.addOnModeChangedListener({ it.run() }, listener) }
        }
    }

    private fun buildTrack(): AudioTrack {
        val rate = RealtimeWire.SAMPLE_RATE
        val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val built = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(min, rate / 5 * 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            built.play()
        } catch (e: Exception) {
            built.release()
            throw e
        }
        return built
    }

    /** Undoes [takeAudio]: the listeners, focus, route and mode go back as they were before the call. */
    private fun giveAudioBack() {
        holdListener = null
        runCatching { audio.unregisterAudioDeviceCallback(devices) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audio.removeOnModeChangedListener(modeListener as AudioManager.OnModeChangedListener) }
        }
        runCatching { audio.abandonAudioFocusRequest(focusRequest) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) runCatching { audio.clearCommunicationDevice() }
        else legacySpeakerphone(on = false)
        audio.mode = previousMode
    }

    override fun onHold(listener: (held: Boolean) -> Unit) {
        holdListener = listener
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            // A notification's chime (a duck) is no hold: the call just goes on under it.
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> focusAway = true
            AudioManager.AUDIOFOCUS_GAIN, AudioManager.AUDIOFOCUS_LOSS -> focusAway = false
        }
        publishHold()
    }

    private fun publishHold() {
        val held = running && (focusAway || phoneBusy)
        if (held == heldNow) return
        heldNow = held
        if (!held && running) {
            // A phone call leaves the device in its own mode and routing: the call takes them back.
            runCatching {
                audio.mode = AudioManager.MODE_IN_COMMUNICATION
                routeToLoudspeaker()
            }
        }
        holdListener?.invoke(held)
    }

    private fun routeToLoudspeaker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = audio.availableCommunicationDevices
            val personal = devices.firstOrNull { it.type in PERSONAL_OUTPUTS }
            val target = personal ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            target?.let { runCatching { audio.setCommunicationDevice(it) } }
        } else {
            legacySpeakerphone(on = true)
        }
    }

    @Suppress("DEPRECATION")
    private fun legacySpeakerphone(on: Boolean) {
        val personal = audio.isWiredHeadsetOn || audio.isBluetoothScoOn || audio.isBluetoothA2dpOn
        audio.isSpeakerphoneOn = on && !personal
    }

    override fun play(pcm: ByteArray, itemId: String, contentIndex: Int) {
        if (running && pcm.isNotEmpty()) queue.put(Chunk(pcm, itemId, contentIndex, generation))
    }

    override fun interrupt(): CallSpeaker.Heard? {
        val wasBusy = busy()
        generation++
        queue.clear()
        val item = current
        val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
        runCatching {
            track.pause()
            track.flush()
            track.play()
        }
        // The head restarts from zero after a flush; what was written is counted from there.
        val heard = item?.takeIf { wasBusy }?.let { CallSpeaker.Heard(it.itemId, it.contentIndex, ((head - it.startFrame).coerceAtLeast(0) * 1000) / RealtimeWire.SAMPLE_RATE) }
        framesWritten = 0
        current = null
        lastLevel = 0f
        return heard
    }

    override fun busy(): Boolean {
        val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
        return queue.isNotEmpty() || head < framesWritten
    }

    override fun level(): Float = if (busy()) lastLevel else 0f

    override fun release() {
        running = false
        writer.interrupt()
        queue.clear()
        runCatching { track.stop() }
        track.release()
        giveAudioBack()
    }

    private companion object {
        /** Ringing, on a call, or screening one (4 is MODE_CALL_SCREENING, API 30). */
        val PHONE_MODES = setOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, 4)
        val PERSONAL_OUTPUTS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            26, // TYPE_BLE_HEADSET (API 31)
        )
    }
}
