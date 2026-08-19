package app.stow.planner

import app.stow.model.ComponentRef
import app.stow.model.LaunchableApp

enum class AppFilter { ALL, NOT_IN_ANY_PLAN, ON_HOME, NOT_ON_HOME }

object AppQuery {
    fun matches(app: LaunchableApp, query: String): Boolean {
        if (query.isBlank()) return true
        return app.label.contains(query, ignoreCase = true) ||
            app.component.packageName.contains(query, ignoreCase = true)
    }

    fun filter(
        apps: List<LaunchableApp>,
        query: String,
        filter: AppFilter,
        plannedPackages: Set<String>,
    ): List<LaunchableApp> {
        return apps.filter { app ->
            matches(app, query) && when (filter) {
                AppFilter.ALL -> true
                AppFilter.NOT_IN_ANY_PLAN -> app.component.packageName !in plannedPackages
                AppFilter.ON_HOME -> app.onHomeScreen
                AppFilter.NOT_ON_HOME -> !app.onHomeScreen
            }
        }
    }

    fun selectAllMatches(
        apps: List<LaunchableApp>,
        query: String,
        filter: AppFilter,
        plannedPackages: Set<String>,
        currentSelection: Set<ComponentRef>,
    ): Set<ComponentRef> {
        val matches = this.filter(apps, query, filter, plannedPackages).map { it.component }
        return currentSelection + matches
    }
}
