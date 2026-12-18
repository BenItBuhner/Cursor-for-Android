package com.cursorforandroid.domain

/**
 * The operating system a chat on the ordinary cloud runs on. Grok Build ties it to the cloud environment
 * (`aiserver.v1.CloudAgentGuestOs`, `LogicalEnvironment.guest_os`; `"platform"` in an environment's
 * `environment.json`, `"ubuntu"` unless it says `"windows"`), so a Windows chat goes out naming a Windows
 * environment of its repository (see [com.cursorforandroid.data.api.WindowsEnvironments]). Linux is what the cloud
 * always ran and stays the default.
 */
enum class CloudPlatform(val wire: String, val label: String) {
    Linux("ubuntu", "Linux"),
    Windows("windows", "Windows"),
    ;

    companion object {
        fun of(wire: String?): CloudPlatform = entries.firstOrNull { it.wire == wire } ?: Linux
    }
}
