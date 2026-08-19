package app.stow.apply

sealed class PlanOutcome {
    data class Created(val name: String) : PlanOutcome()
    data class Merged(val name: String, val added: Int) : PlanOutcome()
    data class Skipped(val name: String) : PlanOutcome()
    data class Failed(val name: String, val reason: String) : PlanOutcome()
}

data class QueueResult(
    val outcomes: List<PlanOutcome>,
    val cancelled: Boolean,
)
