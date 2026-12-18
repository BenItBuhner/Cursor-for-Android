package com.cursorforandroid.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cursorforandroid.AppGraph
import com.cursorforandroid.domain.AgentIndicator
import com.cursorforandroid.domain.AgentRow
import com.cursorforandroid.domain.DeviceTarget
import com.cursorforandroid.domain.MediaMarkup
import com.cursorforandroid.domain.NewChatHome
import com.cursorforandroid.domain.ProjectArrangement
import com.cursorforandroid.domain.Repository
import com.cursorforandroid.share.ShareTarget
import com.cursorforandroid.ui.agents.AgentListUiState
import com.cursorforandroid.ui.agents.AgentRowActions
import com.cursorforandroid.ui.agents.ChatRowMenu
import com.cursorforandroid.ui.components.AttachmentCounts
import com.cursorforandroid.ui.components.ComposerAnchor
import com.cursorforandroid.ui.components.ComposerBox
import com.cursorforandroid.ui.components.CursorCard
import com.cursorforandroid.ui.components.CursorHeader
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.CursorPicker
import com.cursorforandroid.ui.components.CursorSheet
import com.cursorforandroid.ui.components.Dot
import com.cursorforandroid.ui.components.FadingLazyColumn
import com.cursorforandroid.ui.components.FlatIconButton
import com.cursorforandroid.ui.components.HairlineDivider
import com.cursorforandroid.ui.components.LocalSendMotion
import com.cursorforandroid.ui.components.PickerAction
import com.cursorforandroid.ui.components.PickerDismiss
import com.cursorforandroid.ui.components.PickerDivider
import com.cursorforandroid.ui.components.PickerEntry
import com.cursorforandroid.ui.components.PickerItem
import com.cursorforandroid.ui.components.PickerNote
import com.cursorforandroid.ui.components.PickerPresentation
import com.cursorforandroid.ui.components.PickerSection
import com.cursorforandroid.ui.components.PickerWidths
import com.cursorforandroid.ui.components.Pill
import com.cursorforandroid.ui.components.PopoverAnchor
import com.cursorforandroid.ui.components.PullRequestPill
import com.cursorforandroid.ui.components.RefreshableSheetHeader
import com.cursorforandroid.ui.components.RunningGlyph
import com.cursorforandroid.ui.components.SendMotion
import com.cursorforandroid.ui.components.StylusTextInput
import com.cursorforandroid.ui.components.onContextClick
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.components.pullRequestTint
import com.cursorforandroid.ui.components.rememberComposerExpansion
import com.cursorforandroid.ui.components.rememberComposerPickerAnchors
import com.cursorforandroid.ui.components.rememberFilePicker
import com.cursorforandroid.ui.components.rememberMediaPicker
import com.cursorforandroid.ui.components.scrollEdgeFade
import com.cursorforandroid.ui.components.stylusWriting
import com.cursorforandroid.ui.compose.LaunchRefusedHaptic
import com.cursorforandroid.ui.compose.NewAgentUiState
import com.cursorforandroid.ui.compose.NewAgentViewModel
import com.cursorforandroid.ui.compose.rememberComposerMenuActions
import com.cursorforandroid.ui.compose.rememberComposerVoice
import com.cursorforandroid.ui.conversation.LoadNoticeCard
import com.cursorforandroid.ui.conversation.NoticeAction
import com.cursorforandroid.ui.theme.CursorDimens
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.util.AppClock
import com.cursorforandroid.util.TimeFormat
import kotlin.math.roundToInt

