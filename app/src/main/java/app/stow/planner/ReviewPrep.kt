package app.stow.planner

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.WorkspaceSnapshot

enum class ReviewAction { CREATE, MERGE, SKIP }

data class PreparedPlan(
    val plan: FolderPlan,
    val appsToAdd: List<ComponentRef>,
    val action: ReviewAction,
    val existingCount: Int,
    val existingPackages: Set<String> = emptySet(),
) {
    fun verifyPackages(): Set<String> =
        appsToAdd.map { it.packageName }.toSet() + existingPackages
}

data class ReviewModel(
    val items: List<PreparedPlan>,
    val dropped: List<ComponentRef>,
    val verified: Boolean,
)

object ReviewPrep {
    fun prepare(
        plans: List<FolderPlan>,
        installed: Set<ComponentRef>,
        snapshot: WorkspaceSnapshot?,
    ): ReviewModel {
        val dropped = mutableListOf<ComponentRef>()
        val items = plans.map { plan ->
            val remaining = plan.apps.filter { it in installed }
            dropped += plan.apps.filter { it !in installed }
            prepareItem(plan, remaining, snapshot)
        }
        val verified = snapshot != null && snapshot.verified
        return ReviewModel(items, dropped, verified)
    }

    private fun prepareItem(
        plan: FolderPlan,
        remaining: List<ComponentRef>,
        snapshot: WorkspaceSnapshot?,
    ): PreparedPlan {
        if (snapshot == null || !snapshot.verified) {
            return PreparedPlan(
                plan = plan,
                appsToAdd = remaining,
                action = ReviewAction.CREATE,
                existingCount = 0,
                existingPackages = emptySet(),
            )
        }
        val existing = snapshot.folderNamed(plan.name)
        val existingPackages = existing?.packages ?: emptySet()
        val decision = MergeMath.decide(plan.copy(apps = remaining), existing?.packages)
        val (action, appsToAdd) = when (decision) {
            is MergeDecision.Create -> ReviewAction.CREATE to decision.apps
            is MergeDecision.Merge -> ReviewAction.MERGE to decision.missing
            MergeDecision.Skip -> ReviewAction.SKIP to emptyList()
        }
        return PreparedPlan(
            plan = plan,
            appsToAdd = appsToAdd,
            action = action,
            existingCount = existingPackages.size,
            existingPackages = existingPackages,
        )
    }
}
