package com.cursorforandroid.ui.panel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cursorforandroid.ui.components.AttachmentCounts
import com.cursorforandroid.ui.components.rememberFilePicker
import com.cursorforandroid.ui.components.rememberMediaPicker
import com.cursorforandroid.ui.components.rememberPopoverAnchor
import com.cursorforandroid.ui.compose.rememberComposerMenuActions
import com.cursorforandroid.ui.compose.rememberComposerVoice
import com.cursorforandroid.ui.conversation.ConversationViewModel
import com.cursorforandroid.ui.home.ModelSheet
import com.cursorforandroid.AppGraph
import com.cursorforandroid.data.repo.AgentRepository
import com.cursorforandroid.domain.Agent
import com.cursorforandroid.domain.RunStatus
import com.cursorforandroid.domain.StorePath
import com.cursorforandroid.domain.SubagentPlacement
import com.cursorforandroid.domain.TranscriptPresenter
import com.cursorforandroid.ui.components.ComposerBox
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.FlatIconButton
import com.cursorforandroid.ui.components.LocalMarkdownMedia
import com.cursorforandroid.ui.components.MarkdownMediaContext
import com.cursorforandroid.ui.components.ShimmerText
import com.cursorforandroid.ui.components.StylusTextInput
import com.cursorforandroid.ui.components.cursorSurface
import com.cursorforandroid.ui.components.scrollEdgeFade
import com.cursorforandroid.ui.components.stylusWriting
import com.cursorforandroid.ui.conversation.LocalTranscriptControls
import com.cursorforandroid.ui.conversation.OlderPagingEffect
import com.cursorforandroid.ui.conversation.OlderTurnsRow
import com.cursorforandroid.ui.conversation.PresentedTranscript
import com.cursorforandroid.ui.conversation.TranscriptControls
import com.cursorforandroid.ui.conversation.TranscriptRowView
import com.cursorforandroid.ui.conversation.workingCaption
import com.cursorforandroid.ui.media.ConversationMedia
import com.cursorforandroid.ui.theme.CursorDimens
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.Motion
import com.cursorforandroid.ui.theme.pressBounce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Another chat — a worker, a subagent, a side chat, the Project's coordinator — beside this one, as its own tab, the
 * way the desktop opens a subagent in a pane: the chat's transcript as its own screen draws it, the newest turn at the
 * bottom, and along the bottom the same composer the chat docks, to message it or stop it without leaving this chat.
 * The tab's chip already names it, so there is no title row.
 */
@Composable
internal fun AgentTab(tab: PanelTab.Agent, state: PanelState, actions: PanelActions, modifier: Modifier = Modifier) {
    val graph = LocalPanelGraph.current
    val agent = state.tabAgents[tab.agentId]
    Column(modifier.fillMaxSize().testTag("agent-tab")) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (graph == null) {
                PanelNote("The transcript opens here inside a running conversation.", Modifier.padding(vertical = 8.dp))
            } else {
                AgentTranscript(graph, tab.agentId, agent, actions)
            }
        }
        if (graph == null) {
            AgentComposer(
                agentId = tab.agentId,
                modelLabel = agent?.modelName,
                running = agent?.isRunning == true,
                onSend = { actions.sendToAgent(tab.agentId, it) },
                onStop = { actions.stopAgent(tab.agentId) },
            )
        } else {
            ChatComposer(graph, tab.agentId, onStop = { actions.stopAgent(tab.agentId) })
        }
    }
}

/**
 * The composer the chat's own screen docks, on that chat's own view model: its draft, "+" with its pickers, the
 * model chip and its sheet, the mode pill, `/` commands, dictation and Stop, so writing to a subagent here is writing
 * to it in its chat.
 */
