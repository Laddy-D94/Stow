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

    /**
     * [PackageManager.resolveActivity] returns ResolverActivity when more than
     * one HOME is default (Pixel + AutoTools on this phone). Prefer Pixel.
     */
    fun pickLauncherPackage(resolvedPackage: String?, homePackages: List<String>): String {
        if (resolvedPackage == LAUNCHER) return LAUNCHER
        if (LAUNCHER in homePackages) return LAUNCHER
        val skip = setOf("", "android", "com.android.settings")
        fun usable(pkg: String) =
            pkg !in skip && !pkg.startsWith("com.android.internal")
        val resolved = resolvedPackage.orEmpty()
        if (usable(resolved)) return resolved
        return homePackages.firstOrNull(::usable).orEmpty()
    }
}
