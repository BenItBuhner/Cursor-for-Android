package com.cursorforandroid.ui.projects

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cursorforandroid.domain.AccountModel
import com.cursorforandroid.domain.Brand
import com.cursorforandroid.domain.ModelChoice
import com.cursorforandroid.domain.ProjectAppearance
import com.cursorforandroid.domain.Repository
import com.cursorforandroid.ui.components.fadingVerticalScroll
import com.cursorforandroid.ui.components.CursorButton
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.components.FlatIconButton
import com.cursorforandroid.ui.components.SpinnerRing
import com.cursorforandroid.ui.components.StylusTextInput
import com.cursorforandroid.ui.components.cursorSurface
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.components.stylusWriting
import com.cursorforandroid.ui.icons.ProjectIcons
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.Motion
import com.cursorforandroid.ui.theme.ProjectPalette

/** The words of the New Project dialog, as Grok Build's desktop has them, for the dialog and its tests to agree on. */
object NewProjectCopy {
    const val TITLE = "Create Project"
    const val NAME_PLACEHOLDER = "New Project"
    const val WORKSPACE = "Workspace"
    const val MODEL = "Model"
    const val CREATE = "Create Project"
    const val CREATING = "Creating…"
    const val CHOOSE_REPOSITORIES = "Choose repositories"
    const val EDIT_ICON = "Edit project icon"
    const val MODELS_FAILED = "Couldn't load models."
    const val RETRY = "Retry"
}

/** Test tags of the icon and colour dropdown. */
object IconColorTags {
    const val PANEL = "icon-color-panel"
    const val SEARCH = "icon-color-search"
    const val GRID = "icon-color-grid"
}

/** Test tags of the dialog. */
object NewProjectTags {
    const val DIALOG = "new-project-dialog"
    const val ICON_BUTTON = "new-project-icon"
    const val RETRY_MODELS = "new-project-retry-models"
    const val CREATE = "new-project-create"
    /** The screen around the card, where a tap off it lands. */
    const val SCRIM = "new-project-scrim"
}

