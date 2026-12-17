package com.cursorforandroid.ui.panel

import androidx.compose.ui.unit.Dp
import com.cursorforandroid.ui.components.CursorMenuItem
import com.cursorforandroid.ui.components.CursorMenu
import com.cursorforandroid.domain.ScmHost
import com.cursorforandroid.domain.MergeMethod
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cursorforandroid.domain.ChangedFile
import com.cursorforandroid.domain.ChangedFileStatus
import com.cursorforandroid.domain.PullRequestAction
import com.cursorforandroid.domain.PullRequestView
import com.cursorforandroid.domain.ReviewVerdict
import com.cursorforandroid.domain.TranscriptContent
import com.cursorforandroid.ui.components.CursorButton
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.FadingLazyColumn
import com.cursorforandroid.ui.components.FlatIconButton
import com.cursorforandroid.ui.components.HairlineDivider
import com.cursorforandroid.ui.components.MarkdownText
import com.cursorforandroid.ui.components.Pill
import com.cursorforandroid.ui.components.PullRequestPill
import com.cursorforandroid.ui.components.cursorSurface
import com.cursorforandroid.ui.components.fadingVerticalScroll
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.components.pullRequestTint
import com.cursorforandroid.ui.conversation.LineCounts
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.Motion
import com.cursorforandroid.ui.theme.pressBounce
import com.cursorforandroid.util.TimeFormat

/*
 * The panel's review tabs, laid out the way Grok Build's desktop lays out its diff and pull request panes
 * (`pr-stats-header`, `diff-tab-header-area`, the Description · Changes · Checks · Reviews view toggle): Changes,
 * the pull request, and Files, each a tab of its own on the strip rather than a fold of one long list.
 */

/** The test tag every tab's scrolling body wears, so a test scrolls whichever tab is showing the same way. */
internal const val PanelBodyTag = "panel-sections"

// -- Changes -----------------------------------------------------------------------------------------------------------

/**
 * The chat's changes: "3 Files Changed +61 −12" with Expand all and Refresh, where they come from (the pull request,
 * or the branch against its base), then one card per file that unfolds onto its patch, line numbers in the gutter.
 * Without the pull request's or the branch's files, the edits the stream carried, each opening its file tab too.
 */
@Composable
internal fun ChangesTab(state: PanelState, actions: PanelActions, modifier: Modifier = Modifier) {
    LaunchedEffect(state.agentId, state.prUrl, state.capabilities) {
        actions.loadPullRequest()
        actions.loadDiff()
    }
    val files = state.changedFiles
    val local = state.content.changes
    // The branch's files wear their own tag, as the Changes section's did, so a test can tell the two sources apart.
    val fileTag = if (state.pullRequest.valueOrNull?.files.isNullOrEmpty()) "branch-diff-file" else "changed-file"
    val expanded = rememberExpandedFiles()
    val openByDefault = files.size <= OPEN_BY_DEFAULT_FILES
    val keys = if (files.isNotEmpty()) files.map { it.path } else local.map { it.path }
    val anyOpen = keys.any { expanded[it] ?: openByDefault }
    FadingLazyColumn(modifier.fillMaxSize().testTag(PanelBodyTag), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "stats") {
            val added = if (files.isNotEmpty()) files.sumOf { it.additions } else local.sumOf { it.linesAdded ?: 0 }
            val removed = if (files.isNotEmpty()) files.sumOf { it.deletions } else local.sumOf { it.linesRemoved ?: 0 }
            StatsHeader(
                count = keys.size,
                added = added,
                removed = removed,
                source = changesSource(state),
                allOpen = anyOpen,
                onToggleAll = if (keys.isEmpty()) null else ({ val open = !anyOpen; keys.forEach { expanded[it] = open } }),
                onRefresh = { actions.loadPullRequest(force = true); actions.loadDiff(force = true) },
            )
        }
        when {
            files.isNotEmpty() -> items(files, key = { "file:${it.path}" }) { file ->
                ChangedFileCard(
                    name = file.name,
                    directory = file.directory(),
                    status = file.status,
                    added = file.additions,
                    removed = file.deletions,
                    patch = file.patch,
                    expanded = expanded[file.path] ?: openByDefault,
                    onToggle = { expanded[file.path] = !(expanded[file.path] ?: openByDefault) },
                    modifier = Modifier.padding(horizontal = CardGutter).testTag(fileTag),
                    // A branch file opens whole in the viewer, as it was and as it is (see FileView.BranchDiff).
                    onOpen = state.branchDiffFiles.takeIf { fileTag == "branch-diff-file" }?.firstOrNull { it.path == file.path }?.let { branch -> { actions.openBranchDiffFile(branch) } },
                    previousPath = file.previousPath,
                )
            }
            local.isNotEmpty() -> {
                items(local, key = { "change:${it.path}" }) { change ->
                    val diff = change.unifiedDiff.takeIf { change.diffs.isNotEmpty() }
                    ChangedFileCard(
                        name = change.name,
                        directory = change.path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() },
                        status = change.touch.asStatus(),
                        added = change.linesAdded ?: 0,
                        removed = change.linesRemoved ?: 0,
                        patch = diff,
                        expanded = expanded[change.path] ?: openByDefault,
                        onToggle = { expanded[change.path] = !(expanded[change.path] ?: openByDefault) },
                        onOpen = if (diff != null || change.contentAfter != null) ({ actions.openChange(change) }) else null,
                        modifier = Modifier.padding(horizontal = CardGutter).testTag("file-change"),
                    )
                }
                item(key = "branch-note") { BranchDiffNote(state) }
            }
            else -> item(key = "empty") { ChangesEmpty(state, actions) }
        }
    }
}

