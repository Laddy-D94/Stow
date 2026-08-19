package app.stow.persist

import app.stow.model.FolderPlan

interface PlanStore {
    suspend fun load(): List<FolderPlan>
    suspend fun save(plans: List<FolderPlan>)
}

class MemoryPlanStore(initial: List<FolderPlan> = emptyList()) : PlanStore {
    private var plans: List<FolderPlan> = initial.toList()

    override suspend fun load(): List<FolderPlan> = plans

    override suspend fun save(plans: List<FolderPlan>) {
        this.plans = plans.toList()
    }
}
