package app.stow

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun applicationId() {
        assertEquals("app.stow", BuildConfig.APPLICATION_ID)
    }
}