/** Where the files come from, as the desktop's branch row says it: "cursor/theme-toggle → main", and from what. */
private fun changesSource(state: PanelState): String? {
    val pr = state.pullRequest.valueOrNull
    if (pr != null && pr.files.isNotEmpty()) {
        return listOfNotNull("Pull request #${pr.details.number}", branches(pr.details.headRef, pr.details.baseRef)).joinToString(" · ")
    }
    val diff = state.diff.valueOrNull
    if (state.branchDiffFiles.isNotEmpty()) return listOfNotNull("Branch", branches(diff?.branchName, diff?.baseBranch)).joinToString(" · ")
    return if (state.content.changes.isNotEmpty()) "Edits in this chat" else null
}

private fun branches(head: String?, base: String?): String? = if (head != null && base != null) "$head → $base" else head

@Composable
private fun ChangesEmpty(state: PanelState, actions: PanelActions) {
    val pr = state.pullRequest
    val branch = state.diff
    when {
        state.hasPullRequest && (pr is RemoteLoad.Idle || pr is RemoteLoad.Loading) -> LoadingRow("Reading the pull request's files…")
        state.hasPullRequest && pr is RemoteLoad.Failed -> FailedRow(pr.message, onRetry = if (pr.retryable) ({ actions.loadPullRequest(force = true) }) else null, secondaryLabel = "Open in browser", onSecondary = { state.prUrl?.let(actions::openUrl) })
        state.hasPullRequest && pr is RemoteLoad.Unsupported -> UnsupportedRow(pr.reason, pr.url, actions::openUrl)
        branch is RemoteLoad.Loading -> LoadingRow("Reading the branch's diff…")
        branch is RemoteLoad.Failed -> FailedRow(branch.message, onRetry = if (branch.retryable) ({ actions.loadDiff(force = true) }) else null)
        else -> EmptyState(CursorIcons.Code, "No changes yet", null)
    }
}

