package app.stow

import app.stow.apply.MergeApply
import app.stow.apply.PlanOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeApplyTest {
    @Test
    fun folderFound_addedZero_missingNonEmpty_isFail() {
        assertFalse(MergeApply.succeeded(added = 0, missingCount = 1, folderFound = true))
        assertFalse(MergeApply.succeeded(added = 0, missingCount = 3, folderFound = true))
    }

    @Test
    fun folderFound_addedAtLeastOne_isOk() {
        assertTrue(MergeApply.succeeded(added = 1, missingCount = 1, folderFound = true))
        assertTrue(MergeApply.succeeded(added = 1, missingCount = 3, folderFound = true))
    }

    @Test
    fun nothingMissing_folderFound_isOk() {
        assertTrue(MergeApply.succeeded(added = 0, missingCount = 0, folderFound = true))
    }

    @Test
    fun folderMissing_isFail() {
        assertFalse(MergeApply.succeeded(added = 1, missingCount = 1, folderFound = false))
        assertFalse(MergeApply.succeeded(added = 0, missingCount = 0, folderFound = false))
    }

    @Test
    fun outcome_appliedFalse_requestedNonEmpty_isFailed_notMerged() {
        val out = MergeApply.outcome(
            name = "StowTest",
            planId = "plan-StowTest",
            applied = false,
            requested = 1,
        )
        assertEquals(
            PlanOutcome.Failed("StowTest", "native apply failed", "plan-StowTest"),
            out,
        )
        assertFalse(out is PlanOutcome.Merged)
    }

    @Test
    fun outcome_appliedTrue_isMerged() {
        assertEquals(
            PlanOutcome.Merged("StowTest", 1, "plan-StowTest"),
            MergeApply.outcome("StowTest", "plan-StowTest", applied = true, requested = 1),
        )
    }
}
