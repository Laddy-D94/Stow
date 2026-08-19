package app.stow.catalog

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import app.stow.model.AppCategory
import app.stow.model.ComponentRef
import app.stow.model.LaunchableApp

object AppCatalog {
    fun load(
        pm: PackageManager,
        usage: Map<String, Long> = emptyMap(),
        home: Set<String> = emptySet(),
    ): List<LaunchableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        return resolved.map { info ->
            val activityInfo = info.activityInfo
            val packageName = activityInfo.packageName
            LaunchableApp(
                component = ComponentRef(packageName, activityInfo.name),
                label = info.loadLabel(pm).toString(),
                category = categoryOf(activityInfo.applicationInfo.category),
                usageCount = usage[packageName] ?: 0L,
                onHomeScreen = packageName in home,
            )
        }
    }

    fun categoryOf(androidCategory: Int): AppCategory = when (androidCategory) {
        ApplicationInfo.CATEGORY_GAME -> AppCategory.GAME
        ApplicationInfo.CATEGORY_AUDIO -> AppCategory.AUDIO
        ApplicationInfo.CATEGORY_VIDEO -> AppCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> AppCategory.IMAGE
        ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> AppCategory.NEWS
        ApplicationInfo.CATEGORY_MAPS -> AppCategory.MAPS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> AppCategory.ACCESSIBILITY
        else -> AppCategory.UNDEFINED
    }
}
