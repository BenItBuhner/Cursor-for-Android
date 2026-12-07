package com.cursorforandroid.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.cursorforandroid.data.repo.ProjectEditor
import com.cursorforandroid.ui.components.CursorMenu
import com.cursorforandroid.ui.components.StylusTextInput
import com.cursorforandroid.ui.components.pressable
import com.cursorforandroid.ui.components.scrollEdgeFade
import com.cursorforandroid.ui.components.stylusWriting
import com.cursorforandroid.ui.components.CursorIcons
import com.cursorforandroid.ui.icons.ProjectIcons
import com.cursorforandroid.ui.theme.CursorTheme

/**
 * The Project's icon and colour, picked as the desktop picks them (`IconColorPickerPanel`): a dropdown off the icon,
 * like the app's other menus, with a search line, the row of colours and every icon in a grid under them, drawn in
 * the chosen colour. A colour keeps the dropdown open; an icon is the choice, and closes it.
 */
@Composable
internal fun IconColorDropdown(
    expanded: Boolean,
    icon: String,
    colorId: String,
    onIcon: (String) -> Unit,
    onColor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    val tone = colors.projectTone(colorId)
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(expanded) { if (!expanded) query = "" }
    val icons = remember(query, icon) { iconsFor(query, icon) }
    CursorMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        fixedWidth = PanelWidth,
        modifier = Modifier.testTag(IconColorTags.PANEL),
    ) {
        PanelSearch(query, onValueChange = { query = it })
        Spacer(Modifier.height(10.dp))
        ColourSwatches(colorId = colorId, onPick = onColor)
        Spacer(Modifier.height(8.dp))
        val grid = rememberLazyGridState()
        LazyVerticalGrid(
            columns = GridCells.Fixed(COLUMNS),
            state = grid,
            modifier = Modifier.fillMaxWidth().height(GridHeight).scrollEdgeFade(grid).testTag(IconColorTags.GRID),
            contentPadding = PaddingValues(horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(CellGap),
        ) {
            if (icons.isEmpty()) {
                item("none", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "No icons match \u201C${query.trim()}\u201D",
                        style = type.small,
                        color = colors.textQuaternary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                    )
                }
            }
            items(icons, key = { it }) { candidate ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PanelIconCell(candidate, selected = candidate == icon, tone = tone) {
                        onIcon(candidate)
                        onDismiss()
                    }
                }
            }
        }
    }
}

/** The icons to show: those matching [query]; with none, the chosen one, then the desktop's picks, then the rest. */
private fun iconsFor(query: String, chosen: String): List<String> =
    if (query.isNotBlank()) {
        ProjectIcons.search(query)
    }
    else {
        val first = listOfNotNull(chosen.takeIf(ProjectIcons::isKnown))
        (first + ProjectEditor.DEFAULT_ICONS + ProjectIcons.ids).distinct()
    }

/** The dropdown's search: one line on the menu's soft fill, as the desktop's input. */
@Composable
private fun PanelSearch(value: String, onValueChange: (String) -> Unit) {
    val colors = CursorTheme.colors
    val type = CursorTheme.typography
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .stylusWriting()
            .background(colors.fillSoft, CursorTheme.shapes.base)
            .heightIn(min = 34.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CursorIcons.Search, null, tint = colors.iconTertiary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        StylusTextInput {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = type.base.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.textPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f).testTag(IconColorTags.SEARCH),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text("Search icons", style = type.base, color = colors.textQuaternary)
                        inner()
                    }
                },
            )
        }
    }
}

/** One icon, in the chosen colour; the chosen one sits on a wash of that colour. */
@Composable
private fun PanelIconCell(candidate: String, selected: Boolean, tone: Color, onPick: () -> Unit) {
    Box(
        Modifier
            .size(CellSize)
            .background(if (selected) tone.copy(alpha = 0.18f) else Color.Transparent, CircleShape)
            .pressable(onPick, CircleShape)
            .semantics {
                contentDescription = "Icon ${ProjectIcons.label(candidate)}"
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(CursorIcons.project(candidate), null, tint = tone, modifier = Modifier.size(18.dp))
    }
}

private const val COLUMNS = 7
private const val VISIBLE_ROWS = 5
private val PanelWidth = 292.dp
private val CellSize = 36.dp
private val CellGap = 2.dp
private val GridHeight = CellSize * VISIBLE_ROWS + CellGap * (VISIBLE_ROWS - 1)
