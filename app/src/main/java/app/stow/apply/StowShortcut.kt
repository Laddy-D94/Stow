package app.stow.apply

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import app.stow.MainActivity
import app.stow.model.FolderPlan

object StowShortcut {
    const val EXTRA_PLAN_ID = "planId"

    fun requestPin(context: Context, plan: FolderPlan): Boolean {
        val sm = context.getSystemService(ShortcutManager::class.java) ?: return false
        if (!sm.isRequestPinShortcutSupported) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            putExtra(EXTRA_PLAN_ID, plan.id)
        }
        val info = ShortcutInfo.Builder(context, "stow.plan.${plan.id}")
            .setShortLabel(plan.name.ifBlank { "Stow" })
            .setIcon(Icon.createWithResource(context, android.R.drawable.sym_def_app_icon))
            .setIntent(intent)
            .build()
        return try {
            sm.requestPinShortcut(info, null)
        } catch (_: RuntimeException) {
            false
        }
    }
}
