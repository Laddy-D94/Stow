package app.stow

import app.stow.apply.NodeMatch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeMatchTest {
    @Test
    fun folderNameHint_isNameField() {
        assertTrue(NodeMatch.isNameField(text = null, hint = "Folder name"))
    }

    @Test
    fun add_isAdd() {
        assertTrue(NodeMatch.isAdd("Add"))
    }

    @Test
    fun settings_isNoneOfThem() {
        assertFalse(NodeMatch.isNameField("Settings", null))
        assertFalse(NodeMatch.isNameField(null, "Settings"))
        assertFalse(NodeMatch.isAdd("Settings"))
        assertFalse(NodeMatch.isCreateFolder("Settings"))
    }
}
