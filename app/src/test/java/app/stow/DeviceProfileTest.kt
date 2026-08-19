package app.stow

import app.stow.planner.DeviceFacts
import app.stow.planner.DeviceProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileTest {
    @Test
    fun mustang_nexuslauncher_907_returnsTrue() {
        val facts = DeviceFacts(
            product = "mustang",
            launcherPackage = "com.google.android.apps.nexuslauncher",
            launcherVersionCode = 907L,
        )
        assertTrue(DeviceProfile.canApply(facts))
    }

    @Test
    fun productRaven_returnsFalse() {
        val facts = DeviceFacts(
            product = "raven",
            launcherPackage = "com.google.android.apps.nexuslauncher",
            launcherVersionCode = 907L,
        )
        assertFalse(DeviceProfile.canApply(facts))
    }

    @Test
    fun launcher3_returnsFalse() {
        val facts = DeviceFacts(
            product = "mustang",
            launcherPackage = "com.android.launcher3",
            launcherVersionCode = 907L,
        )
        assertFalse(DeviceProfile.canApply(facts))
    }

    @Test
    fun versionCode908_returnsFalse() {
        val facts = DeviceFacts(
            product = "mustang",
            launcherPackage = "com.google.android.apps.nexuslauncher",
            launcherVersionCode = 908L,
        )
        assertFalse(DeviceProfile.canApply(facts))
    }

    @Test
    fun pickLauncher_prefersPixelWhenResolverAndAutoToolsAlsoHome() {
        val picked = DeviceProfile.pickLauncherPackage(
            resolvedPackage = "android",
            homePackages = listOf(
                "com.google.android.apps.nexuslauncher",
                "com.joaomgcd.autotools",
            ),
        )
        assertTrue(picked == DeviceProfile.LAUNCHER)
    }

    @Test
    fun pickLauncher_keepsPixelWhenResolved() {
        val picked = DeviceProfile.pickLauncherPackage(
            resolvedPackage = DeviceProfile.LAUNCHER,
            homePackages = listOf(DeviceProfile.LAUNCHER, "com.joaomgcd.autotools"),
        )
        assertTrue(picked == DeviceProfile.LAUNCHER)
    }
}