@Composable
private fun ChatComposer(graph: AppGraph, agentId: String, onStop: () -> Unit) {
    val viewModel: ConversationViewModel = viewModel(key = "conversation-$agentId", factory = ConversationViewModel.Factory(graph, agentId))
    val draft by viewModel.draftText.collectAsStateWithLifecycle()
    val presented by viewModel.presented.collectAsStateWithLifecycle()
    val attachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val files by viewModel.pendingFiles.collectAsStateWithLifecycle()
    val fileUploads by viewModel.fileUploads.collectAsStateWithLifecycle()
    val uploadHint by viewModel.uploadHint.collectAsStateWithLifecycle()
    val picker by viewModel.modelPicker.collectAsStateWithLifecycle()
    val commands by viewModel.commands.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val agent by viewModel.agent.collectAsStateWithLifecycle()
    val isDemo = graph.session.isDemo
    val archived = agent?.isArchived == true
    val running = presented.state.let { it.runStatus?.isActive == true || it.isStreaming }
    val extendedFiles = capabilities.promptFiles && !isDemo
    val counts = AttachmentCounts.of(attachments, files)
    val pickMedia = rememberMediaPicker(
        extended = extendedFiles,
        counts = counts,
        onPickedImages = viewModel::addAttachments,
        onPickedFiles = viewModel::addFiles,
        onError = viewModel::showMessage,
    )
    val pickFiles = rememberFilePicker(counts = counts, onPickedFiles = viewModel::addFiles, onError = viewModel::showMessage)
    val plusMenu = rememberComposerMenuActions(graph, onPickMedia = pickMedia, onPickFiles = if (extendedFiles) pickFiles else null)
    val voice = rememberComposerVoice(graph)
    val modelAnchor = rememberPopoverAnchor()
    var modelSheet by rememberSaveable(agentId) { mutableStateOf(false) }
    ComposerBox(
        value = draft,
        onValueChange = viewModel::setDraft,
        placeholder = if (archived) "Unarchive to follow up" else "Add a follow-up",
        onSend = { viewModel.submit() },
        canSend = (draft.isNotBlank() || attachments.isNotEmpty() || files.isNotEmpty()) && !archived,
        isRunning = running,
        onStop = onStop,
        plusMenu = plusMenu,
        commands = commands,
        attachments = attachments,
        onRemoveAttachment = viewModel::removeAttachment,
        onAddAttachments = viewModel::addAttachments,
        onAttachmentError = viewModel::showMessage,
        files = files,
        onRemoveFile = viewModel::removeFile,
        fileUploads = fileUploads,
        onRetryFile = viewModel::retryFile,
        sendHint = uploadHint,
        mediaAgentId = agentId,
        media = graph.media,
        modelLabel = picker.chipLabel,
        onModel = if (archived) null else ({ modelSheet = true }),
        modelAnchor = modelAnchor,
        modePill = picker.modePill,
        onModePill = viewModel::setModePill,
        extendedModes = capabilities.agentModes && !isDemo,
        models = picker.models,
        currentModel = picker.selected,
        onPickModel = if (archived) null else ({ viewModel.selectModel(it.model, it.variant) }),
        voice = voice.takeUnless { archived },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CursorDimens.composerGutter)
            .padding(top = 6.dp, bottom = CursorDimens.composerGutter)
            .testTag("agent-composer"),
    )
    if (modelSheet) {
        ModelSheet(
            models = picker.models,
            selectedModel = picker.selected?.model,
            selectedVariant = picker.selected?.variant,
            loading = picker.isLoading,
            unavailable = picker.unavailable,
            onRefresh = viewModel::refreshModels,
            onSelect = viewModel::selectModel,
            onDismiss = { modelSheet = false },
            pinnedIds = picker.pinnedModelIds,
            onTogglePin = viewModel::togglePinnedModel,
            anchor = modelAnchor,
        )
    }
}

/**
 * Without the app's graph (a test's panel alone), the same composer box over the panel's own send and stop.
 * The tab's composer: the chat's own composer box, the same one the conversation docks, so a message to another chat
 * reads and sends the way one to this chat does; stop while that chat is working and nothing is typed.
 */
@Composable
private fun AgentComposer(agentId: String, modelLabel: String?, running: Boolean, onSend: (String) -> Unit, onStop: () -> Unit) {
    var text by rememberSaveable(agentId) { mutableStateOf("") }
    ComposerBox(
        value = text,
        onValueChange = { text = it },
        placeholder = "Add a follow-up",
        onSend = {
            val message = text.trim()
            if (message.isNotEmpty()) {
                onSend(message)
                text = ""
            }
        },
        isRunning = running,
        onStop = onStop,
        modelLabel = modelLabel,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CursorDimens.composerGutter)
            .padding(top = 6.dp, bottom = CursorDimens.composerGutter)
            .testTag("agent-composer"),
    )
}


