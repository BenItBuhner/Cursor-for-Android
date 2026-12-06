package com.cursorforandroid.ui.projects

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cursorforandroid.domain.AccountModel
import com.cursorforandroid.domain.Brand
import com.cursorforandroid.domain.ModelChoice
import com.cursorforandroid.domain.ProjectAppearance
import com.cursorforandroid.domain.Repository
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.CursorSheet
import com.cursorforandroid.ui.components.FlatIconButton
import com.cursorforandroid.ui.components.SheetHeader
import com.cursorforandroid.ui.components.SpinnerRing
import com.cursorforandroid.ui.components.StylusTextInput
import com.cursorforandroid.ui.components.cursorSurface
import com.cursorforandroid.ui.components.fadingVerticalScroll
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.components.stylusWriting
import com.cursorforandroid.ui.icons.ProjectIcons
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.Motion
import com.cursorforandroid.ui.theme.ProjectPalette
import kotlinx.coroutines.delay

/** The words of the New Project page, as Grok Build's desktop has them, for the page and its tests to agree on. */
object NewProjectCopy {
    val HEADING: String get() = "New AI Teammates inside ${Brand.name}"
    const val INTRO = "Projects help you deliver on bigger goals. They simplify tackling many tasks at once and move your work " +
        "forward. You set priorities and make decisions instead of babysitting agents."
    const val NEW_PROJECT = "New Project"
    const val NAME_PLACEHOLDER = "New Project"
    const val STARTING_REPOSITORY = "Starting repository"
    const val MODEL = "Model"
    const val CREATE = "Create Project"
    const val EDIT_ICON = "Edit project icon"
    const val ICON_SHEET = "Project icon"

    /** The desktop's pitch rows for one person (its team rows need teammates, which this app has no way to invite). */
    val PITCH: List<Pair<ImageVector, String>> get() = listOf(
        CursorIcons.Sparkle to "Talk to one orchestrator instead of juggling many chats",
        CursorIcons.Target to "Each Project learns from you and gets smarter over time",
        CursorIcons.Layers to "See your tasks, agents, and PRs organized in one place",
    )
}

/** Test tags of the page. */
object NewProjectTags {
    const val PAGE = "new-project-page"
    const val INTRO = "new-project-intro"
    const val FORM = "new-project-form"
    const val ICON_BUTTON = "new-project-icon"
    const val START = "new-project-start"
}

/**
 * A new Project the way Grok Build's desktop makes one: a page of its own, not a form in a sheet. The first time,
 * the page opens on the pitch — what a Project is, three rows on what it does for you, a small orchestrator story
 * playing out, and "New Project". Then the form: the Project's icon beside its name typed large, the repository it
 * starts on, the model its orchestrator runs on, and "Create Project". The icon and colour are a tap on the icon
 * away rather than a step of their own.
 */
@Composable
internal fun NewProjectPage(
    showIntro: Boolean,
    onIntroSeen: () -> Unit,
    initialName: String,
    initialAppearance: ProjectAppearance?,
    repositories: List<Repository>,
    repositoriesLoading: Boolean,
    busy: Boolean,
    error: String?,
    onRefreshRepositories: () -> Unit,
    onConfirm: (ProjectEditorResult) -> Unit,
    onDismiss: () -> Unit,
    model: ModelChoice?,
    modelsLoading: Boolean,
    modelsUnavailable: Boolean,
    onOpenModels: () -> Unit,
) {
    val colors = CursorTheme.colors
    var intro by rememberSaveable { mutableStateOf(showIntro) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The page rises a little into place and settles, rather than appearing whole.
        val rise = remember { Animatable(1f) }
        LaunchedEffect(Unit) { rise.animateTo(0f, Motion.gentle()) }
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .graphicsLayer {
                    translationY = rise.value * 24.dp.toPx()
                    alpha = 1f - rise.value.coerceIn(0f, 1f)
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag(NewProjectTags.PAGE),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FlatIconButton(CursorIcons.Close, "Close", onClick = onDismiss)
                }
                AnimatedContent(
                    targetState = intro,
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(Motion.gentle()) { it / 12 }) togetherWith fadeOut(tween(120))
                    },
                    modifier = Modifier.weight(1f),
                    label = "new-project",
                ) { showingIntro ->
                    if (showingIntro) {
                        NewProjectIntro(onStart = { onIntroSeen(); intro = false })
                    } else {
                        NewProjectForm(
                            initialName = initialName,
                            initialAppearance = initialAppearance,
                            repositories = repositories,
                            repositoriesLoading = repositoriesLoading,
                            busy = busy,
                            error = error,
                            onRefreshRepositories = onRefreshRepositories,
                            onConfirm = onConfirm,
                            model = model,
                            modelsLoading = modelsLoading,
                            modelsUnavailable = modelsUnavailable,
                            onOpenModels = onOpenModels,
                        )
                    }
                }
            }
        }
    }
}

