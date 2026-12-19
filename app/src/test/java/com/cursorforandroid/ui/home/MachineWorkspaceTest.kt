package com.cursorforandroid.ui.home

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MachineWorkspaceTest {
    @Test
    fun `a machine chat names the machine and its folder`() {
        assertThat(machineWorkspace("dana#/home/dev/projects/checkout-bot")).isEqualTo("dana · checkout-bot")
        assertThat(machineWorkspace("dana#/home/dev/projects/checkout-bot/")).isEqualTo("dana · checkout-bot")
        assertThat(machineWorkspace("work-pc#C:\\src\\storefront")).isEqualTo("work-pc · storefront")
    }

    @Test
    fun `a machine with no folder is the machine alone, and a name with no machine is nothing`() {
        assertThat(machineWorkspace("dana#")).isEqualTo("dana")
        assertThat(machineWorkspace("default-pool")).isNull()
    }
}
