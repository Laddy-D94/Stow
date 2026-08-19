package app.stow.planner

data class DeviceFacts(
    val product: String,
    val launcherPackage: String,
    val launcherVersionCode: Long,
)

object DeviceProfile {
    const val PRODUCT = "mustang"
    const val LAUNCHER = "com.google.android.apps.nexuslauncher"
    const val LAUNCHER_VERSION_CODE = 907L

    fun canApply(facts: DeviceFacts): Boolean =
        facts.product == PRODUCT &&
            facts.launcherPackage == LAUNCHER &&
            facts.launcherVersionCode == LAUNCHER_VERSION_CODE
}
