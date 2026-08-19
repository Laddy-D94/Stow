package app.stow.planner

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.MergePolicy

sealed class MergeDecision {
    data class Create(val apps: List<ComponentRef>) : MergeDecision()
    data class Merge(val missing: List<ComponentRef>) : MergeDecision()
    data object Skip : MergeDecision()
}

object MergeMath {
    fun decide(
        plan: FolderPlan,
        existingPackages: Set<String>?,
    ): MergeDecision {
        if (existingPackages == null) return MergeDecision.Create(plan.apps)
        if (plan.mergePolicy == MergePolicy.SKIP) return MergeDecision.Skip
        val missing = plan.apps.filter { it.packageName !in existingPackages }
        return MergeDecision.Merge(missing)
    }
}