/**
 * The "New Chat" pane — the home of the official app: context selectors, the composer, then — as Settings › New chat
 * page chooses ([home]) — the recent chats list with preview cards (cursor.com/agents), the Projects as shortcuts, the
 * two stacked, or nothing (see [homeBlocks]); what does not fill the pane sits in its middle. On phones a 44dp header carries the
 * sidebar toggle.
 *
 * Sending opens the new chat through [onLaunchOpen] right away, before the server has answered, and leaves the
 * composer empty behind it: the launch is on its own from there (see [NewAgentViewModel.launch]), so this pane is
 * ready for the next chat whatever the last one is still waiting on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    graph: AppGraph,
    listState: AgentListUiState,
    onOpenSidebar: (() -> Unit)?,
    onOpenAgent: (AgentRow) -> Unit,
    onLaunchOpen: (agentId: String) -> Unit,
    rowActions: AgentRowActions,
    modifier: Modifier = Modifier,
    /** What the pane lists under the composer; null while the preference is still being read, which lists nothing. */
    home: NewChatHome? = NewChatHome.DEFAULT,
    /** Whether the account has Projects to pin at all: Extended mode, or the demo. */
    projectsAvailable: Boolean = false,
    /** The Projects page's way to a first Project, when there is none. */
    onNewProject: (() -> Unit)? = null,
    /** The Projects page's way to Extended mode, while it is off. */
    onOpenSettings: (() -> Unit)? = null,
    /** The Projects as arranged on the Projects page, and the ones hidden there; null leaves them as they come in. */
    onArrangeProjects: ((ProjectArrangement) -> Unit)? = null,
    /** Ctrl+N asked for the composer: it is scrolled to and focused, and [onComposerFocused] says the ask was taken. */
    focusComposer: Boolean = false,
    onComposerFocused: () -> Unit = {},
) {
    // The draft open here is kept with the screen's saved state: a process ended under the composer opens it again,
    // while an app started afresh begins a new one, the others waiting in the sidebar.
    var openDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val viewModel: NewAgentViewModel = viewModel(factory = NewAgentViewModel.Factory(graph, resume = openDraft))
    val draftId by viewModel.draftId.collectAsStateWithLifecycle()
    LaunchedEffect(draftId) { openDraft = draftId }
    // Every keystroke is a new state, so this body reads it only through derivedStateOf: the composer item reads the
    // prompt in its own scope, and the list's items are not rebuilt under it.
    val stateHolder = viewModel.state.collectAsStateWithLifecycle()
    val state by stateHolder
    val commands by viewModel.commands.collectAsStateWithLifecycle()
    val colors = CursorTheme.colors
    var repoSheet by rememberSaveable { mutableStateOf(false) }
    var branchSheet by rememberSaveable { mutableStateOf(false) }
    var deviceSheet by rememberSaveable { mutableStateOf(false) }
    var modelSheet by rememberSaveable { mutableStateOf(false) }
    val pickerAnchors = rememberComposerPickerAnchors()

    // The Chats filters chosen in the sidebar's menu apply here just the same (the sidebar search does not), so the two
    // lists never disagree about which chats are visible; the cards are newest first.
    val blocks = remember(home, listState, projectsAvailable) { homeBlocks(home, listState, projectsAvailable) }
    val projectGrid = remember { ProjectGridState() }
    // Kept across recompositions so the cards skip while the prompt is typed: the class compares by identity.
    val blockActions = remember(onOpenAgent, rowActions, onNewProject, onOpenSettings, onArrangeProjects) {
        HomeBlockActions(
            onOpenAgent = onOpenAgent,
            rowActions = rowActions,
            onNewProject = onNewProject,
            onOpenSettings = onOpenSettings,
            projectGrid = projectGrid,
            onArrangeProjects = onArrangeProjects,
        )
    }
    // The "+" menu's two pickers: the gallery — images alone in the default mode, images and videos as real files in
    // Extended mode — and, in Extended mode, the document picker for files of any type.
    val counts by remember { derivedStateOf { AttachmentCounts.of(state.attachments, state.files) } }
    val canAttachFiles by remember { derivedStateOf { state.canAttachFiles } }
    val pickMedia = rememberMediaPicker(
        extended = canAttachFiles,
        counts = counts,
        onPickedImages = viewModel::addAttachments,
        onPickedFiles = viewModel::addFiles,
        onError = viewModel::reportError,
    )
    val pickFiles = rememberFilePicker(counts = counts, onPickedFiles = viewModel::addFiles, onError = viewModel::reportError)
    val plusMenu = rememberComposerMenuActions(graph, onPickMedia = pickMedia, onPickFiles = if (canAttachFiles) pickFiles else null)
    val voice = rememberComposerVoice(graph)
    val share by graph.share.offer.collectAsStateWithLifecycle()
    LaunchedEffect(share?.generation, share?.target) {
        val draft = share ?: return@LaunchedEffect
        if (draft.target != ShareTarget.NewChat) return@LaunchedEffect
        viewModel.applyShare(draft.text, draft.attachments, draft.warning)
        graph.share.consume(draft.generation)
    }

    // With the composer focused, an on-screen keyboard gives the page over to it (see KeyboardFocus).
    var composerFocused by remember { mutableStateOf(false) }
    var paneHeight by remember { mutableIntStateOf(0) }
    val keyboardFocus = rememberKeyboardFocus(composerFocused, paneHeight = { paneHeight })
    val givenOver by keyboardFocus.engaged

    Column(modifier.fillMaxSize().background(colors.canvas).onSizeChanged { paneHeight = it.height }.endsArrangingOnTap(projectGrid)) {
        if (onOpenSidebar != null) {
            CursorHeader(leading = { FlatIconButton(CursorIcons.Sidebar, "Open sidebar", onClick = onOpenSidebar) })
        }
        // The list scrolls edge to edge; the last row must still clear the navigation bar (48dp with three buttons).
        val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // The fade sits inside the IME padding so it tracks the visible viewport when the keyboard is up; painted in
        // the canvas colour, since a list resized on every frame of the keyboard's animation cannot afford an
        // offscreen layer per frame.
        val recentState = rememberLazyListState()
        val centring = remember { PageCentring() }
        // While the shortcuts are being arranged the page stands still, so the "Hidden" section opens below them
        // rather than lifting the shortcut under the finger away with the rest.
        centring.held = { projectGrid.arranging }
        centring.alone = { keyboardFocus.fraction }
        LaunchedEffect(recentState) { centring.follow(recentState) }
        // The composer stands alone from the top of the page, wherever the list had been scrolled to when it was focused.
        LaunchedEffect(givenOver) { if (givenOver) recentState.animateScrollToItem(0) }
        var composerFocusRequests by remember { mutableIntStateOf(0) }
        val sendMotion = LocalSendMotion.current
        val composerAnchor = remember { ComposerAnchor() }
        LaunchedEffect(focusComposer) {
            if (focusComposer) {
                recentState.scrollToItem(0)
                composerFocusRequests++
                onComposerFocused()
            }
        }
        LaunchRefusedHaptic(stateHolder)
        // Expanded, the composer runs from under its selectors to just above the pane's foot — the keyboard's edge while
        // it is up — with the lead above it given up as it grows and the page held still at the top.
        val expansion = rememberComposerExpansion()
        centring.squeeze = { expansion.fraction }
        var pageHeight by remember { mutableIntStateOf(0) }
        var composerTop by remember { mutableIntStateOf(0) }
        val density = LocalDensity.current
        val expandedMargins = with(density) { (pageTopPadding(withHeader = onOpenSidebar != null) + ExpandedFootGap).roundToPx() }
        // The list stands clear of the keyboard, not of the navigation bar: with the keyboard down the bar is over its foot.
        val imeInsets = WindowInsets.ime
        val barInsets = WindowInsets.navigationBars
        val footUnderBar = { (barInsets.getBottom(density) - imeInsets.getBottom(density)).coerceAtLeast(0) }
        LaunchedEffect(expansion.expanded) { if (expansion.expanded) recentState.animateScrollToItem(0) }
        projectGrid.page = recentState
        val topPadding = pageTopPadding(withHeader = onOpenSidebar != null)
        val topPaddingPx = with(density) { topPadding.roundToPx() }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .imePadding()
                .then(with(centring) { Modifier.measuringRoom(topPaddingPx) })
                .onSizeChanged { pageHeight = it.height }
                .onGloballyPositioned { page -> projectGrid.pageBounds = page.boundsInWindow().let { it.copy(bottom = it.bottom - footUnderBar()) } }
                .scrollEdgeFade(recentState, surface = colors.canvas)
                .testTag(NewChatHomeTags.PAGE),
            state = recentState,
            userScrollEnabled = !expansion.expanded && !givenOver,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = PageBottomPadding + navigationBar),
            verticalArrangement = centring.arrangement,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(PageCentring.LEAD_KEY) { centring.Lead() }
            item(PageCentring.COMPOSER_KEY) {
                Column(
                    Modifier
                        .widthIn(max = CursorDimens.composerMaxWidth)
                        .fillMaxWidth()
                        .onFocusChanged { composerFocused = it.hasFocus }
                        .onSizeChanged { centring.composerLaidOut(it.height) }
                        .testTag(NewChatHomeTags.COMPOSER),
                ) {
                    NewChatSelectors(state, onRepo = { repoSheet = true }, onBranch = { branchSheet = true }, onDevice = { deviceSheet = true }, anchors = pickerAnchors)
                    ComposerBox(
                        value = state.prompt,
                        onValueChange = viewModel::setPrompt,
                        placeholder = NewChatHomeCopy.PLACEHOLDER,
                        // The prompt is lifted off here and lands in the new chat's first bubble (see SendMotion).
                        onSend = {
                            val flight = sendMotion?.depart(composerAnchor.takeoff(), state.prompt, holdMillis = SendMotion.LaunchHoldMillis)
                            val went = viewModel.launch(onOpen = { agentId ->
                                sendMotion?.bind(flight, agentId)
                                onLaunchOpen(agentId)
                            })
                            if (!went) sendMotion?.cancel(flight)
                        },
                        anchor = composerAnchor,
                        canSend = state.canLaunch,
                        isSending = state.isLaunching,
                        minLines = 3,
                        plusMenu = plusMenu,
                        commands = commands,
                        attachments = state.attachments,
                        onRemoveAttachment = viewModel::removeAttachment,
                        onAddAttachments = viewModel::addAttachments,
                        onAttachmentError = viewModel::reportError,
                        files = state.files,
                        onRemoveFile = viewModel::removeFile,
                        fileUploads = state.fileUploads,
                        onRetryFile = viewModel::retryFile,
                        sendHint = state.uploadHint,
                        media = graph.media,
                        modelLabel = state.modelLabel,
                        onModel = { modelSheet = true },
                        modelAnchor = pickerAnchors.model,
                        // The mode is a pill beside "+" rather than a suffix on the model chip, as on cursor.com/agents.
                        // Plan goes over the documented API; Ask and Debug, in Extended mode, through the account's start.
                        modePill = state.modePill,
                        onModePill = viewModel::setModePill,
                        extendedModes = state.extendedModes,
                        models = state.models,
                        currentModel = state.modelChoice,
                        onPickModel = { viewModel.selectModel(it.model, it.variant) },
                        focusRequests = composerFocusRequests,
                        voice = voice,
                        expansion = expansion,
                        expandRoom = { pageHeight - footUnderBar() - expandedMargins - composerTop },
                        modifier = Modifier.onPlaced { composerTop = it.positionInParent().y.roundToInt() },
                    )
                    state.error?.let { ComposerErrorLine(it, state.errorAsked, onDismiss = viewModel::dismissError) }
                }
            }
            if (blocks.isNotEmpty()) item("gap") { Spacer(Modifier.height(ComposerGap)) }
            items(blocks, key = { it.key }) { block ->
                Box(Modifier.listedUnder(keyboardFocus)) { HomeBlockView(block, nowMillis = listState.nowMillis, actions = blockActions) }
            }
        }
    }

    if (repoSheet) {
        RepositorySheet(
            repos = state.repositories,
            recent = state.recentRepositories,
            selected = state.selectedRepo,
            noRepo = state.noRepo,
            loading = state.isLoadingRepos,
            unavailable = state.reposUnavailable,
            onSelect = viewModel::selectRepo,
            onRefresh = viewModel::refreshRepositories,
            onDismiss = { repoSheet = false },
            device = state.selectedDevice.takeUnless { it.isCloud },
            deviceRepo = state.deviceRepository,
            anchor = pickerAnchors.repository,
        )
    }
    if (branchSheet) {
        BranchSheet(
            branches = state.branches,
            selected = state.ref,
            fromCheckout = state.startsFromCheckout,
            onSelect = viewModel::setRef,
            onDismiss = { branchSheet = false },
            anchor = pickerAnchors.branch,
        )
    }
    if (deviceSheet) {
        DeviceSheet(
            devices = state.devices,
            selected = state.selectedDevice,
            loading = state.isLoadingDevices,
            onSelect = viewModel::selectDevice,
            onRefresh = viewModel::refreshDevices,
            onDismiss = { deviceSheet = false },
            anchor = pickerAnchors.device,
            platform = state.cloudPlatform,
            onPlatform = viewModel::selectCloudPlatform,
        )
    }
    if (modelSheet) {
        ModelSheet(
            models = state.models,
            selectedModel = state.selectedModel,
            selectedVariant = state.selectedVariant,
            loading = state.isLoadingModels,
            unavailable = state.modelsUnavailable,
            onRefresh = viewModel::refreshModels,
            onSelect = viewModel::selectModel,
            onDismiss = { modelSheet = false },
            pinnedIds = state.pinnedModelIds,
            onTogglePin = viewModel::togglePinnedModel,
            anchor = pickerAnchors.model,
        )
    }
}

