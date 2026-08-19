package app.stow

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.MergePolicy
import app.stow.model.TemplateId
import app.stow.persist.MemoryPlanStore
import app.stow.persist.PlanJson
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanJsonTest {
    private val citi = ComponentRef("com.citi.citimobile", "Citi")
    private val paypal = ComponentRef("com.paypal.android", "PayPal")
    private val homescapes = ComponentRef("com.playrix.homescapes", "Homescapes")

    private val finance = FolderPlan(
        id = "plan-finance",
        name = "Finance",
        apps = listOf(citi, paypal),
        templateId = TemplateId.FINANCE,
    )

    private val skipGames = FolderPlan(
        id = "plan-games",
        name = "Games",
        apps = listOf(homescapes),
        mergePolicy = MergePolicy.SKIP,
    )

    @Test
    fun encodeDecode_roundTripsFinanceAndSkipPlans() {
        val plans = listOf(finance, skipGames)
        assertEquals(plans, PlanJson.decode(PlanJson.encode(plans)))
    }

    @Test
    fun blank_decodesToEmptyList() {
        assertEquals(emptyList<FolderPlan>(), PlanJson.decode(""))
        assertEquals(emptyList<FolderPlan>(), PlanJson.decode("   "))
    }

    @Test
    fun invalidJson_decodesToEmptyList() {
        assertEquals(emptyList<FolderPlan>(), PlanJson.decode("not json"))
        assertEquals(emptyList<FolderPlan>(), PlanJson.decode("{"))
    }

    @Test
    fun memoryStore_saveThenLoad_equals() {
        runBlocking {
            val store = MemoryPlanStore()
            val plans = listOf(finance, skipGames)
            store.save(plans)
            assertEquals(plans, store.load())
        }
    }
}
