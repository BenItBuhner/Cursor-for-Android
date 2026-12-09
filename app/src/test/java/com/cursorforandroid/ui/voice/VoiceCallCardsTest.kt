package com.cursorforandroid.ui.voice

import com.cursorforandroid.domain.AssistantMessage
import com.cursorforandroid.domain.TranscriptRow
import com.cursorforandroid.domain.UserMessage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Where a chat's call cards sit among its rows, and what each says, as Cursor's desktop has them. */
class VoiceCallCardsTest {

    private val rows = listOf(
        TranscriptRow.Item(UserMessage("u1", "Fix the login.")),
        TranscriptRow.Item(AssistantMessage("a1", "Fixed.")),
        TranscriptRow.Item(UserMessage("u2", "Ship it.")),
    )

    private fun record(id: String, anchor: String?, connected: Long? = 0L, ended: Long? = null) =
        VoiceCalls.Record(id, "bc-1", anchor, startedAtWallMs = 0L, connectedAtMs = connected, endedAtMs = ended)

    @Test
    fun `a card sits right after the line its call started after`() {
        val placed = VoiceCallCards.place(rows, listOf(record("c1", "a1")))
        assertThat(placed.map { it.key }).containsExactly("u1", "a1", "voice-call:c1", "u2").inOrder()
    }

    @Test
    fun `a call that started on an empty chat sits at the top`() {
        val placed = VoiceCallCards.place(rows, listOf(record("c1", null)))
        assertThat(placed.first().key).isEqualTo("voice-call:c1")
    }

    @Test
    fun `calls after the same line keep their order, and one whose line isn't loaded goes last`() {
        val placed = VoiceCallCards.place(
            rows,
            listOf(record("c1", "a1"), record("c2", "gone"), record("c3", "a1")),
        )
        assertThat(placed.map { it.key })
            .containsExactly("u1", "a1", "voice-call:c1", "voice-call:c3", "u2", "voice-call:c2").inOrder()
    }

    @Test
    fun `a call that never came up and is over has no card`() {
        val never = record("c1", "a1", connected = null, ended = 5_000L)
        assertThat(VoiceCallCards.place(rows, listOf(never))).isEqualTo(rows)
    }

    @Test
    fun `the card says how the call stands`() {
        assertThat(VoiceCallCards.status(record("c1", null, connected = null), "")).isEqualTo("Connecting")
        assertThat(VoiceCallCards.status(record("c1", null, connected = 0L), "1:12")).isEqualTo("Ongoing · 1:12")
        assertThat(VoiceCallCards.status(record("c1", null, connected = 1_000L, ended = 43_000L), ""))
            .isEqualTo("Ended · 0:42")
        assertThat(VoiceCallCards.status(record("c1", null, connected = null, ended = 1_000L), "")).isEqualTo("Ended")
    }

    @Test
    fun `the anchor is the chat's newest written line`() {
        val items = listOf(UserMessage("u1", "Fix the login."), AssistantMessage("a1", "Fixed."))
        assertThat(VoiceCallCards.anchorOf(items)).isEqualTo("a1")
        assertThat(VoiceCallCards.anchorOf(emptyList())).isNull()
    }
}
