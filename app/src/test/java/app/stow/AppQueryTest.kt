package app.stow

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.LaunchableApp
import app.stow.planner.AppFilter
import app.stow.planner.AppQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppQueryTest {
    private val paypalByLabel = app("com.other.wallet", "PayPal")
    private val paypalByPackage = app("com.paypal.android", "Wallet")
    private val gmail = app("com.gmail", "Gmail")
    private val games = app("com.games", "Games")
    private val maps = app("com.maps", "Maps")

    @Test
    fun pay_matchesPayPalLabelAndPaypalPackage() {
        assertTrue(AppQuery.matches(paypalByLabel, "pay"))
        assertTrue(AppQuery.matches(paypalByPackage, "pay"))
    }

    @Test
    fun xyz_matchesNeitherLabelNorPackage() {
        assertFalse(AppQuery.matches(paypalByLabel, "xyz"))
        assertFalse(AppQuery.matches(paypalByPackage, "xyz"))
    }

    @Test
    fun blankQuery_matchesAll() {
        val apps = listOf(paypalByLabel, paypalByPackage, gmail, games, maps)
        apps.forEach { assertTrue(AppQuery.matches(it, "")) }
        apps.forEach { assertTrue(AppQuery.matches(it, "   ")) }
    }

    @Test
    fun selectAllMatches_queryG_addsGmailAndGames_leavesMapsUnselected() {
        val selected = AppQuery.selectAllMatches(
            apps = listOf(gmail, games, maps),
            query = "g",
            filter = AppFilter.ALL,
            plannedPackages = emptySet(),
            currentSelection = emptySet(),
        )
        assertEquals(setOf(gmail.component, games.component), selected)
        assertFalse(maps.component in selected)
    }

    @Test
    fun plannedPackages_excludesEditorPlan() {
        val editor = FolderPlan(id = "edit", name = "Edit", apps = listOf(gmail.component))
        val other = FolderPlan(id = "other", name = "Other", apps = listOf(games.component))
        assertEquals(
            setOf("com.games"),
            AppQuery.plannedPackages(listOf(editor, other), excludePlanId = "edit"),
        )
        assertEquals(
            setOf("com.gmail", "com.games"),
            AppQuery.plannedPackages(listOf(editor, other)),
        )
    }

    @Test
    fun notInAnyPlan_hidesPlannedGmail() {
        val filtered = AppQuery.filter(
            apps = listOf(gmail, games, maps),
            query = "",
            filter = AppFilter.NOT_IN_ANY_PLAN,
            plannedPackages = setOf("com.gmail"),
        )
        assertEquals(listOf(games, maps), filtered)
    }

    @Test
    fun onHome_filtersOnHomeScreenFlag() {
        val onHome = app("com.home", "HomeApp", onHomeScreen = true)
        val offHome = app("com.off", "OffApp", onHomeScreen = false)
        val filtered = AppQuery.filter(
            apps = listOf(onHome, offHome),
            query = "",
            filter = AppFilter.ON_HOME,
            plannedPackages = emptySet(),
        )
        assertEquals(listOf(onHome), filtered)
    }

    @Test
    fun notOnHome_filtersOffHomeScreenFlag() {
        val onHome = app("com.home", "HomeApp", onHomeScreen = true)
        val offHome = app("com.off", "OffApp", onHomeScreen = false)
        val filtered = AppQuery.filter(
            apps = listOf(onHome, offHome),
            query = "",
            filter = AppFilter.NOT_ON_HOME,
            plannedPackages = emptySet(),
        )
        assertEquals(listOf(offHome), filtered)
    }

    private fun app(
        packageName: String,
        label: String,
        onHomeScreen: Boolean = false,
    ) = LaunchableApp(
        component = ComponentRef(packageName, "Activity"),
        label = label,
        onHomeScreen = onHomeScreen,
    )
}