/**
 * Recent chat row from cursor.com/agents: a preview card on the left, then the title with the unread dot and a
 * metadata line (state glyph · model · repo · age). Long-press opens the same chat menu as the sidebar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentChatRow(
    row: AgentRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = AppClock.now(),
    actions: AgentRowActions? = null,
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val agent = row.agent
    val shape = CursorTheme.shapes.xl
    var menuOpen by remember { mutableStateOf(false) }
    var menuAt by remember { mutableStateOf<IntOffset?>(null) }
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Box(modifier) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (actions != null) {
                    Modifier
                        .clip(shape)
                        .onContextClick { at -> menuAt = at; menuOpen = true }
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = ripple(color = colors.base),
                            onClick = onClick,
                            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menuAt = null; menuOpen = true },
                        )
                } else {
                    Modifier.pressable(onClick, shape)
                },
            )
            .padding(horizontal = CursorDimens.recentRowInset, vertical = CursorDimens.recentRowGap / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviewCard(row)
        Spacer(Modifier.width(CursorDimens.previewToTitle))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(agent.name, style = type.rowMedium, color = colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (row.indicator == AgentIndicator.Unread) {
                    Spacer(Modifier.width(7.dp))
                    Dot(colors.unreadDot, size = CursorDimens.recentDot)
                }
                if (row.indicator == AgentIndicator.Error) {
                    Spacer(Modifier.width(7.dp))
                    Dot(colors.red, size = CursorDimens.recentDot)
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    row.isSnoozed -> Icon(CursorIcons.Clock, "Snoozed", tint = colors.iconQuaternary, modifier = Modifier.size(14.dp))
                    agent.hasPullRequest -> Icon(CursorIcons.GitPullRequest, row.pullRequest?.label ?: "Pull request", tint = pullRequestTint(row.pullRequest), modifier = Modifier.size(14.dp))
                    agent.hasBranch -> Icon(CursorIcons.GitBranch, null, tint = colors.iconTertiary, modifier = Modifier.size(14.dp))
                    row.indicator == AgentIndicator.Running -> RunningGlyph(size = 14.dp, color = if (agent.looksLikeProject) colors.projectTone(agent.projectAppearance?.colorId) else colors.iconTertiary)
                    agent.looksLikeProject -> Icon(CursorIcons.project(agent.projectAppearance?.icon), "Project", tint = colors.projectTone(agent.projectAppearance?.colorId), modifier = Modifier.size(14.dp))
                    else -> Icon(CursorIcons.Sparkle, null, tint = colors.iconQuaternary, modifier = Modifier.size(14.dp))
                }
                agent.modelName?.let { Text(it, style = type.small, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                val workspace = agent.envName?.let(::machineWorkspace) ?: agent.repoShortName
                workspace?.let { Text(it, style = type.small, color = colors.textQuaternary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)) }
                Text(TimeFormat.relativeShort(agent.listedAtMillis, nowMillis), style = type.small, color = colors.textQuaternary)
            }
        }
    }
        if (actions != null && menuOpen) ChatRowMenu(row = row, expanded = true, onDismiss = { menuOpen = false }, actions = actions, at = menuAt)
    }
}

/**
 * A chat on one of the user's machines names the machine and its folder ("dana · checkout-bot") rather than the
 * account's raw `machine#/path` key; null for any other environment.
 */
