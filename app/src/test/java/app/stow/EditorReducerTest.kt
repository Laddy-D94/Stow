package app.stow

import app.stow.model.ComponentRef
import app.stow.model.LaunchableApp
import app.stow.model.MergePolicy
import app.stow.planner.EditorReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorReducerTest {
    private val a = ComponentRef("com.a", "A")
    private val b = ComponentRef("com.b", "B")
    private val c = ComponentRef("com.c", "C")

    @Test
    fun save_invalidName_returnsNull() {
        val catalog = listOf(app(b), app(a), app(c))
        assertNull(
            EditorReducer.save(
                id = "plan-1",
                name = "",
                selected = setOf(a, b),
                catalog = catalog,
                templateId = null,
                policy = MergePolicy.MERGE,
            ),
        )
        assertNull(
            EditorReducer.save(
                id = "plan-1",
                name = "Unnamed folder",
                selected = setOf(a, b),
                catalog = catalog,
                templateId = null,
                policy = MergePolicy.MERGE,
            ),
        )
    }

    @Test
    fun save_validName_keepsCatalogOrder() {
        val catalog = listOf(app(b), app(a), app(c))
        val plan = EditorReducer.save(
            id = "plan-1",
            name = "Finance",
            selected = setOf(a, b),
            catalog = catalog,
            templateId = null,
            policy = MergePolicy.MERGE,
        )
        assertEquals(listOf(b, a), plan!!.apps)
        assertEquals("Finance", plan.name)
        assertEquals("plan-1", plan.id)
    }

    private fun app(ref: ComponentRef) = LaunchableApp(component = ref, label = ref.activityName)
}
