package app.stow

import app.stow.workspace.WorkspaceJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceJsonParserTest {
    @Test
    fun fixture_yieldsFinanceFolderWithCitiAndPaypal() {
        val snapshot = WorkspaceJsonParser.parse(loadFixture())
        val finance = snapshot.folderNamed("Finance")
        assertEquals(setOf("com.citi.citimobile", "com.paypal.android"), finance!!.packages)
        assertTrue(snapshot.verified)
    }

    @Test
    fun fixture_homePackagesContainsChromeCitiPaypalDialer() {
        val snapshot = WorkspaceJsonParser.parse(loadFixture())
        assertEquals(
            setOf(
                "com.android.chrome",
                "com.citi.citimobile",
                "com.paypal.android",
                "com.google.android.dialer",
            ),
            snapshot.homePackages,
        )
    }

    @Test
    fun workspaceWrapper_parsesTheSame() {
        val fixture = loadFixture()
        val wrapped = """{"workspace":$fixture}"""
        assertEquals(WorkspaceJsonParser.parse(fixture), WorkspaceJsonParser.parse(wrapped))
    }

    @Test(expected = IllegalArgumentException::class)
    fun notJson_throwsIllegalArgumentException() {
        WorkspaceJsonParser.parse("not json")
    }

    private fun loadFixture(): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("workspace_fixture.json")
            ?: error("workspace_fixture.json missing")
        return stream.bufferedReader().use { it.readText() }
    }
}
