package app.stow.apply

sealed class PlanOutcome {
    abstract val name: String
    abstract val planId: String

    data class Created(override val name: String, override val planId: String) : PlanOutcome()
    data class Merged(override val name: String, val added: Int, override val planId: String) : PlanOutcome()
    data class Skipped(override val name: String, override val planId: String) : PlanOutcome()
    data class Failed(override val name: String, val reason: String, override val planId: String) : PlanOutcome()
}

data class QueueResult(
    val outcomes: List<PlanOutcome>,
    val cancelled: Boolean,
)

/**
 * MERGE success is not "the folder exists." If we were asked to add
 * members and added none, that is a fail -- never "merged N".
 */
object MergeApply {
    fun succeeded(
        added: Int,
        missingCount: Int,
        folderFound: Boolean = true,
    ): Boolean {
        if (!folderFound) return false
        if (missingCount <= 0) return true
        return added > 0
    }

    fun outcome(
        name: String,
        planId: String,
        applied: Boolean,
        requested: Int,
    ): PlanOutcome {
        val added = if (applied) requested else 0
        if (!succeeded(added, requested)) {
            return PlanOutcome.Failed(name, "native apply failed", planId)
        }
        return PlanOutcome.Merged(name, added, planId)
    }
}
