package com.cursorforandroid.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Which shape the shortcut widget takes for the cells it is given, across display sizes. */
class ShortcutVariantTest {

    @Test
    fun `one cell is the button at any display size`() {
        assertThat(ShortcutVariant.forSize(DpSize(72.dp, 72.dp))).isEqualTo(ShortcutVariant.Button)
        assertThat(ShortcutVariant.forSize(DpSize(100.dp, 120.dp))).isEqualTo(ShortcutVariant.Button)
    }

    @Test
    fun `a one-row bar stays a bar at the default display size`() {
        assertThat(ShortcutVariant.forSize(DpSize(320.dp, 72.dp))).isEqualTo(ShortcutVariant.Bar)
        assertThat(ShortcutVariant.forSize(DpSize(320.dp, 40.dp))).isEqualTo(ShortcutVariant.Bar)
    }

    /** At the smallest display size a row is 100dp or more, which used to turn a one-row bar into the composer box. */
    @Test
    fun `a one-row bar stays a bar at a small display size`() {
        assertThat(ShortcutVariant.forSize(DpSize(380.dp, 100.dp))).isEqualTo(ShortcutVariant.Bar)
        assertThat(ShortcutVariant.forSize(DpSize(400.dp, 112.dp))).isEqualTo(ShortcutVariant.Bar)
        assertThat(ShortcutVariant.forSize(DpSize(290.dp, 110.dp))).isEqualTo(ShortcutVariant.Bar)
    }

    @Test
    fun `two rows are the composer box at every display size`() {
        assertThat(ShortcutVariant.forSize(DpSize(320.dp, 140.dp))).isEqualTo(ShortcutVariant.TallBar)
        assertThat(ShortcutVariant.forSize(DpSize(380.dp, 200.dp))).isEqualTo(ShortcutVariant.TallBar)
        // The largest display size: two rows of a four-wide widget.
        assertThat(ShortcutVariant.forSize(DpSize(290.dp, 116.dp))).isEqualTo(ShortcutVariant.TallBar)
        // Two by two.
        assertThat(ShortcutVariant.forSize(DpSize(150.dp, 100.dp))).isEqualTo(ShortcutVariant.TallBar)
    }

    @Test
    fun `every shape's preview size is that shape`() {
        ShortcutVariant.entries.forEach {
            assertThat(ShortcutVariant.forSize(ShortcutVariant.previewSize(it))).isEqualTo(it)
        }
    }
}