/** The desktop's `pr-stats-header`: "N Files Changed", the line counts, then the bar's own controls. */
@Composable
private fun StatsHeader(
    count: Int,
    added: Int,
    removed: Int,
    source: String?,
    allOpen: Boolean,
    onToggleAll: (() -> Unit)?,
    onRefresh: () -> Unit,
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Column(Modifier.fillMaxWidth().padding(start = PanelGutter, end = 8.dp, top = 10.dp).testTag("changes-stats")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$count ${if (count == 1) "File" else "Files"} Changed",
                    style = type.baseMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.width(8.dp))
                LineCounts(added, removed)
            }
            if (onToggleAll != null) {
                FlatIconButton(
                    if (allOpen) CursorIcons.Collapse else CursorIcons.Expand,
                    if (allOpen) "Collapse all" else "Expand all",
                    onClick = onToggleAll,
                    size = 30.dp,
                    iconSize = 14.dp,
                    tint = colors.iconTertiary,
                    modifier = Modifier.testTag("changes-toggle-all"),
                )
            }
            FlatIconButton(CursorIcons.Refresh, "Refresh", onClick = onRefresh, size = 30.dp, iconSize = 14.dp, tint = colors.iconTertiary)
        }
        if (source != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(CursorIcons.GitBranch, null, tint = colors.iconQuaternary, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(5.dp))
                Text(source, style = type.small, color = colors.textQuaternary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * One changed file as the desktop's diff list draws it: a card whose header is the chevron, the status letter in the
 * git colour, the name over its folder, and the counts; tapped, it unfolds onto the patch with springs, its old and
 * new line numbers in the gutter. [onOpen] opens the whole file as a tab.
 */
@Composable
internal fun ChangedFileCard(
    name: String,
    directory: String?,
    status: ChangedFileStatus,
    added: Int,
    removed: Int,
    patch: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    previousPath: String? = null,
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val shape = CursorTheme.shapes.xl
    val turn by animateFloatAsState(if (expanded && patch != null) 0f else -90f, Motion.snappy(), label = "chevron")
    val interaction = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth().cursorSurface(colors.fillFaint, colors.strokeSubtle, shape)) {
        Row(
            Modifier
                .fillMaxWidth()
                .selectable(selected = expanded, interactionSource = interaction, indication = null, enabled = patch != null, role = Role.Button, onClick = onToggle)
                .pressBounce(interaction, Motion.PRESS_ROW)
                .heightIn(min = 44.dp)
                .padding(start = 8.dp, end = 4.dp)
                .testTag("changed-file-header"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(CursorIcons.ChevronDown, null, tint = if (patch != null) colors.iconTertiary else colors.iconQuaternary.copy(alpha = 0.4f), modifier = Modifier.size(14.dp).rotate(turn))
            Spacer(Modifier.width(6.dp))
            StatusLetter(status)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(name, style = type.baseMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val under = previousPath?.let { "from $it" } ?: directory
                if (under != null) Text(under, style = type.small, color = colors.textQuaternary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            LineCounts(added, removed)
            if (onOpen != null) {
                FlatIconButton(PanelIcons.ArrowUpRight, "Open $name", onClick = onOpen, size = 30.dp, iconSize = 13.dp, tint = colors.iconTertiary)
            } else {
                Spacer(Modifier.width(8.dp))
            }
        }
        AnimatedVisibility(
            visible = expanded && patch != null,
            enter = expandVertically(Motion.gentle()) + fadeIn(tween(160)),
            exit = shrinkVertically(Motion.snappy()) + fadeOut(tween(100)),
        ) {
            Column {
                HairlineDivider()
                PatchView(patch.orEmpty(), Modifier.testTag("diff-block"))
            }
        }
        if (patch == null) {
            Text(
                if (status == ChangedFileStatus.Removed) "Removed; nothing to show." else "${status.label}; binary or too large to show here.",
                style = type.small,
                color = colors.textQuaternary,
                modifier = Modifier.padding(start = 36.dp, end = 12.dp, bottom = 10.dp),
            )
        }
    }
}

/** "A", "M", "D", "R" in the git colours, the way the desktop's file tree marks a file. */
@Composable
private fun StatusLetter(status: ChangedFileStatus) {
    val colors = CursorTheme.colors
    val (letter, tint) = when (status) {
        ChangedFileStatus.Added, ChangedFileStatus.Copied -> "A" to colors.gitAdded
        ChangedFileStatus.Removed -> "D" to colors.gitRemoved
        ChangedFileStatus.Renamed -> "R" to colors.blue
        else -> "M" to colors.gitModified
    }
    Box(Modifier.size(18.dp).background(tint.copy(alpha = 0.14f), CursorTheme.shapes.sm), contentAlignment = Alignment.Center) {
        Text(letter, style = CursorTheme.typography.small.copy(fontWeight = FontWeight.SemiBold), color = tint)
    }
}

/** One line of a unified diff with the numbers it has in the old and the new file. */
internal data class PatchLine(val kind: Kind, val text: String, val old: Int?, val new: Int?) {
    enum class Kind { Hunk, Context, Added, Removed, Meta }
}

private val HunkHeader = Regex("""^@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@ ?(.*)$""")

private val FileHeaderPrefixes = listOf("+++", "---", "diff ", "index ")

/** A line of a file's header in a diff, before its first hunk: `diff`, `index`, `---` or `+++`. */
private fun isFileHeader(line: String): Boolean = FileHeaderPrefixes.any(line::startsWith)

/** Reads a unified diff into lines that know their numbers: each hunk header restarts the count. */
internal fun parsePatch(patch: String): List<PatchLine> {
    var old = 0
    var new = 0
    // Until a file's first hunk its header lines (diff, index, ---, +++) are skipped; inside a hunk a line that starts
    // "---" is a removed line that started "--" (front matter, a SQL comment), not a header.
    var inHunk = false
    return patch.replace("\r\n", "\n").lines().filterNot { it.startsWith("\\ No newline") }.mapNotNull { line ->
        val hunk = HunkHeader.find(line)
        if (line.startsWith("diff ")) inHunk = false
        when {
            hunk != null -> {
                inHunk = true
                old = hunk.groupValues[1].toInt()
                new = hunk.groupValues[2].toInt()
                PatchLine(PatchLine.Kind.Hunk, hunk.groupValues[3].trim(), null, null)
            }
            !inHunk && isFileHeader(line) -> null
            line.startsWith("+") -> PatchLine(PatchLine.Kind.Added, line.drop(1), null, new++)
            line.startsWith("-") -> PatchLine(PatchLine.Kind.Removed, line.drop(1), old++, null)
            line.isEmpty() && old == 0 && new == 0 -> null
            else -> PatchLine(PatchLine.Kind.Context, line.removePrefix(" "), old++, new++)
        }
    }.dropLastWhile { it.kind == PatchLine.Kind.Context && it.text.isEmpty() }
}

/**
 * A patch as the desktop's diff view draws one: the old and new line numbers in two narrow gutters, the sign, then
 * the line in monospace on the git colours; a hunk's header is a dim band with the function it is in. The block
 * scrolls sideways as one, so the columns stay lined up, and every band runs the card's full width.
 */
@Composable
internal fun PatchView(patch: String, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val lines = remember(patch) { parsePatch(patch) }
    val digits = remember(lines) { (lines.maxOfOrNull { maxOf(it.old ?: 0, it.new ?: 0) } ?: 0).toString().length.coerceAtLeast(2) }
    val code = type.code
    val gutter = code.copy(color = colors.textQuaternary)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val viewport = maxWidth
        Column(
            Modifier
                .horizontalScroll(rememberScrollState())
                .widthIn(min = viewport)
                .width(IntrinsicSize.Max)
                .padding(vertical = 4.dp),
        ) {
            lines.forEach { line ->
                val (fill, tint, sign) = when (line.kind) {
                    PatchLine.Kind.Added -> Triple(colors.gitAdded.copy(alpha = 0.13f), colors.textPrimary, "+")
                    PatchLine.Kind.Removed -> Triple(colors.gitRemoved.copy(alpha = 0.13f), colors.textPrimary, "-")
                    PatchLine.Kind.Hunk -> Triple(colors.fillFaint, colors.textQuaternary, "")
                    else -> Triple(Color.Transparent, colors.textSecondary, " ")
                }
                val signTint = when (line.kind) {
                    PatchLine.Kind.Added -> colors.gitAdded
                    PatchLine.Kind.Removed -> colors.gitRemoved
                    else -> colors.textQuaternary
                }
                Row(Modifier.fillMaxWidth().background(fill).padding(end = 12.dp)) {
                    if (line.kind == PatchLine.Kind.Hunk) {
                        Text("⋯", style = gutter, softWrap = false, modifier = Modifier.padding(start = 10.dp, end = 10.dp))
                        Text(line.text.ifEmpty { " " }, style = code, color = tint, softWrap = false, maxLines = 1)
                    } else {
                        Text((line.old?.toString() ?: "").padStart(digits), style = gutter, softWrap = false, modifier = Modifier.padding(start = 8.dp))
                        Text((line.new?.toString() ?: "").padStart(digits), style = gutter, softWrap = false, modifier = Modifier.padding(start = 6.dp))
                        Text(sign, style = code, color = signTint, softWrap = false, modifier = Modifier.padding(start = 8.dp, end = 6.dp))
                        Text(line.text.ifEmpty { " " }, style = code, color = tint, softWrap = false)
                    }
                }
            }
        }
    }
}

private fun ChangedFile.directory(): String? = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() && it != path }

private fun TranscriptContent.Touch.asStatus(): ChangedFileStatus = when (this) {
    TranscriptContent.Touch.Created -> ChangedFileStatus.Added
    TranscriptContent.Touch.Deleted -> ChangedFileStatus.Removed
    else -> ChangedFileStatus.Modified
}

/** Which files the reader unfolded, by path, kept across the tab being left and the panel put away. */
@Composable
private fun rememberExpandedFiles(): SnapshotStateMap<String, Boolean> = rememberSaveable(
    saver = listSaver(
        save = { map -> map.entries.flatMap { listOf(it.key, it.value.toString()) } },
        restore = { flat -> mutableStateMapOf<String, Boolean>().apply { flat.chunked(2).forEach { (k, v) -> put(k, v.toBoolean()) } } },
    ),
) { mutableStateMapOf() }

/** A short list opens onto every patch, as the desktop's does; a long one stays folded to its headers. */
private const val OPEN_BY_DEFAULT_FILES = 3

/** Cards sit a little inside the panel's text gutter, so their edges line up with the strip's chips. */
private val CardGutter = 12.dp

// -- Pull request ------------------------------------------------------------------------------------------------------

/** The views of the pull request tab, as the desktop's view toggle names them. */
internal enum class PullRequestPane(val label: String) { Description("Description"), Changes("Changes"), Checks("Checks"), Reviews("Reviews") }

/**
 * The pull request, as the desktop's review pane: its state and number, the title, the branch going into its base and
 * who opened it, the line counts — then Description · Changes · Checks · Reviews, each a view of its own — and the
 * primary button (Merge, Merge when ready, Mark as ready) pinned along the bottom with Open in browser beside it. With
 * none yet, Extended mode's offer to open one.
 */
@Composable
internal fun PullRequestTab(state: PanelState, actions: PanelActions, modifier: Modifier = Modifier) {
    LaunchedEffect(state.agentId, state.prUrl, state.capabilities) { actions.loadPullRequest() }
    val url = state.prUrl
    Column(modifier.fillMaxSize().testTag("pull-request-tab")) {
        if (url == null) {
            Column(Modifier.fillMaxSize().fadingVerticalScroll().testTag(PanelBodyTag)) {
                EmptyState(CursorIcons.GitPullRequest, "No pull request yet", null)
                CreatePullRequestRow(state, actions)
            }
            return@Column
        }
        val pr = state.pullRequest
        if (pr is RemoteLoad.Loaded) {
            PullRequestPaneView(
                pr.value,
                actions,
                canAct = state.capabilities.scmPullRequests && !state.isDemo,
                mergeMethod = state.mergeMethod,
            )
            return@Column
        }
        Column(Modifier.fillMaxSize().fadingVerticalScroll().padding(top = 10.dp).testTag(PanelBodyTag)) {
            when (pr) {
                is RemoteLoad.Unsupported -> UnsupportedRow(pr.reason, pr.url ?: url, actions::openUrl)
                is RemoteLoad.Failed -> FailedRow(
                    pr.message,
                    onRetry = if (pr.retryable) ({ actions.loadPullRequest(force = true) }) else null,
                    secondaryLabel = "Open in browser",
                    onSecondary = { actions.openUrl(url) },
                )
                else -> LoadingRow("Reading the pull request…")
            }
        }
    }
}

@Composable
private fun PullRequestPaneView(view: PullRequestView, actions: PanelActions, canAct: Boolean, mergeMethod: MergeMethod) {
    var paneName by rememberSaveable { mutableStateOf(PullRequestPane.Description.name) }
    val pane = PullRequestPane.valueOf(paneName)
    val expanded = rememberExpandedFiles()
    val openByDefault = view.files.size <= OPEN_BY_DEFAULT_FILES
    Column(Modifier.fillMaxSize().testTag("pull-request")) {
        FadingLazyColumn(Modifier.weight(1f).fillMaxWidth().testTag(PanelBodyTag), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "pr-header") { PullRequestHeader(view) }
            item(key = "pr-panes") {
                ViewToggle(
                    options = PullRequestPane.entries,
                    selected = pane,
                    label = { it.label },
                    badge = { paneBadge(it, view) },
                    onSelect = { paneName = it.name },
                    tag = { "pr-pane-${it.name}" },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            when (pane) {
                PullRequestPane.Description -> item(key = "pr-description") { DescriptionPane(view) }
                PullRequestPane.Changes -> changesPane(view, expanded, openByDefault)
                PullRequestPane.Checks -> checksPane(view, actions)
                PullRequestPane.Reviews -> reviewsPane(view)
            }
            if (view.missing.isNotEmpty()) item(key = "pr-missing") { PanelNote("Could not read the ${view.missing.sorted().joinToString(", ")} from ${view.details.host.label}.") }
        }
        PullRequestFooter(view, actions, canAct, mergeMethod)
    }
}

private fun paneBadge(pane: PullRequestPane, view: PullRequestView): String? = when (pane) {
    PullRequestPane.Description -> null
    PullRequestPane.Changes -> (view.files.size.takeIf { it > 0 } ?: view.details.changedFiles)?.toString()
    PullRequestPane.Checks -> view.checksSummary.takeIf { it.total > 0 }?.let { "${it.passed}/${it.total}" }
    PullRequestPane.Reviews -> (view.reviews.size + view.threads.size).takeIf { it > 0 }?.toString()
}

/** The desktop's `diff-tab-header-area`: state and number, the title, head → base, who and when, the counts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PullRequestHeader(view: PullRequestView) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val details = view.details
    Column(Modifier.fillMaxWidth().padding(start = PanelGutter, end = PanelGutter, top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PullRequestPill(details.state)
            Spacer(Modifier.width(8.dp))
            Text("#${details.number}", style = type.small.copy(fontFeatureSettings = "tnum"), color = colors.textTertiary)
            view.reviewDecision?.let { verdict ->
                Spacer(Modifier.width(6.dp))
                val tint = verdictTint(verdict)
                Pill(verdict.label, tint = tint, fill = tint.copy(alpha = 0.12f))
            }
        }
        Text(details.title, style = PanelType.title(), color = colors.textPrimary, modifier = Modifier.semantics { heading() }.testTag("pr-title"))
        if (details.headRef != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BranchChip(details.headRef, Modifier.weight(1f, fill = false))
                details.baseRef?.let {
                    Icon(CursorIcons.ChevronRight, null, tint = colors.iconQuaternary, modifier = Modifier.size(12.dp))
                    BranchChip(it)
                }
            }
        }
        val opened = details.createdAtMillis?.let { "opened ${TimeFormat.relativeShort(it)}" }
        val who = listOfNotNull(details.author, opened).joinToString(" ").ifEmpty { null }
        val meta = listOfNotNull(who, details.commits?.let { "$it ${if (it == 1) "commit" else "commits"}" })
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = type.small, color = colors.textQuaternary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            LineCounts(details.additions, details.deletions)
        }
        if (details.labels.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { details.labels.forEach { Pill(it) } }
        }
    }
}

@Composable
private fun BranchChip(name: String, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    Row(
        modifier.clip(CursorTheme.shapes.base).background(colors.fillFaint).padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CursorIcons.GitBranch, null, tint = colors.iconTertiary, modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(4.dp))
        Text(name, style = CursorTheme.typography.code, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun verdictTint(verdict: ReviewVerdict): Color = when (verdict) {
    ReviewVerdict.Approved -> CursorTheme.colors.green
    ReviewVerdict.ChangesRequested -> CursorTheme.colors.red
    else -> CursorTheme.colors.textSecondary
}

/** The body as written, whole: in its own view it no longer buries anything under it. */
@Composable
private fun DescriptionPane(view: PullRequestView) {
    val colors = CursorTheme.colors
    val body = view.details.body
    if (body.isBlank()) {
        EmptyState(CursorIcons.FileText, "No description", null)
        return
    }
    MarkdownText(body, style = PanelType.body(), color = colors.textSecondary, modifier = Modifier.padding(horizontal = PanelGutter, vertical = 4.dp).testTag("pr-body"))
}

private fun LazyListScope.changesPane(view: PullRequestView, expanded: SnapshotStateMap<String, Boolean>, openByDefault: Boolean) {
    if (view.files.isEmpty()) {
        item(key = "pr-no-files") { EmptyState(CursorIcons.Code, "No files changed", null) }
        return
    }
    items(view.files, key = { "pr-file:${it.path}" }) { file ->
        ChangedFileCard(
            name = file.name,
            directory = file.directory(),
            status = file.status,
            added = file.additions,
            removed = file.deletions,
            patch = file.patch,
            expanded = expanded[file.path] ?: openByDefault,
            onToggle = { expanded[file.path] = !(expanded[file.path] ?: openByDefault) },
            modifier = Modifier.padding(horizontal = CardGutter, vertical = 4.dp).testTag("changed-file"),
            previousPath = file.previousPath,
        )
    }
}

private fun LazyListScope.checksPane(view: PullRequestView, actions: PanelActions) {
    if (view.checks.isEmpty()) {
        item(key = "pr-no-checks") { EmptyState(CursorIcons.Check, "No checks", null) }
        return
    }
    item(key = "pr-checks-summary") { ChecksSummaryBar(view) }
    items(view.checks, key = { "check:${it.name}:${it.source}" }) { check -> CheckRow(check, onOpen = check.detailsUrl?.let { url -> { actions.openUrl(url) } }) }
}

/** "1 of 3 checks running" over a bar in the checks' colours: passed, running, failed, in proportion. */
@Composable
private fun ChecksSummaryBar(view: PullRequestView) {
    val colors = CursorTheme.colors
    val summary = view.checksSummary
    val tint = when {
        summary.failed > 0 -> colors.red
        summary.pending > 0 -> colors.orange
        else -> colors.green
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = PanelGutter, vertical = 6.dp).testTag("checks-summary")) {
        Text(summary.label, style = CursorTheme.typography.baseMedium, color = tint)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(colors.fillFaint), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(summary.passed to colors.green, summary.pending to colors.orange, summary.failed to colors.red).forEach { (n, c) ->
                if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxSize().background(c))
            }
            val rest = summary.total - summary.passed - summary.pending - summary.failed
            if (rest > 0) Box(Modifier.weight(rest.toFloat()).fillMaxSize().background(colors.iconQuaternary))
        }
    }
}

