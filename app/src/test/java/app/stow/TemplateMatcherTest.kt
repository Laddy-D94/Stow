package app.stow

import app.stow.model.AppCategory
import app.stow.model.ComponentRef
import app.stow.model.LaunchableApp
import app.stow.model.TemplateId
import app.stow.planner.AllowlistParser
import app.stow.planner.TemplateMatcher
import app.stow.planner.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TemplateMatcherTest {
    private val googleExtra = setOf("com.android.vending")
    private val finance = setOf("com.paypal.android")

    private val matcher = TemplateMatcher(
        googleExtraPackages = googleExtra,
        financePackages = finance,
    )

    @Test
    fun games_returnsOnlyGameCategory() {
        val game = app("com.nintendo.zara", "Zelda", category = AppCategory.GAME)
        val social = app("com.twitter.android", "X", category = AppCategory.SOCIAL)
        val undefined = app("com.other.app", "Other")
        val matched = matcher.match(TemplateId.GAMES, listOf(game, social, undefined))
        assertEquals(listOf(game), matched)
    }

    @Test
    fun google_matchesComGoogleAndExtra_notPaypal() {
        val gmail = app("com.google.android.gm", "Gmail")
        val playStore = app("com.android.vending", "Play Store")
        val paypal = app("com.paypal.android", "PayPal")
        val matched = matcher.match(TemplateId.GOOGLE, listOf(gmail, playStore, paypal))
        assertEquals(listOf(gmail, playStore), matched)
    }

    @Test
    fun finance_matchesOnlyInjectedSet() {
        val paypal = app("com.paypal.android", "PayPal")
        val cash = app("com.squareup.cash", "Cash App")
        val matched = matcher.match(TemplateId.FINANCE, listOf(paypal, cash))
        assertEquals(listOf(paypal), matched)
    }

    @Test
    fun other_excludesGoogleUndefinedAndFinance() {
        val googleUndefined = app("com.google.android.apps.foo", "Foo")
        val financeApp = app("com.paypal.android", "PayPal")
        val leftover = app("com.random.app", "Random")
        val categorized = app("com.game", "Game", category = AppCategory.GAME)
        val matched = matcher.match(
            TemplateId.OTHER,
            listOf(googleUndefined, financeApp, leftover, categorized),
        )
        assertEquals(listOf(leftover), matched)
    }

    @Test
    fun visibleTemplates_omitsMostUsedWhenUsageStatsUnavailable() {
        val visible = matcher.visibleTemplates()
        assertFalse(visible.any { it.id == TemplateId.MOST_USED })
        assertEquals(Templates.all.filter { it.id != TemplateId.MOST_USED }, visible)
    }

    @Test
    fun mostUsed_returnsTop2ByUsageCount_dropsZeros() {
        val usageMatcher = TemplateMatcher(
            googleExtraPackages = emptySet(),
            financePackages = emptySet(),
            mostUsedLimit = 2,
            usageStatsAvailable = true,
        )
        val high = app("com.a", "A", usageCount = 10)
        val mid = app("com.b", "B", usageCount = 5)
        val low = app("com.c", "C", usageCount = 1)
        val zero = app("com.d", "D", usageCount = 0)
        val matched = usageMatcher.match(TemplateId.MOST_USED, listOf(zero, mid, high, low))
        assertEquals(listOf(high, mid), matched)
    }

    @Test
    fun allowlistParser_skipsCommentsAndBlanks() {
        val raw = """
            # comment

            com.android.vending

            com.android.chrome
        """.trimIndent()
        assertEquals(
            setOf("com.android.vending", "com.android.chrome"),
            AllowlistParser.parse(raw),
        )
    }

    private fun app(
        packageName: String,
        label: String,
        category: AppCategory = AppCategory.UNDEFINED,
        usageCount: Long = 0,
    ) = LaunchableApp(
        component = ComponentRef(packageName, "Activity"),
        label = label,
        category = category,
        usageCount = usageCount,
    )
}
