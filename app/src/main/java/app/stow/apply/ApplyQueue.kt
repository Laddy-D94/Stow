package app.stow.apply

import app.stow.planner.PreparedPlan
import app.stow.planner.ReviewAction

class ApplyQueue(
    private val driver: ApplyDriver,
    private val verifyEnabled: Boolean,
) {
    @Volatile var cancelled: Boolean = false
    @Volatile var onStartItem: ((name: String, index: Int, total: Int) -> Unit)? = null

    suspend fun run(items: List<PreparedPlan>): QueueResult {
        val outcomes = mutableListOf<PlanOutcome>()
        val total = items.size
        for ((i, item) in items.withIndex()) {
            if (cancelled) {
                return QueueResult(outcomes, cancelled = true)
            }
            onStartItem?.invoke(item.plan.name, i + 1, total)
            outcomes += applyItem(item)
        }
        return QueueResult(outcomes, cancelled = false)
    }

    private suspend fun applyItem(item: PreparedPlan): PlanOutcome {
        val name = item.plan.name
        val planId = item.plan.id
        if (item.action == ReviewAction.SKIP ||
            (item.action == ReviewAction.MERGE && item.appsToAdd.isEmpty())
        ) {
            return PlanOutcome.Skipped(name, planId)
        }
        val apps = item.appsToAdd
        val applied = if (item.action == ReviewAction.MERGE) {
            driver.mergeInto(name, apps) || driver.mergeInto(name, apps)
        } else {
            driver.folderCreator(name, apps) ||
                driver.folderCreator(name, apps) ||
                driver.gestureFallback(name, apps)
        }
        if (!applied) {
            return PlanOutcome.Failed(name, "native apply failed", planId)
        }
        if (verifyEnabled) {
            if (!driver.verify(name, item.verifyPackages())) {
                return PlanOutcome.Failed(name, "verify failed", planId)
            }
        }
        return when (item.action) {
            ReviewAction.CREATE -> PlanOutcome.Created(name, planId)
            ReviewAction.MERGE -> PlanOutcome.Merged(name, apps.size, planId)
            ReviewAction.SKIP -> PlanOutcome.Skipped(name, planId)
        }
    }
}
