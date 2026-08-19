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
