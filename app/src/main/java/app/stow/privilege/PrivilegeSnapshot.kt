package app.stow.privilege

data class PrivilegeSnapshot(
    val accessibilityEnabled: Boolean,
    val shizukuReady: Boolean,
    val usageStatsGranted: Boolean,
    val shizukuBinderAlive: Boolean = false,
)
