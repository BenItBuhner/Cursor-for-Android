package com.cursorforandroid.ui.panel

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/**
 * Shows [tab] the way a reader would: its chip when it is already on the strip, otherwise the strip's "+" menu, which
 * offers whatever the panel can open (the apps list's rows open the same tabs).
 */
internal fun ComposeTestRule.pickPanelTab(tab: PanelTab) {
    val chip = "panel-tab-${tab.key}"
    if (onAllNodes(hasTestTag(chip)).fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithTag(chip).performClick()
    } else {
        onNodeWithTag("panel-tab-add").performClick()
        waitForIdle()
        onNodeWithTag("panel-menu-${tab.key}").performClick()
    }
    waitForIdle()
}