private fun LazyListScope.reviewsPane(view: PullRequestView) {
    if (view.reviews.isEmpty() && view.threads.isEmpty()) {
        item(key = "pr-no-reviews") { EmptyState(CursorIcons.Eye, "No reviews yet", null) }
        return
    }
    items(view.reviews, key = { "review:${it.id}" }) { review ->
        val colors = CursorTheme.colors
        val tint = when (review.verdict) {
            ReviewVerdict.Approved -> colors.green
            ReviewVerdict.ChangesRequested -> colors.red
            else -> colors.iconTertiary
        }
        PanelRow(
            title = listOfNotNull(review.author, review.verdict.label.lowercase()).joinToString(" "),
            icon = if (review.verdict == ReviewVerdict.Approved) CursorIcons.Check else CursorIcons.Eye,
            iconTint = tint,
            subtitle = review.body.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() },
            trailing = review.submittedAtMillis?.let { at -> { Text(TimeFormat.relativeShort(at), style = CursorTheme.typography.small, color = colors.textQuaternary) } },
        )
    }
    if (view.threads.isNotEmpty()) item(key = "threads-caption") { PanelCaption("Review threads · ${view.threads.size}") }
    items(view.threads.withIndex().toList(), key = { "thread:${it.index}" }) { (_, thread) ->
        val colors = CursorTheme.colors
        val type = CursorTheme.typography
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = CardGutter, vertical = 4.dp)
                .cursorSurface(colors.fillFaint, colors.strokeSubtle, CursorTheme.shapes.xl)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val where = listOfNotNull(thread.name, thread.line?.let { "L$it" }).joinToString(":")
            if (where.isNotEmpty()) Text(where, style = type.code, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            thread.comments.forEach { comment ->
                Column {
                    Text(listOfNotNull(comment.author, comment.createdAtMillis?.let(TimeFormat::relativeShort)).joinToString(" · "), style = type.small, color = colors.textQuaternary)
                    MarkdownText(comment.body, style = type.base, color = colors.textSecondary)
                }
            }
        }
    }
}

