package com.cursorforandroid.ui.voice

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cursorforandroid.domain.TimelineItem
import com.cursorforandroid.domain.TranscriptRow
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.theme.CursorTheme

/** The chat's calls, by id, for the cards among its rows (see [VoiceCallCards.place]); the chat's screen gives them. */
val LocalVoiceCallRecords = compositionLocalOf<Map<String, VoiceCalls.Record>> { emptyMap() }

/**
 * Where a chat's calls sit among its rows, as Cursor's desktop places its call cards (`useVoiceCallPlacements`): each
 * right after the written line it started after, or at the top of a chat that had none, or at the end when that line
 * is not among the rows (yet). A call that never came up and is over has no card.
 */
object VoiceCallCards {
    fun shows(record: VoiceCalls.Record): Boolean = record.connectedAtMs != null || !record.ended

    fun place(rows: List<TranscriptRow>, records: List<VoiceCalls.Record>): List<TranscriptRow> {
        val shown = records.filter(::shows)
        if (shown.isEmpty()) return rows
        val out = rows.toMutableList()
        val unplaced = mutableListOf<TranscriptRow>()
        // Later calls go in first at the same anchor so that, each inserted just after it, they end up oldest first.
        shown.asReversed().forEach { record ->
            val card = TranscriptRow.VoiceCall(record.id)
            val anchor = record.anchorId
            val found = if (anchor == null) -1 else out.indexOfFirst { draws(it, anchor) }
            when {
                anchor == null -> out.add(0, card)
                found < 0 -> unplaced.add(0, card)
                else -> out.add(found + 1, card)
            }
        }
        return out + unplaced
    }

    private fun draws(row: TranscriptRow, id: String): Boolean = when (row) {
        is TranscriptRow.Item -> row.item.id == id
        else -> row.key == id
    }

    /** "Connecting", "Ongoing · 1:12", "Ended · 0:42", or "Ended" for a call that never came up. */
    fun status(record: VoiceCalls.Record, ongoing: String): String = when {
        record.ended -> record.durationMs?.let { "${VoiceChatCopy.Ended} · ${VoiceChatCopy.elapsed(it)}" }
            ?: VoiceChatCopy.Ended
        record.connectedAtMs == null -> VoiceChatCopy.Connecting
        else -> "${VoiceChatCopy.Ongoing} · $ongoing"
    }

    /** The written chat's newest line, for a call starting now to sit after. */
    fun anchorOf(items: List<TimelineItem>): String? = writtenLinesOf(items).lastOrNull()?.id
}

/**
 * Cursor's call card (`VoiceCallCard`), drawn as the transcript's event lines are: the waveform, "Voice chat", and
 * how the call stands — "Connecting", "Ongoing · 1:12" with its clock running, "Ended · 0:42". A tap opens the
 * call's transcript, during the call and after it.
 */
@Composable
fun VoiceCallCardRow(callId: String, modifier: Modifier = Modifier) {
    val record = LocalVoiceCallRecords.current[callId] ?: return
    VoiceCallCardRow(record, modifier)
}

@Composable
fun VoiceCallCardRow(record: VoiceCalls.Record, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    var transcript by rememberSaveable(record.id) { mutableStateOf(false) }
    val ongoing = record.connectedAtMs?.takeIf { !record.ended }?.let { rememberElapsed(it) }.orEmpty()
    val status = VoiceCallCards.status(record, ongoing)
    Row(
        modifier
            .fillMaxWidth()
            .testTag(VoiceChatTags.Card),
    ) {
        Row(
            Modifier
                .offset(x = (-6).dp)
                .clip(CursorTheme.shapes.base)
                .pressable({ transcript = true }, CursorTheme.shapes.base)
                .semantics { contentDescription = "${VoiceChatCopy.Title}, ${VoiceChatCopy.ViewTranscript}" }
                .heightIn(min = 28.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(CursorIcons.CallWaveform, null, tint = colors.iconTertiary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(7.dp))
            Text(VoiceChatCopy.Title, style = type.base, color = colors.textSecondary, maxLines = 1)
            Text(
                " · $status",
                style = type.base.copy(fontFeatureSettings = "tnum"),
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(VoiceChatTags.CardStatus),
            )
        }
    }
    if (transcript) {
        VoiceCallTranscriptSheet(
            turns = record.turns,
            startedAtWallMs = record.startedAtWallMs,
            status = status,
            onDismiss = { transcript = false },
        )
    }
}
