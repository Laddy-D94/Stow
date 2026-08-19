package app.stow

import app.stow.workspace.WorkspaceReaderGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceReaderGateTest {
    @Test
    fun validFixture_verifiedFinanceFolder() {
        val snapshot = WorkspaceReaderGate.fromCommandOutput(loadFixture())
        assertTrue(snapshot.verified)
        val finance = snapshot.folderNamed("Finance")
        assertEquals(setOf("com.citi.citimobile", "com.paypal.android"), finance!!.packages)
    }

    @Test
    fun appFunctionException_unverified() {
        val snapshot = WorkspaceReaderGate.fromCommandOutput(
            "Error executing app function: AppFunctionException",
        )
        assertFalse(snapshot.verified)
    }

    @Test
    fun emptyString_unverified() {
        val snapshot = WorkspaceReaderGate.fromCommandOutput("")
        assertFalse(snapshot.verified)
    }

    private fun loadFixture(): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("workspace_fixture.json")
            ?: error("workspace_fixture.json missing")
        return stream.bufferedReader().use { it.readText() }
    }
}
