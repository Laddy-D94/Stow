package app.stow

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.MergePolicy
import app.stow.model.WorkspaceFolder
import app.stow.model.WorkspaceSnapshot
import app.stow.planner.ReviewAction
import app.stow.planner.ReviewPrep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPrepTest {
    private val citi = ComponentRef("com.citi.citimobile", "Citi")
    private val paypal = ComponentRef("com.paypal.android", "PayPal")
    private val cash = ComponentRef("com.squareup.cash", "Cash")
    private val gone = ComponentRef("com.not.installed", "Gone")

    private fun financePlan(
        apps: List<ComponentRef>,
        policy: MergePolicy = MergePolicy.MERGE,
    ) = FolderPlan(
        id = "plan-1",
        name = "Finance",
        apps = apps,
        mergePolicy = policy,
    )

    @Test
    fun uninstalledApp_isDropped_remainingStillCreate() {
        val plan = financePlan(listOf(paypal, gone))
        val model = ReviewPrep.prepare(
            plans = listOf(plan),
            installed = setOf(paypal),
            snapshot = null,
        )
        assertEquals(listOf(gone), model.dropped)
        val item = model.items.single()
        assertEquals(ReviewAction.CREATE, item.action)
        assertEquals(listOf(paypal), item.appsToAdd)
        assertEquals(setOf("com.paypal.android"), item.verifyPackages())
        assertFalse(model.verified)
    }

    @Test
    fun unverifiedSnapshot_isCreate_verifiedFalse() {
        val plan = financePlan(listOf(paypal, cash))
        val snapshot = WorkspaceSnapshot(
            folders = listOf(WorkspaceFolder("Finance", setOf("com.paypal.android"))),
            homePackages = setOf("com.paypal.android"),
            verified = false,
        )
        val model = ReviewPrep.prepare(
            plans = listOf(plan),
            installed = setOf(paypal, cash),
            snapshot = snapshot,
        )
        val item = model.items.single()
        assertEquals(ReviewAction.CREATE, item.action)
        assertEquals(listOf(paypal, cash), item.appsToAdd)
        assertFalse(model.verified)
    }

    @Test
    fun verifiedFinance_mergePolicy_mergesMissingOnly() {
        val plan = financePlan(listOf(citi, paypal, cash), MergePolicy.MERGE)
        val snapshot = WorkspaceSnapshot(
            folders = listOf(
                WorkspaceFolder("Finance", setOf("com.citi.citimobile", "com.paypal.android")),
            ),
            homePackages = setOf("com.citi.citimobile", "com.paypal.android"),
            verified = true,
        )
        val model = ReviewPrep.prepare(
            plans = listOf(plan),
            installed = setOf(citi, paypal, cash),
            snapshot = snapshot,
        )
        val item = model.items.single()
        assertEquals(ReviewAction.MERGE, item.action)
        assertEquals(listOf(cash), item.appsToAdd)
        assertEquals(2, item.existingCount)
        assertEquals(setOf("com.citi.citimobile", "com.paypal.android"), item.existingPackages)
        assertEquals(
            setOf("com.citi.citimobile", "com.paypal.android", "com.squareup.cash"),
            item.verifyPackages(),
        )
        assertTrue(model.verified)
    }

    @Test
    fun dockFolderWithSameName_isCreateNotMerge() {
        // Google 71: apply skips the dock band, so a MERGE planned against a
        // hotseat folder can never run. Review must decide CREATE instead.
        val plan = financePlan(listOf(citi, paypal, cash), MergePolicy.MERGE)
        val snapshot = WorkspaceSnapshot(
            folders = listOf(
                WorkspaceFolder(
                    "Finance",
                    setOf("com.citi.citimobile", "com.paypal.android"),
                    inDock = true,
                ),
            ),
            homePackages = setOf("com.citi.citimobile", "com.paypal.android"),
            verified = true,
        )
        val model = ReviewPrep.prepare(
            plans = listOf(plan),
            installed = setOf(citi, paypal, cash),
            snapshot = snapshot,
        )
        val item = model.items.single()
        assertEquals(ReviewAction.CREATE, item.action)
        assertEquals(listOf(citi, paypal, cash), item.appsToAdd)
        assertEquals(0, item.existingCount)
    }

    @Test
    fun skipPolicy_withExisting_skipsAndAppsToAddEmpty() {
        val plan = financePlan(listOf(paypal, cash), MergePolicy.SKIP)
        val snapshot = WorkspaceSnapshot(
            folders = listOf(WorkspaceFolder("Finance", setOf("com.paypal.android"))),
            homePackages = setOf("com.paypal.android"),
            verified = true,
        )
        val model = ReviewPrep.prepare(
            plans = listOf(plan),
            installed = setOf(paypal, cash),
            snapshot = snapshot,
        )
        val item = model.items.single()
        assertEquals(ReviewAction.SKIP, item.action)
        assertEquals(emptyList<ComponentRef>(), item.appsToAdd)
        assertTrue(model.verified)
    }
}