/** The pinned bar: the primary button across, Open in browser and Refresh beside it. */
@Composable
private fun PullRequestFooter(view: PullRequestView, actions: PanelActions, canAct: Boolean, mergeMethod: MergeMethod) {
    val colors = CursorTheme.colors
    val details = view.details
    val action = PullRequestAction.of(details.state, details.mergeableState, checksPending = view.checksSummary.pending > 0).takeIf { canAct }
    Column(Modifier.fillMaxWidth()) {
        HairlineDivider()
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (action != null) {
                PullRequestPrimaryButton(
                    action,
                    details.host,
                    mergeMethod,
                    actions,
                    height = 36.dp,
                    modifier = Modifier.weight(1f),
                    fill = true,
                )
                Spacer(Modifier.width(6.dp))
                FlatIconButton(CursorIcons.ExternalLink, "Open in browser", onClick = { actions.openUrl(details.url) }, size = 36.dp, iconSize = 15.dp, tint = colors.iconSecondary)
            } else {
                CursorButton("Open on ${details.host.label}", { actions.openUrl(details.url) }, icon = CursorIcons.ExternalLink, height = 36.dp, modifier = Modifier.weight(1f))
            }
            FlatIconButton(CursorIcons.Refresh, "Refresh", onClick = { actions.loadPullRequest(force = true) }, size = 36.dp, iconSize = 15.dp, tint = colors.iconSecondary)
        }
    }
}

