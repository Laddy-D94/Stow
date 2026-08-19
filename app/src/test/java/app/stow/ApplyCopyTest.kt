package app.stow

import app.stow.apply.ApplyCopy
import org.junit.Assert.assertEquals
import org.junit.Test

class ApplyCopyTest {
    @Test
    fun overlay_finance_3_of_12() {
        assertEquals(
            "Stow is creating Finance (3 of 12). Tap to cancel.",
            ApplyCopy.overlay("Finance", 3, 12),
        )
    }
}
