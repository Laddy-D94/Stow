package app.stow.privilege

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import app.stow.planner.DeviceFacts
import app.stow.planner.DeviceProfile
import rikka.shizuku.Shizuku

object PrivilegeStatus {
    private const val APPLY_SERVICE = "app.stow/.a11y.StowApplyService"
    private const val APPLY_SERVICE_FLAT = "app.stow/app.stow.a11y.StowApplyService"

    fun snapshot(context: Context): PrivilegeSnapshot {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val accessibilityEnabled =
            APPLY_SERVICE in enabled || APPLY_SERVICE_FLAT in enabled
        val binderAlive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        val shizukuReady = try {
            binderAlive && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        return PrivilegeSnapshot(
            accessibilityEnabled = accessibilityEnabled,
            shizukuReady = shizukuReady,
            usageStatsGranted = usageStatsAllowed(context),
            shizukuBinderAlive = binderAlive,
        )
    }

    fun readFacts(context: Context): DeviceFacts {
        val pm = context.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val flags = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
        val resolved = pm.resolveActivity(home, flags)
        val homes = pm.queryIntentActivities(home, flags).mapNotNull { it.activityInfo?.packageName }
        val launcher = DeviceProfile.pickLauncherPackage(resolved?.activityInfo?.packageName, homes)
        if (launcher.isEmpty()) {
            return DeviceFacts(Build.PRODUCT, "", -1L)
        }
        return try {
            val info = pm.getPackageInfo(launcher, PackageManager.PackageInfoFlags.of(0))
            DeviceFacts(Build.PRODUCT, launcher, info.longVersionCode)
        } catch (_: PackageManager.NameNotFoundException) {
            DeviceFacts(Build.PRODUCT, launcher, -1L)
        }
    }

    private fun usageStatsAllowed(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