/**
 * The pull request's primary button. On GitHub a merge says its method ("Squash & merge"), and the chevron beside it
 * opens the methods, as the desktop's split button does; the pick is kept for every chat. Merge when ready keeps its
 * own words and merges by the method picked once the checks pass. With [fill] the button takes the row's width (the
 * PR tab's foot) rather than its own.
 */
@Composable
internal fun PullRequestPrimaryButton(
    action: PullRequestAction,
    host: ScmHost,
    method: MergeMethod,
    actions: PanelActions,
    height: Dp,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val picksMethod = action.merges && host == ScmHost.GitHub
    val label = if (picksMethod && action == PullRequestAction.Merge) method.label else action.label
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CursorButton(
            label,
            { actions.pullRequestAction(action) },
            primary = true,
            icon = CursorIcons.GitPullRequest,
            height = height,
            modifier = (if (fill) Modifier.weight(1f) else Modifier).testTag("pull-request-action"),
        )
        if (picksMethod) {
            var open by remember { mutableStateOf(false) }
            Box {
                FlatIconButton(
                    CursorIcons.ChevronDown,
                    "Merge method",
                    onClick = { open = true },
                    size = height,
                    iconSize = 15.dp,
                    modifier = Modifier.testTag("pull-request-merge-method"),
                )
                CursorMenu(expanded = open, onDismissRequest = { open = false }) {
                    MergeMethod.entries.forEach { option ->
                        CursorMenuItem(
                            if (action == PullRequestAction.MergeWhenReady) option.autoLabel else option.label,
                            icon = null,
                            trailing = if (option == method) {
                                {
                                    Icon(
                                        CursorIcons.Check,
                                        null,
                                        tint = CursorTheme.colors.iconSecondary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.testTag("merge-method-${option.wire}"),
                        ) {
                            open = false
                            actions.setMergeMethod(option)
                        }
                    }
                }
            }
        }
    }
}

// -- Files -------------------------------------------------------------------------------------------------------------

/** Touched · Repository · Workspace along the top, the one picked under it. */
@Composable
internal fun FilesTabContent(state: PanelState, actions: PanelActions, modifier: Modifier = Modifier) {
    val tabs = filesTabs(state.capabilities, state)
    var chosen by rememberSaveable { mutableStateOf<FilesTab?>(null) }
    val tab = chosen?.takeIf { it in tabs } ?: tabs.firstOrNull()
    Column(modifier.fillMaxSize()) {
        if (tabs.size > 1 && tab != null) {
            ViewToggle(
                options = tabs,
                selected = tab,
                label = { it.label },
                badge = { if (it == FilesTab.Touched) state.content.touched.size.takeIf { n -> n > 0 }?.toString() else null },
                onSelect = { chosen = it },
                tag = { "files-tab-${it.label}" },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().fadingVerticalScroll().padding(top = if (tabs.size > 1) 0.dp else 8.dp, bottom = 16.dp).testTag(PanelBodyTag)) {
            when (tab) {
                FilesTab.Touched -> TouchedFiles(state, actions)
                FilesTab.Repository -> RepositoryBrowser(state, actions)
                FilesTab.Workspace -> WorkspaceBrowser(state, actions)
                null -> EmptyState(CursorIcons.Folder, "No files yet", null)
            }
        }
    }
}

// -- Shared ------------------------------------------------------------------------------------------------------------

/**
 * The desktop's view toggle: ghost buttons in a row, the picked one on a soft fill that eases across, each with its
 * count. Scrolls sideways on a narrow panel rather than squeezing a label.
 */
@Composable
internal fun <T> ViewToggle(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    badge: (T) -> String? = { null },
    tag: (T) -> String = { "view-${label(it)}" },
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            val fill by animateColorAsState(if (isSelected) colors.fillSoft else colors.fillSoft.copy(alpha = 0f), Motion.snappy(), label = "view-fill")
            val interaction = remember { MutableInteractionSource() }
            Row(
                Modifier
                    .pressBounce(interaction, Motion.PRESS_BUTTON)
                    .height(30.dp)
                    .clip(CursorTheme.shapes.full)
                    .background(fill)
                    .selectable(selected = isSelected, interactionSource = interaction, indication = null, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 12.dp)
                    .testTag(tag(option)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label(option), style = type.base, color = if (isSelected) colors.textPrimary else colors.textTertiary, maxLines = 1)
                badge(option)?.let {
                    Spacer(Modifier.width(5.dp))
                    Text(it, style = type.small.copy(fontFeatureSettings = "tnum"), color = if (isSelected) colors.textTertiary else colors.textQuaternary, maxLines = 1)
                }
            }
        }
    }
}

/** A tab with nothing to show yet: its glyph in a soft disc, what is missing, and where it will come from. */
@Composable
internal fun EmptyState(icon: ImageVector, title: String, detail: String?, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).background(colors.fillFaint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = colors.iconTertiary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = type.baseMedium, color = colors.textSecondary)
        if (detail != null) {
            Spacer(Modifier.height(4.dp))
            Text(detail, style = type.small, color = colors.textQuaternary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

/** The pull request's colour, for the strip's glyph. */
@Composable
internal fun pullRequestGlyphTint(state: PanelState): Color =
    pullRequestTint(state.pullRequest.valueOrNull?.details?.state)