internal fun machineWorkspace(envName: String): String? {
    val machine = envName.substringBefore('#', missingDelimiterValue = "").trim()
    val path = envName.substringAfter('#', missingDelimiterValue = "").trimEnd('/', '\\')
    val folder = path.substringAfterLast('/').substringAfterLast('\\')
    return when {
        machine.isEmpty() -> null
        folder.isEmpty() -> machine
        else -> "$machine · $folder"
    }
}

@Composable
private fun PreviewCard(row: AgentRow) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val agent = row.agent
    CursorCard(Modifier.size(width = CursorDimens.previewCardWidth, height = CursorDimens.previewCardHeight), shape = CursorTheme.shapes.lg) {
        Box(Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
            when {
                // A Project's card is its icon in its colour, as the Agents Window heads the Project with.
                agent.looksLikeProject -> Icon(CursorIcons.project(agent.projectAppearance?.icon), "Project", tint = colors.projectTone(agent.projectAppearance?.colorId), modifier = Modifier.size(24.dp))
                agent.hasPullRequest -> PullRequestPill(row.pullRequest)
                row.isSnoozed -> Pill("Snoozed", icon = CursorIcons.Clock)
                row.indicator == AgentIndicator.Running -> Pill("Working", icon = CursorIcons.Sparkle)
                row.indicator == AgentIndicator.Error -> Pill("Failed", icon = CursorIcons.Warning, tint = colors.red, fill = colors.red.copy(alpha = 0.14f))
                agent.hasBranch -> Pill("Branch", icon = CursorIcons.GitBranch)
                !agent.summary.isNullOrBlank() -> Text(
                    remember(agent.summary) { MediaMarkup.stripped(agent.summary.orEmpty()) },
                    style = type.code.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = colors.textTertiary,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> Icon(CursorIcons.Cube, null, tint = colors.iconQuaternary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** [LaunchRefusedHaptic] in a scope of its own, so the state it reads on every keystroke recomposes it alone. */
@Composable
private fun LaunchRefusedHaptic(state: State<NewAgentUiState>) {
    LaunchRefusedHaptic(state.value)
}

/**
 * Why the last send did not go through, under the composer. A start the account was asked for and refused ([asked]
 * set, a machine's in Extended mode) is the app's compact notice: the account's words as its title and the call under
 * them (`Asked: POST /…/StartBackgroundComposerFromSnapshot → HTTP 400 failed_precondition`), closed with its X.
 * Anything else is the red line it has always been.
 */
@Composable
internal fun ComposerErrorLine(error: String, asked: String?, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    // A refusal that names GitHub is fixed on the dashboard's integrations page, so the card links there.
    val connectGitHub: (@Composable RowScope.() -> Unit)? = if (ComposerErrorCopy.needsGitHub(error)) {
        { NoticeAction("Connect GitHub", { uriHandler.openUri(ComposerErrorCopy.INTEGRATIONS_URL) }, Modifier.testTag("composer-connect-github")) }
    } else {
        null
    }
    if (asked != null || connectGitHub != null) {
        LoadNoticeCard(
            title = error,
            docked = false,
            onDismiss = onDismiss,
            titleTag = "composer-refusal-title",
            actions = connectGitHub,
            modifier = Modifier.padding(top = 8.dp).testTag("composer-refusal"),
        )
        return
    }
    Row(Modifier.padding(top = 8.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(CursorIcons.Warning, null, tint = CursorTheme.colors.red, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(error, style = CursorTheme.typography.small, color = CursorTheme.colors.red, modifier = Modifier.testTag("composer-error"))
    }
}

internal object ComposerErrorCopy {
    /** Where Grok Build's GitHub integration is connected or given access to more repositories (its docs' link). */
    const val INTEGRATIONS_URL = "https://cursor.com/dashboard/integrations"

    fun needsGitHub(error: String): Boolean {
        val lower = error.lowercase()
        // A refusal Extended mode answers says so itself; the link is for one only the integration can fix.
        return "github" in lower && "extended mode" !in lower && listOf("app", "connect", "access", "install", "integration").any { it in lower }
    }
}

/**
 * The source picker, on Cursor's repository dropdown: a search, the recent repositories under "Recents" and the
 * catalogue under "All", the device's checkout first where it has one, then "Start from scratch" and Refresh at the
 * foot as Cursor's "+" rows. Shared with the quick composer.
 */
@Composable
internal fun RepositorySheet(
    repos: List<Repository>,
    recent: List<Repository>,
    selected: Repository?,
    noRepo: Boolean,
    loading: Boolean,
    unavailable: Boolean,
    onSelect: (Repository?) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    /** The machine or pool the next chat runs on, when it is not Cloud. */
    device: DeviceTarget? = null,
    /** The repository [device] is checked out at, when it reports one (see [NewAgentUiState.deviceRepository]). */
    deviceRepo: Repository? = null,
    anchor: PopoverAnchor? = null,
    presentation: PickerPresentation? = null,
) {
    CursorPicker(
        onDismiss = onDismiss,
        anchor = anchor,
        title = "Repository",
        searchPlaceholder = "Search repositories\u2026",
        width = PickerWidths.Wide,
        presentation = presentation,
        testTag = REPOSITORY_PICKER_TAG,
        entries = { query -> repositoryEntries(query, repos, recent, selected, noRepo, loading, unavailable, device, deviceRepo, onSelect, onRefresh) },
    )
}

internal const val REPOSITORY_PICKER_TAG = "repository-picker"

private fun repositoryEntries(
    query: String,
    repos: List<Repository>,
    recent: List<Repository>,
    selected: Repository?,
    noRepo: Boolean,
    loading: Boolean,
    unavailable: Boolean,
    device: DeviceTarget?,
    deviceRepo: Repository?,
    onSelect: (Repository?) -> Unit,
    onRefresh: () -> Unit,
): List<PickerEntry> = buildList {
    val filter = query.trim()
    // The list keys rows on the URL, so duplicates from the catalogue must go before they reach the list.
    fun matches(repo: Repository) = repo.slug.contains(filter, ignoreCase = true)
    val recentVisible = recent.distinctBy { it.url }.filter(::matches)
    val recentSlugs = recent.map { it.slug.lowercase() }.toSet()
    val restVisible = repos.distinctBy { it.url }.filter { matches(it) && it.slug.lowercase() !in recentSlugs }
    // The device's repository leads the list when the catalogue does not carry it (a checkout Cursor's GitHub
    // app does not see), as does a selection the catalogue lacks: either must still show checked.
    val listedUrls = (recent + repos).map { it.url }.toSet()
    val unlisted = listOfNotNull(deviceRepo, selected?.takeIf { !noRepo }).distinctBy { it.url }.filter { it.url !in listedUrls && matches(it) }
    fun row(prefix: String, repo: Repository, detail: String? = repo.slug.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }) = PickerItem(
        key = "$prefix:${repo.url}",
        label = repo.shortName,
        detail = detail,
        icon = CursorIcons.Repo,
        selected = !noRepo && repo.url == selected?.url,
        onPick = { onSelect(repo) },
    )
    unlisted.forEach { repo ->
        add(row("unlisted", repo, detail = if (deviceRepo?.url == repo.url) "on ${device?.label ?: "the device"}" else repo.slug.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }))
    }
    if (recentVisible.isNotEmpty()) {
        add(PickerSection("recents", "Recents"))
        recentVisible.forEach { add(row("recent", it)) }
    }
    if (restVisible.isNotEmpty()) {
        if (recentVisible.isNotEmpty()) add(PickerSection("all", "All"))
        restVisible.forEach { add(row("repo", it)) }
    }
    if (unavailable && repos.isEmpty()) {
        add(PickerNote("unavailable", "Couldn't load repositories"))
    }
    if (recentVisible.isEmpty() && restVisible.isEmpty() && repos.isNotEmpty()) {
        add(PickerNote("no-match", "No repositories match \"$filter\""))
    }
    if (isNotEmpty()) add(PickerDivider("actions-divider"))
    // The web composer's source for a chat without a repository; on a machine or pool the worker's own checkout stands in.
    add(
        PickerAction(
            key = "none",
            label = NewAgentUiState.START_FROM_SCRATCH,
            icon = CursorIcons.Plus,
            selected = noRepo,
            dismiss = PickerDismiss.All,
            onClick = { onSelect(null) },
        ),
    )
    add(PickerAction("refresh", "Refresh repositories", onClick = onRefresh, icon = CursorIcons.Refresh, busy = loading))
}

/** Small 12sp label above a group of sheet rows ("Options", a model's name above its variants). */
@Composable
internal fun SheetSectionLabel(text: String) {
    Text(text, style = CursorTheme.typography.small, color = CursorTheme.colors.textTertiary, modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp))
}

@Composable
internal fun SheetSearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val shape = CursorTheme.shapes.base
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .stylusWriting()
            .background(colors.fillFaint, shape)
            .border(CursorDimens.hairline, colors.strokeSubtle, shape)
            .height(38.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CursorIcons.Search, null, tint = colors.iconTertiary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(8.dp))
        StylusTextInput {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = type.base.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.textPrimary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner -> Box { if (value.isEmpty()) Text(placeholder, style = type.base, color = colors.textQuaternary); inner() } },
            )
        }
    }
}

/** Sheet list row: optional 17px glyph, title with an optional 12sp detail line, accent check when selected. */
@Composable
internal fun SheetRow(title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .pressable(onClick, CursorTheme.shapes.base)
            .heightIn(min = CursorDimens.listRow)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.iconSecondary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = type.base, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = type.small, color = colors.textQuaternary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (checked) {
            Spacer(Modifier.width(12.dp))
            Icon(CursorIcons.Check, null, tint = colors.accent, modifier = Modifier.size(16.dp))
        }
    }
}
