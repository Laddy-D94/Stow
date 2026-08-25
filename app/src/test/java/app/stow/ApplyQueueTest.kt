package app.stow

import app.stow.apply.ApplyDriver
import app.stow.apply.ApplyQueue
import app.stow.apply.PlanOutcome
import app.stow.apply.QueueResult
import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.planner.PreparedPlan
import app.stow.planner.ReviewAction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApplyQueueTest {
    private val paypal = ComponentRef("com.paypal.android", "PayPal")
    private val cash = ComponentRef("com.squareup.cash", "Cash")

    @Test
    fun skip_neverCallsDriver() {
        val driver = FakeApplyDriver()
        val result = runQueue(
            items = listOf(prepared("Finance", ReviewAction.SKIP, appsToAdd = emptyList())),
            driver = driver,
        )
        assertEquals(listOf(PlanOutcome.Skipped("Finance", "plan-Finance")), result.outcomes)
        assertFalse(result.cancelled)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
        assertTrue(driver.mergeIntoCalls.isEmpty())
        assertTrue(driver.verifyCalls.isEmpty())
    }

    @Test
    fun emptyMerge_isSkipped_withoutDriver() {
        val driver = FakeApplyDriver()
        val result = runQueue(
            items = listOf(prepared("Finance", ReviewAction.MERGE, appsToAdd = emptyList())),
            driver = driver,
        )
        assertEquals(listOf(PlanOutcome.Skipped("Finance", "plan-Finance")), result.outcomes)
        assertFalse(result.cancelled)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
        assertTrue(driver.mergeIntoCalls.isEmpty())
        assertTrue(driver.verifyCalls.isEmpty())
    }

    @Test
    fun creatorSucceeds_isCreated() {
        val driver = FakeApplyDriver()
        val item = prepared("Finance", ReviewAction.CREATE, appsToAdd = listOf(paypal, cash))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(listOf(PlanOutcome.Created("Finance", "plan-Finance")), result.outcomes)
        assertFalse(result.cancelled)
        assertEquals(listOf("Finance" to listOf(paypal, cash)), driver.folderCreatorCalls)
        assertTrue(driver.gestureFallbackCalls.isEmpty())
        assertTrue(driver.verifyCalls.isEmpty())
    }

    @Test
    fun mergeWithApps_isMerged() {
        val driver = FakeApplyDriver()
        val item = prepared("Finance", ReviewAction.MERGE, appsToAdd = listOf(cash))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(listOf(PlanOutcome.Merged("Finance", 1, "plan-Finance")), result.outcomes)
        assertEquals(listOf("Finance" to listOf(cash)), driver.mergeIntoCalls)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
    }

    @Test
    fun mergeFailsOnce_retrySucceeds_doesNotCreate() {
        val driver = FakeApplyDriver(failFirstNMerges = 1)
        val item = prepared("Finance", ReviewAction.MERGE, appsToAdd = listOf(cash))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(listOf(PlanOutcome.Merged("Finance", 1, "plan-Finance")), result.outcomes)
        assertEquals(2, driver.mergeIntoCalls.size)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
    }

    @Test
    fun mergeAddedZero_isFailed_notMerged() {
        // mergeInto false is the added=0 / missing-nonempty fail-closed path.
        val driver = FakeApplyDriver(failFirstNMerges = 2)
        val item = prepared("StowTest", ReviewAction.MERGE, appsToAdd = listOf(cash))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(
            listOf(PlanOutcome.Failed("StowTest", "native apply failed", "plan-StowTest")),
            result.outcomes,
        )
        assertTrue(result.outcomes.none { it is PlanOutcome.Merged })
        assertEquals(2, driver.mergeIntoCalls.size)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
    }

    @Test
    fun mergeFailsTwice_isFailed_doesNotCreate() {
        val driver = FakeApplyDriver(failFirstNMerges = 2)
        val item = prepared("Finance", ReviewAction.MERGE, appsToAdd = listOf(cash))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(
            listOf(PlanOutcome.Failed("Finance", "native apply failed", "plan-Finance")),
            result.outcomes,
        )
        assertEquals(2, driver.mergeIntoCalls.size)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
    }

    @Test
    fun creatorFailsOnce_retrySucceeds_isCreated() {
        val driver = FakeApplyDriver(failFirstNCreators = 1)
        val result = runQueue(
            items = listOf(prepared("Finance", ReviewAction.CREATE)),
            driver = driver,
        )
        assertEquals(listOf(PlanOutcome.Created("Finance", "plan-Finance")), result.outcomes)
        assertEquals(2, driver.folderCreatorCalls.size)
        assertTrue(driver.gestureFallbackCalls.isEmpty())
    }

    @Test
    fun creatorFailsTwice_gestureSucceeds_isCreated() {
        val driver = FakeApplyDriver(failFirstNCreators = 2)
        val item = prepared("Finance", ReviewAction.CREATE, appsToAdd = listOf(paypal))
        val result = runQueue(items = listOf(item), driver = driver)
        assertEquals(listOf(PlanOutcome.Created("Finance", "plan-Finance")), result.outcomes)
        assertEquals(2, driver.folderCreatorCalls.size)
        assertEquals(listOf("Finance" to listOf(paypal)), driver.gestureFallbackCalls)
    }

    @Test
    fun bothFail_isFailed_nextItemStillRuns() {
        val driver = FakeApplyDriver(failFirstNCreators = 2, gestureSucceeds = false)
        val result = runQueue(
            items = listOf(
                prepared("Finance", ReviewAction.CREATE),
                prepared("Games", ReviewAction.CREATE),
            ),
            driver = driver,
        )
        assertEquals(
            listOf(
                PlanOutcome.Failed("Finance", "native apply failed", "plan-Finance"),
                PlanOutcome.Created("Games", "plan-Games"),
            ),
            result.outcomes,
        )
        assertFalse(result.cancelled)
        assertEquals(3, driver.folderCreatorCalls.size)
        assertEquals(listOf("Finance"), driver.gestureFallbackCalls.map { it.first })
        assertEquals("Games", driver.folderCreatorCalls.last().first)
    }

    @Test
    fun cancelledBeforeRun_doesNotStartRemaining() {
        val driver = FakeApplyDriver()
        val result = runQueue(
            items = listOf(
                prepared("Finance", ReviewAction.CREATE),
                prepared("Games", ReviewAction.CREATE),
            ),
            driver = driver,
            cancelled = true,
        )
        assertEquals(emptyList<PlanOutcome>(), result.outcomes)
        assertTrue(result.cancelled)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertTrue(driver.gestureFallbackCalls.isEmpty())
        assertTrue(driver.mergeIntoCalls.isEmpty())
    }

    @Test
    fun verifyEnabledAndFalse_isFailed() {
        val driver = FakeApplyDriver(verifySucceeds = false)
        val item = prepared(
            name = "Finance",
            action = ReviewAction.CREATE,
            appsToAdd = listOf(paypal),
            apps = listOf(paypal, cash),
        )
        val result = runQueue(items = listOf(item), driver = driver, verifyEnabled = true)
        assertEquals(listOf(PlanOutcome.Failed("Finance", "verify failed", "plan-Finance")), result.outcomes)
        assertEquals(1, driver.folderCreatorCalls.size)
        assertEquals(
            listOf("Finance" to setOf("com.paypal.android")),
            driver.verifyCalls,
        )
    }

    @Test
    fun verify_mergeUnionsAppsToAddWithExistingPackages() {
        val driver = FakeApplyDriver(verifySucceeds = false)
        val item = prepared(
            name = "Finance",
            action = ReviewAction.MERGE,
            appsToAdd = listOf(cash),
            apps = listOf(paypal, cash),
            existingPackages = setOf("com.paypal.android"),
        )
        val result = runQueue(items = listOf(item), driver = driver, verifyEnabled = true)
        assertEquals(listOf(PlanOutcome.Failed("Finance", "verify failed", "plan-Finance")), result.outcomes)
        assertTrue(driver.folderCreatorCalls.isEmpty())
        assertEquals(1, driver.mergeIntoCalls.size)
        assertEquals(
            listOf("Finance" to setOf("com.paypal.android", "com.squareup.cash")),
            driver.verifyCalls,
        )
    }

    @Test
    fun failedOutcomes_carryDistinctPlanIds_whenNamesMatch() {
        val driver = FakeApplyDriver(failFirstNCreators = 4, gestureSucceeds = false)
        val result = runQueue(
            items = listOf(
                prepared("Games", ReviewAction.CREATE, id = "games-a"),
                prepared("Games", ReviewAction.CREATE, id = "games-b"),
            ),
            driver = driver,
        )
        assertEquals(
            listOf(
                PlanOutcome.Failed("Games", "native apply failed", "games-a"),
                PlanOutcome.Failed("Games", "native apply failed", "games-b"),
            ),
            result.outcomes,
        )
    }

    private fun runQueue(
        items: List<PreparedPlan>,
        driver: FakeApplyDriver,
        verifyEnabled: Boolean = false,
        cancelled: Boolean = false,
    ): QueueResult = runBlocking {
        val queue = ApplyQueue(driver, verifyEnabled)
        queue.cancelled = cancelled
        queue.run(items)
    }

    private fun prepared(
        name: String,
        action: ReviewAction,
        appsToAdd: List<ComponentRef> = listOf(paypal),
        apps: List<ComponentRef> = appsToAdd,
        existingCount: Int = 0,
        existingPackages: Set<String> = emptySet(),
        id: String = "plan-$name",
    ) = PreparedPlan(
        plan = FolderPlan(id = id, name = name, apps = apps),
        appsToAdd = appsToAdd,
        action = action,
        existingCount = existingCount,
        existingPackages = existingPackages,
    )

    private class FakeApplyDriver(
        private val failFirstNCreators: Int = 0,
        private val failFirstNMerges: Int = 0,
        private val gestureSucceeds: Boolean = true,
        private val verifySucceeds: Boolean = true,
    ) : ApplyDriver {
        val folderCreatorCalls = mutableListOf<Pair<String, List<ComponentRef>>>()
        val gestureFallbackCalls = mutableListOf<Pair<String, List<ComponentRef>>>()
        val mergeIntoCalls = mutableListOf<Pair<String, List<ComponentRef>>>()
        val verifyCalls = mutableListOf<Pair<String, Set<String>>>()

        override suspend fun folderCreator(planName: String, apps: List<ComponentRef>): Boolean {
            folderCreatorCalls += planName to apps
            return folderCreatorCalls.size > failFirstNCreators
        }

        override suspend fun gestureFallback(planName: String, apps: List<ComponentRef>): Boolean {
            gestureFallbackCalls += planName to apps
            return gestureSucceeds
        }

        override suspend fun mergeInto(planName: String, apps: List<ComponentRef>): Boolean {
            mergeIntoCalls += planName to apps
            return mergeIntoCalls.size > failFirstNMerges
        }

        override suspend fun verify(planName: String, packages: Set<String>): Boolean {
            verifyCalls += planName to packages
            return verifySucceeds
        }
    }
}