/** Where the chat stands, then its repository and branch: "Running · cursor-for-android · cursor/icons-c930". */
internal fun agentCaption(agent: Agent?): String? {
    agent ?: return null
    val status = when (agent.runStatus) {
        RunStatus.CREATING -> "Starting"
        RunStatus.RUNNING -> "Running"
        RunStatus.FINISHED -> "Finished"
        RunStatus.ERROR -> "Failed"
        RunStatus.CANCELLED -> "Cancelled"
        RunStatus.EXPIRED -> "Expired"
        RunStatus.UNKNOWN, null -> null
    }
    return listOfNotNull(status, agent.repoShortName, agent.branchName).joinToString(" · ").ifBlank { null }
}

/**
 * The tab's transcript: the chat attached while the tab shows (the conversation repository counts its screens, so the
 * chat's own screen and this tab can both hold it), presented through the chat's presenter off the main thread, and
 * laid out bottom-up. Its figures resolve against its own agent, its links to agents and store files open as tabs of
 * the panel, and a worker's card opens that worker's tab.
 */
@Composable
private fun AgentTranscript(graph: AppGraph, agentId: String, agent: Agent?, actions: PanelActions) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    DisposableEffect(graph, agentId) {
        graph.conversations.attach(agentId)
        onDispose { graph.conversations.detach(agentId) }
    }
    // A chat the list has not loaded — a worker of a large Project, a subagent — is read by its id, and the list keeps it.
    LaunchedEffect(graph, agentId) { if (graph.agents.agent(agentId) == null) graph.agents.loadDetail(agentId) }
    val presenter = remember(graph, agentId) { graph.presenters.forAgent(agentId) }
    val initial = remember(presenter) {
        val now = graph.conversations.state(agentId).value
        val project = graph.agents.agent(agentId)?.looksLikeProject == true
        // A chat a screen showed before keeps its rows (see TranscriptPresenters): the first frame draws them.
        val presented = if (presenter.isWarm && now.items.isNotEmpty()) presenter.present(now.items, project || now.isProjectConversation, now.runStatus?.isActive == true || now.isStreaming) else TranscriptPresenter.Presented.EMPTY
        PresentedTranscript(now, presented)
    }
    val presentations = remember(presenter) {
        combine(graph.conversations.state(agentId), graph.agents.state.map { s -> s.agents.firstOrNull { it.id == agentId }?.looksLikeProject == true }.distinctUntilChanged()) { c, project -> c to project }
            .conflate()
            .map { (c, project) ->
                withContext(Dispatchers.Default) {
                    PresentedTranscript(c, presenter.present(c.items, coordinatorMode = project || c.isProjectConversation, runActive = c.runStatus?.isActive == true || c.isStreaming))
                }
            }
    }
    val presented by presentations.collectAsStateWithLifecycle(initial)
    val conversation = presented.state
    val rows = presented.rows
    val linkedAgents = rememberLinkedAgents(graph.agents)
    val models by graph.catalog.models.collectAsStateWithLifecycle()
    val placement = SubagentPlacement.of(agent?.envType)
    val controls = remember(actions, linkedAgents, presented.coordinatorMode, models, presented.subagents, conversation.subagentRuns, placement) {
        TranscriptControls(
            onOpenAgent = actions::openAgent,
            agentById = linkedAgents::get,
            coordinatorMode = presented.coordinatorMode,
            models = models,
            subagents = presented.subagents,
            placement = placement,
            subagentActivity = graph.subagentActivity::of,
            subagentRuns = conversation.subagentRuns,
        )
    }
    val parent = LocalMarkdownMedia.current
    val latestItems = rememberUpdatedState(presented.items)
    val media = remember(parent, agentId, actions) {
        parent?.let { chat ->
            MarkdownMediaContext(
                agentId = agentId,
                loader = chat.loader,
                canReadStores = chat.canReadStores,
                onOpenStorePath = { path -> actions.openStorePath(path, agentId) { path.ownerId(agentId)?.let { actions.openUrl(StorePath.webUrl(it)) } } },
                entries = { ConversationMedia.of(latestItems.value) },
                onBeforeOpen = chat.onBeforeOpen,
                onOpenAgentLink = { link -> if (link.isDesktop) actions.openUrl(link.webUrl) else actions.openAgent(link.agentId) },
            )
        }
    }
    val listState = rememberLazyListState()
    val hasOlder = conversation.hasOlder && rows.isNotEmpty()
    val transcriptAreaPx = remember { mutableIntStateOf(0) }
    // Older turns are paged in by what the list draws, as the chat's own screen does (see OlderPaging).
    OlderPagingEffect(
        agentId,
        listState,
        rows,
        canPage = hasOlder && !conversation.isLoadingOlder,
        areaHeight = transcriptAreaPx,
    ) { graph.conversations.loadOlder(agentId) }
    val working = conversation.runStatus?.isActive == true || conversation.isStreaming
    if (rows.isEmpty()) {
        val failure = conversation.error ?: conversation.transcriptError?.let { "Couldn't load the transcript: $it" }
        val edge = Modifier.padding(top = 8.dp)
        when {
            presented === initial && conversation.items.isNotEmpty() || conversation.isLoading -> LoadingRow("Loading…", edge)
            failure != null -> FailedRow(failure, onRetry = { graph.conversations.reload(agentId) }, modifier = edge)
            else -> PanelNote(if (conversation.transcriptUnavailable) "The transcript isn't available for this chat." else "Nothing here yet.", edge.testTag("agent-transcript-empty"))
        }
        return
    }
    CompositionLocalProvider(LocalMarkdownMedia provides media, LocalTranscriptControls provides controls) {
        Box(Modifier.fillMaxSize().onSizeChanged { transcriptAreaPx.intValue = it.height }) {
            LazyColumn(
                state = listState,
                reverseLayout = true,
                // Not fillMaxSize: a short transcript sizes to its rows and reads from the top.
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).scrollEdgeFade(listState, reverseLayout = true).testTag("agent-transcript"),
                contentPadding = PaddingValues(start = PanelGutter, end = PanelGutter, top = 6.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Declared bottom-up. The first item is a sliver the list stays anchored on while the reader is at the
                // bottom, so a new turn lands above it in view; scrolled away, the rows on screen hold still instead.
                item(key = "end", contentType = "end") { Spacer(Modifier.height(1.dp)) }
                if (working) item(key = "working", contentType = "working") { ShimmerText(conversation.workingCaption(), style = type.base, color = colors.textTertiary) }
                items(rows.asReversed(), key = { it.key }, contentType = { it::class }) { row -> TranscriptRowView(row, Modifier.fillMaxWidth()) }
                if (hasOlder) {
                    item(key = "older", contentType = "older") {
                        OlderTurnsRow(isLoading = conversation.isLoadingOlder, onLoad = { graph.conversations.loadOlder(agentId) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/**
 * The list's rows of the agents the tab's transcript names — its workers, its subagents — by id: each id joins when a
 * row first asks for it, and a row reading one follows that agent alone, not every change to the account's list.
 */
@Stable
private class LinkedAgents(private val agents: AgentRepository, private val asked: MutableStateFlow<Set<String>>, private val rows: State<Map<String, Agent>>) {
    fun get(id: String): Agent? {
        val known = rows.value
        if (id in known) return known[id]
        if (id !in asked.value) asked.update { it + id }
        return agents.agent(id)
    }
}

@Composable
private fun rememberLinkedAgents(agents: AgentRepository): LinkedAgents {
    val asked = remember(agents) { MutableStateFlow<Set<String>>(emptySet()) }
    val flow = remember(agents, asked) {
        combine(asked, agents.state) { ids, s -> if (ids.isEmpty()) emptyMap() else s.agents.filter { it.id in ids }.associateBy { it.id } }.distinctUntilChanged()
    }
    val rows = flow.collectAsStateWithLifecycle(initialValue = emptyMap())
    return remember(agents, asked, rows) { LinkedAgents(agents, asked, rows) }
}

