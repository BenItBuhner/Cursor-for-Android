package com.cursorforandroid.domain

/**
 * The operating system a chat on the ordinary cloud runs on. Grok Build ties it to the cloud environment
 * (`aiserver.v1.CloudAgentGuestOs`, `LogicalEnvironment.guest_os`; `"platform"` in an environment's
 * `environment.json`, `"ubuntu"` unless it says `"windows"` or `"macos"`), so a Windows or macOS chat goes out naming
 * such an environment of its repository (see [com.cursorforandroid.data.api.PlatformEnvironments]). Linux is what the cloud
 * always ran and stays the default.
 */
enum class CloudPlatform(val wire: String, val label: String) {
    Linux("ubuntu", "Linux"),
    Windows("windows", "Windows"),
    MacOS("macos", "macOS"),
    ;

    companion object {
        fun of(wire: String?): CloudPlatform = entries.firstOrNull { it.wire == wire } ?: Linux
    }
}