/** The pitch: heading, the paragraph, the three rows, the story, and the way on. */
@Composable
private fun NewProjectIntro(onStart: () -> Unit) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Column(
        Modifier.fillMaxSize().fadingVerticalScroll(rememberScrollState(), surface = colors.canvas).padding(horizontal = PageGutter).testTag(NewProjectTags.INTRO),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = ColumnWidth).fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)) {
            OrchestratorStory(Modifier.fillMaxWidth())
            Spacer(Modifier.height(28.dp))
            Text(NewProjectCopy.HEADING, style = HeadingStyle, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            Text(NewProjectCopy.INTRO, style = type.message, color = colors.textSecondary)
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NewProjectCopy.PITCH.forEach { (icon, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(24.dp).background(colors.accent.copy(alpha = 0.14f), RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                            Icon(icon, null, tint = colors.accent, modifier = Modifier.size(12.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(text, style = type.message, color = colors.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            PrimaryAction(NewProjectCopy.NEW_PROJECT, icon = CursorIcons.Plus, onClick = onStart, modifier = Modifier.testTag(NewProjectTags.START))
        }
    }
}

/**
 * The desktop pitch's story, told small: a request to the orchestrator types itself into a composer, the
 * orchestrator answers, and its agents pop onto the board one after another. Played once; at rest it is the end of
 * the story, so a still picture of the page shows the whole of it.
 */
@Composable
private fun OrchestratorStory(modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val prompt = "Migrate our auth to the new session service"
    val reply = "I'm delegating the work to three parallel agents."
    val agents = listOf("Mobile", "Logging", "Backfill")
    var typed by remember { mutableStateOf(prompt.length) }
    var replied by remember { mutableStateOf(true) }
    var shown by remember { mutableStateOf(agents.size) }
    LaunchedEffect(Unit) {
        typed = 0; replied = false; shown = 0
        delay(StoryStartMs)
        while (typed < prompt.length) { typed++; delay(StoryTypeMs) }
        delay(StoryBeatMs)
        replied = true
        delay(StoryBeatMs)
        while (shown < agents.size) { shown++; delay(StoryBeatMs) }
    }
    Column(
        modifier
            .cursorSurface(colors.elevated, colors.strokeSubtle, CursorTheme.shapes.xxl)
            .padding(14.dp)
            .semantics { contentDescription = "$prompt. $reply" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(CursorIcons.Cube, null, tint = colors.iconSecondary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text("Orchestrator", style = type.small, color = colors.textTertiary)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Text(
                prompt.take(typed).ifEmpty { " " },
                style = type.base,
                color = colors.textPrimary,
                modifier = Modifier.widthIn(max = 260.dp).background(colors.fillFaint, CursorTheme.shapes.xl).padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        PopIn(visible = replied) { Text(reply, style = type.base, color = colors.textSecondary) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            agents.forEachIndexed { index, name ->
                PopIn(visible = index < shown) {
                    Row(
                        Modifier.cursorSurface(colors.fillFaint, colors.strokeSubtle, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(6.dp).background(colors.green, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text(name, style = type.small, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

/** Pops [content] in with a bounce once [visible]; until then it holds its place, unseen. */
@Composable
private fun PopIn(visible: Boolean, content: @Composable () -> Unit) {
    val scale = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible) { scale.animateTo(if (visible) 1f else 0f, if (visible) Motion.bouncy() else tween(0)) }
    Box(
        Modifier.graphicsLayer {
            val s = scale.value
            scaleX = 0.6f + 0.4f * s
            scaleY = 0.6f + 0.4f * s
            alpha = s.coerceIn(0f, 1f)
        },
    ) { content() }
}

/** The form: icon and name, the starting repository, the model, Create Project. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewProjectForm(
    initialName: String,
    initialAppearance: ProjectAppearance?,
    repositories: List<Repository>,
    repositoriesLoading: Boolean,
    busy: Boolean,
    error: String?,
    onRefreshRepositories: () -> Unit,
    onConfirm: (ProjectEditorResult) -> Unit,
    model: ModelChoice?,
    modelsLoading: Boolean,
    modelsUnavailable: Boolean,
    onOpenModels: () -> Unit,
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val startIcon = ProjectIcons.canonical(initialAppearance?.icon) ?: initialAppearance?.icon ?: ProjectIcons.DEFAULT_ICON
    val startColor = initialAppearance?.colorId?.takeIf(ProjectPalette::isKnown) ?: ProjectPalette.DEFAULT_ID
    var name by rememberSaveable { mutableStateOf(initialName) }
    var icon by rememberSaveable { mutableStateOf(startIcon) }
    var colorId by rememberSaveable { mutableStateOf(startColor) }
    var repos by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var pickingRepos by rememberSaveable { mutableStateOf(false) }
    var lookOpen by rememberSaveable { mutableStateOf(false) }
    var browsingIcons by rememberSaveable { mutableStateOf(false) }
    val look = ProjectAppearance(icon, colorId)
    val trimmed = name.trim()
    val ready = trimmed.isNotEmpty() && trimmed != NewProjectCopy.NAME_PLACEHOLDER && repos.isNotEmpty()
    val tone = colors.projectTone(colorId)
    Column(Modifier.fillMaxSize().testTag(NewProjectTags.FORM), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .fadingVerticalScroll(rememberScrollState(), surface = colors.canvas)
                .padding(horizontal = PageGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = ColumnWidth).fillMaxWidth().padding(top = 12.dp, bottom = 24.dp)) {
                // The icon beside the name, as one line, the way the sidebar will show the Project.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .cursorSurface(tone.copy(alpha = 0.14f), colors.strokeSubtle, RoundedCornerShape(14.dp))
                            .pressable({ lookOpen = true }, RoundedCornerShape(14.dp), pressScale = Motion.PRESS_ICON)
                            .semantics { contentDescription = "${NewProjectCopy.EDIT_ICON}: ${ProjectIcons.label(look.icon)} icon in ${ProjectPalette.label(look.colorId)}" }
                            .testTag(NewProjectTags.ICON_BUTTON),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(CursorIcons.project(icon), null, tint = tone, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    LargeNameField(name, onValueChange = { name = it.take(MAX_NAME) }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(28.dp))
                FieldLabel(NewProjectCopy.STARTING_REPOSITORY, status = if (repos.size > 1) "${repos.size} selected" else null)
                FormField(Modifier.testTag("project-repos")) {
                    repos.forEach { url -> RepositoryLine(Repository(url), confirmed = true) }
                    CardRow(
                        if (repos.isEmpty()) CursorIcons.Repo else CursorIcons.Pencil,
                        if (repos.isEmpty()) "Choose repositories" else "Change repositories",
                        null,
                        onClick = { pickingRepos = true },
                        chevron = true,
                    )
                }
                Spacer(Modifier.height(20.dp))
                FieldLabel(NewProjectCopy.MODEL)
                FormField {
                    val label = when {
                        model != null -> model.label
                        modelsLoading -> "Loading models…"
                        else -> AccountModel.AUTO_LABEL
                    }
                    val variant = model?.variant?.takeIf { !it.isDefault && model.model.variants.size > 1 }?.displayName
                    val detail = when {
                        variant != null -> variant
                        modelsUnavailable && model == null -> "Couldn't load the model list"
                        model?.model?.isAuto != false -> "${Brand.name} picks the model for each task"
                        else -> null
                    }
                    CardRow(CursorIcons.Sparkle, label, detail, onClick = onOpenModels, chevron = true, modifier = Modifier.testTag("project-model"))
                }
                error?.let {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth().background(colors.red.copy(alpha = 0.1f), CursorTheme.shapes.xl).padding(12.dp).testTag("project-editor-error"),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(CursorIcons.Warning, null, tint = colors.red, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${Brand.name} didn't create the Project", style = type.baseMedium, color = colors.textPrimary)
                            Text(it, style = type.small, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
        Box(Modifier.widthIn(max = ColumnWidth + PageGutter * 2).fillMaxWidth().padding(horizontal = PageGutter).padding(top = 8.dp, bottom = 16.dp)) {
            PrimaryAction(
                NewProjectCopy.CREATE,
                enabled = ready && !busy,
                busy = busy,
                onClick = { onConfirm(ProjectEditorResult(name, look, repos, model)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (pickingRepos) {
        RepositoryPickerSheet(
            repositories = repositories,
            chosen = repos,
            loading = repositoriesLoading,
            onRefresh = onRefreshRepositories,
            onConfirm = { repos = ArrayList(it) },
            onDismiss = { pickingRepos = false },
        )
    }
    if (lookOpen) {
        CursorSheet(onDismiss = { lookOpen = false }) {
            SheetHeader(NewProjectCopy.ICON_SHEET)
            Column(Modifier.fillMaxWidth().fadingVerticalScroll().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                ProjectRowPreview(name = trimmed, look = look, repo = repos.firstOrNull()?.let { Repository(it).shortName })
                Spacer(Modifier.height(14.dp))
                CardLabel("Color")
                ColourSwatches(colorId = colorId, onPick = { colorId = it })
                Spacer(Modifier.height(14.dp))
                CardLabel("Icon")
                IconSuggestions(selected = icon, tone = tone, onPick = { icon = it })
                Spacer(Modifier.height(4.dp))
                CardRow(CursorIcons.Search, "Search all ${ProjectIcons.ids.size} icons", null, onClick = { browsingIcons = true }, chevron = true, modifier = Modifier.testTag("browse-icons"))
            }
        }
    }
    if (browsingIcons) {
        IconCatalogSheet(selected = icon, tone = tone, onPick = { icon = it }, onDismiss = { browsingIcons = false })
    }
}

/** The name, typed large on the page itself, as the desktop's form has it; it takes the keyboard as the form opens. */
@Composable
private fun LargeNameField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(modifier.stylusWriting(), contentAlignment = Alignment.CenterStart) {
        StylusTextInput {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                maxLines = 2,
                interactionSource = remember { MutableInteractionSource() },
                textStyle = HeadingStyle.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.textPrimary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                // Done puts the keyboard away and lets the name go, so the rest of the form is in view.
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Project name" }.testTag("project-name"),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(NewProjectCopy.NAME_PLACEHOLDER, style = HeadingStyle, color = colors.textQuaternary)
                        }
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String, status: String? = null) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Row(Modifier.fillMaxWidth().padding(start = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = type.title.copy(fontWeight = FontWeight.Normal), color = colors.textSecondary, modifier = Modifier.weight(1f))
        if (status != null) Text(status, style = type.small, color = colors.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A field of the form: the composer's surface and stroke, its rows inset within it. */
@Composable
private fun FormField(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().cursorSurface(CursorTheme.colors.elevated, CursorTheme.colors.strokeSubtle, CursorTheme.shapes.xl).padding(4.dp)) { content() }
}

/** The page's one big button: the accent fill, a little taller than the others, springing under the finger. */
@Composable
private fun PrimaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, busy: Boolean = false) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val shape = CursorTheme.shapes.xl
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (enabled || busy) colors.accent else colors.accent.copy(alpha = 0.35f), shape)
            .pressable(onClick, shape, enabled = enabled, pressScale = Motion.PRESS_BUTTON)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) {
            SpinnerRing(color = colors.onAccent, size = 14.dp)
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, null, tint = colors.onAccent, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = type.title, color = if (enabled || busy) colors.onAccent else colors.onAccent.copy(alpha = 0.7f), maxLines = 1)
    }
}

private val PageGutter = 20.dp
private val ColumnWidth = 480.dp
private val HeadingStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.3).sp)
private const val StoryStartMs = 350L
private const val StoryTypeMs = 28L
private const val StoryBeatMs = 260L
