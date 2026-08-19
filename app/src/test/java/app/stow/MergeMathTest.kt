package app.stow

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.MergePolicy
import app.stow.planner.MergeDecision
import app.stow.planner.MergeMath
import org.junit.Assert.assertEquals
import org.junit.Test

class MergeMathTest {
    private val a = ComponentRef("com.a", "A")
    private val b = ComponentRef("com.b", "B")
    private val c = ComponentRef("com.c", "C")

    private fun plan(
        apps: List<ComponentRef>,
        policy: MergePolicy = MergePolicy.MERGE,
    ) = FolderPlan(
        id = "plan-1",
        name = "Games",
        apps = apps,
        mergePolicy = policy,
    )

    @Test
    fun noExistingFolder_createsWithAllApps() {
        val apps = listOf(a, b, c)
        val decision = MergeMath.decide(plan(apps), existingPackages = null)
        assertEquals(MergeDecision.Create(apps), decision)
    }

    @Test
    fun skipWithExisting_returnsSkip() {
        val decision = MergeMath.decide(
            plan(listOf(a, b, c), MergePolicy.SKIP),
            existingPackages = setOf("com.a"),
        )
        assertEquals(MergeDecision.Skip, decision)
    }

    @Test
    fun mergeWithPartialExisting_returnsMissingInPlanOrder() {
        val decision = MergeMath.decide(
            plan(listOf(a, b, c), MergePolicy.MERGE),
            existingPackages = setOf("com.a"),
        )
        assertEquals(MergeDecision.Merge(listOf(b, c)), decision)
    }

    @Test
    fun replaceWithPartialExisting_sameAsMerge() {
        val decision = MergeMath.decide(
            plan(listOf(a, b, c), MergePolicy.REPLACE),
            existingPackages = setOf("com.a"),
        )
        assertEquals(MergeDecision.Merge(listOf(b, c)), decision)
    }

    @Test
    fun mergeWhenAllPresent_returnsEmptyMerge() {
        val decision = MergeMath.decide(
            plan(listOf(a, b, c), MergePolicy.MERGE),
            existingPackages = setOf("com.a", "com.b", "com.c"),
        )
        assertEquals(MergeDecision.Merge(emptyList()), decision)
    }
}
