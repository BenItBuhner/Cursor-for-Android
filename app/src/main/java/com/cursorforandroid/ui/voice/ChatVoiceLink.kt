package com.cursorforandroid.ui.voice

import com.cursorforandroid.data.repo.ConversationState
import com.cursorforandroid.domain.TimelineItem
import com.cursorforandroid.ui.conversation.OutgoingMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Every chat's side of a voice call, held by the app and not by a screen (see [VoiceCalls.Chats]): a job the call's
 * voice agent hands over goes out as the chat's next follow-up on the account, marked as sent by the call (Cursor's
 * `sent_by_voice_call`), behind the turn under way when there is one; the composer is not touched. What the call
 * reads of the chat, and where the agent's turn stands, comes from the chat's state in the repository, which a hold
 * keeps current while no screen shows it.
 */
class ChatVoiceLink(
    private val state: (agentId: String) -> StateFlow<ConversationState>,
    /** Whether jobs can be handed over now: the account's queue is there (Extended mode) and this is no demo. */
    private val canSend: () -> Boolean,
    /** Whether the chat's agent is busy or the account holds queued follow-ups, so a job queues behind them. */
    private val busy: (agentId: String) -> Boolean,
    /** Sends [draft] as the chat's follow-up, queued or not. */
    private val send: (agentId: String, draft: OutgoingMessages.Draft, queued: Boolean) -> Unit,
    private val hold: (agentId: String) -> Unit,
    private val release: (agentId: String) -> Unit,
) : VoiceCalls.Chats {

    override fun host(agentId: String): VoiceCalls.Host = object : VoiceCalls.Host {
        override fun sendTask(request: String): VoiceChat.TaskSent = sendTask(agentId, request)
        override fun writtenLines(): List<WrittenLine> = writtenLinesOf(state(agentId).value.items)
    }

    private fun sendTask(agentId: String, request: String): VoiceChat.TaskSent {
        val text = request.trim()
        if (text.isEmpty() || !canSend()) return VoiceChat.TaskSent.Refused
        val queued = busy(agentId)
        val draft = OutgoingMessages.Draft(
            text = text,
            typed = text,
            images = emptyList(),
            files = emptyList(),
            mode = null,
            planMode = null,
            override = null,
            sentByVoiceCall = true,
        )
        send(agentId, draft, queued)
        return if (queued) VoiceChat.TaskSent.Queued else VoiceChat.TaskSent.UnderWay
    }

    override fun agent(agentId: String): Flow<VoiceCalls.AgentTurn> = state(agentId)
        .map { turnOf(it.runStatus?.isActive == true || it.isStreaming, it.items) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    override fun hold(agentId: String) = hold.invoke(agentId)

    override fun release(agentId: String) = release.invoke(agentId)

    companion object {
        /** The hold a call keeps on its chat, beside background sync's own (see the repository's `hold`). */
        const val HOLD = "voice-call"

        fun turnOf(running: Boolean, items: List<TimelineItem>): VoiceCalls.AgentTurn =
            VoiceCalls.AgentTurn(running, writtenLinesOf(items))
    }
}
