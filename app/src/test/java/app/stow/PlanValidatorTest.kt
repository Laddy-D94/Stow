package app.stow

import app.stow.planner.PlanValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlanValidatorTest {
    @Test
    fun blank_returnsNull() {
        assertNull(PlanValidator.normalizeName(""))
    }

    @Test
    fun whitespace_returnsNull() {
        assertNull(PlanValidator.normalizeName("   "))
    }

    @Test
    fun unnamedFolder_returnsNull() {
        assertNull(PlanValidator.normalizeName("Unnamed folder"))
    }

    @Test
    fun unnamedFolderWithWhitespace_returnsNull() {
        assertNull(PlanValidator.normalizeName(" unnamed folder "))
    }

    @Test
    fun finance_trimmedEqualsFinance() {
        assertEquals("Finance", PlanValidator.normalizeName("Finance"))
    }

    @Test
    fun gamesWithPadding_trimmedEqualsGames() {
        assertEquals("Games", PlanValidator.normalizeName("  Games  "))
    }
}