/**
 * A new Project the way Grok Build's desktop makes one (`create-project-dialog.react.js`): a modal titled "Create
 * Project" with its close button; the Project's icon beside its name; a "Workspace" row and a "Model" row, each a
 * label on the left and its picker on the right; and "Create Project" at the foot. Nothing else: no pitch, no
 * captions under the fields. The icon and colour drop down from the icon, as the desktop's do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewProjectDialog(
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
    onRetryModels: () -> Unit = {},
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
    val look = ProjectAppearance(icon, colorId)
    val trimmed = name.trim()
    val ready = trimmed.isNotEmpty() && repos.isNotEmpty()
    val tone = colors.projectTone(colorId)
    // Something typed or picked, which a stray tap off the card must not throw away: only Close or back does then.
    val touched = name != initialName || repos.isNotEmpty() || icon != startIcon || colorId != startColor
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !busy,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // The dialog's window is the screen and the card sits at its centre, so the icon's dropdown has the room below
        // it that a menu has anywhere else. A tap off the card puts the keyboard away when it is up, and closes the
        // dialog only while nothing has been entered; the card rides above the keyboard and scrolls when it is short.
        var card by remember { mutableStateOf(Rect.Zero) }
        Box(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .testTag(NewProjectTags.SCRIM)
                .pointerInput(busy, touched, keyboardUp) {
                    detectTapGestures {
                        if (busy || card.contains(it)) return@detectTapGestures
                        when {
                            keyboardUp -> { focus.clearFocus(); keyboard?.hide() }
                            !touched -> onDismiss()
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = DialogMaxWidth)
                    .fillMaxWidth()
                    .onGloballyPositioned { card = it.boundsInRoot() }
                    .cursorSurface(colors.elevated, colors.strokeSubtle, DialogShape)
                    .fadingVerticalScroll(rememberScrollState())
                    .testTag(NewProjectTags.DIALOG),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = Gutter, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(NewProjectCopy.TITLE, style = type.title, color = colors.textPrimary, modifier = Modifier.weight(1f))
                    FlatIconButton(CursorIcons.Close, "Close", onClick = onDismiss, enabled = !busy)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter).padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Box(
                            Modifier
                                .size(40.dp)
                                .cursorSurface(tone.copy(alpha = 0.14f), colors.strokeSubtle, IconShape)
                                .pressable({ lookOpen = true }, IconShape, pressScale = Motion.PRESS_ICON)
                                .semantics { contentDescription = "${NewProjectCopy.EDIT_ICON}: ${ProjectIcons.label(look.icon)} icon in ${ProjectPalette.label(look.colorId)}" }
                                .testTag(NewProjectTags.ICON_BUTTON),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(CursorIcons.project(icon), null, tint = tone, modifier = Modifier.size(18.dp))
                        }
                        IconColorDropdown(
                            expanded = lookOpen,
                            icon = icon,
                            colorId = colorId,
                            onIcon = { icon = it },
                            onColor = { colorId = it },
                            onDismiss = { lookOpen = false },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ProjectNameField(name, onValueChange = { name = it.take(MAX_NAME) }, modifier = Modifier.weight(1f))
                }
                SettingRow(NewProjectCopy.WORKSPACE) {
                    val label = when (repos.size) {
                        0 -> NewProjectCopy.CHOOSE_REPOSITORIES
                        else -> repos.joinToString(", ") { Repository(it).shortName }
                    }
                    Trigger(label, placeholder = repos.isEmpty(), onClick = { pickingRepos = true }, modifier = Modifier.testTag("project-repos"))
                }
                SettingRow(NewProjectCopy.MODEL) {
                    val label = when {
                        model != null -> listOfNotNull(model.label, model.variant?.takeIf { !it.isDefault && model.model.variants.size > 1 }?.displayName).joinToString(" · ")
                        modelsLoading -> "Loading models…"
                        else -> AccountModel.AUTO_LABEL
                    }
                    Trigger(label, placeholder = false, onClick = onOpenModels, modifier = Modifier.testTag("project-model"))
                }
                if (modelsUnavailable && model == null) {
                    Row(Modifier.fillMaxWidth().padding(start = Gutter, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            NewProjectCopy.MODELS_FAILED,
                            style = type.small,
                            color = colors.red,
                            modifier = Modifier.weight(1f),
                        )
                        CursorButton(
                            NewProjectCopy.RETRY,
                            onClick = onRetryModels,
                            modifier = Modifier.testTag(NewProjectTags.RETRY_MODELS),
                        )
                    }
                }
                error?.let {
                    Text(
                        "${Brand.name} didn't create the Project: $it",
                        style = type.small,
                        color = colors.red,
                        modifier = Modifier
                            .padding(horizontal = Gutter, vertical = 4.dp)
                            .testTag("project-editor-error"),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(Gutter).padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                    if (busy) {
                        Row(Modifier.heightIn(min = 32.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            SpinnerRing(size = 14.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(NewProjectCopy.CREATING, style = type.baseMedium, color = colors.textSecondary)
                        }
                    } else {
                        CursorButton(
                            NewProjectCopy.CREATE,
                            onClick = { onConfirm(ProjectEditorResult(name, look, repos, model)) },
                            enabled = ready,
                            primary = true,
                            modifier = Modifier.testTag(NewProjectTags.CREATE),
                        )
                    }
                }
            }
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
}

/** A label on the left and its picker on the right, as the desktop dialog's Workspace and Model rows are. */
@Composable
private fun SettingRow(label: String, picker: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = Gutter), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = CursorTheme.typography.base, color = CursorTheme.colors.textPrimary)
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { picker() }
    }
}

/** A picker's trigger: what it holds and a chevron, quiet until pressed. */
@Composable
private fun Trigger(label: String, placeholder: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val shape = CursorTheme.shapes.base
    Row(
        modifier.pressable(onClick, shape).heightIn(min = 32.dp).padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = CursorTheme.typography.base,
            color = if (placeholder) colors.textTertiary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(4.dp))
        Icon(CursorIcons.ChevronDown, null, tint = colors.iconTertiary, modifier = Modifier.size(14.dp))
    }
}

/** The name: it takes the keyboard as the dialog opens, and Done lets it go. */
@Composable
private fun ProjectNameField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = CursorTheme.colors
    val style = CursorTheme.typography.title.copy(fontSize = CursorTheme.typography.title.fontSize * 1.15f)
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(modifier.stylusWriting(), contentAlignment = Alignment.CenterStart) {
        StylusTextInput {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                interactionSource = remember { MutableInteractionSource() },
                textStyle = style.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.textPrimary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Project name" }.testTag("project-name"),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text(NewProjectCopy.NAME_PLACEHOLDER, style = style, color = colors.textQuaternary, maxLines = 1)
                        inner()
                    }
                },
            )
        }
    }
}

private val Gutter = 20.dp
private val DialogMaxWidth = 480.dp
private val DialogShape = RoundedCornerShape(16.dp)
private val IconShape = RoundedCornerShape(10.dp)
