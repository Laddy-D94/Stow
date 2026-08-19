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

    @Test
    fun searchAppsHint_isDrawerSearch() {
        assertTrue(NodeMatch.isDrawerSearch(text = null, desc = null, hint = "Search apps"))
        assertTrue(NodeMatch.isDrawerSearch(text = "Search", desc = null, hint = null))
    }

    @Test
    fun chrome_isNotDrawerSearch() {
        assertFalse(NodeMatch.isDrawerSearch(text = "Chrome", desc = null, hint = null))
    }

    @Test
    fun letterA_isAzIndex() {
        assertTrue(NodeMatch.isAzIndex("A"))
        assertTrue(NodeMatch.isAzIndex("Z"))
        assertFalse(NodeMatch.isAzIndex("Chrome"))
        assertFalse(NodeMatch.isAzIndex(""))
        assertFalse(NodeMatch.isAzIndex(null))
    }

    @Test
    fun addToHomeScreen_isAddToHome() {
        assertTrue(NodeMatch.isAddToHome("Add to Home screen", null))
        assertTrue(NodeMatch.isAddToHome(null, "Add to home"))
        assertFalse(NodeMatch.isAddToHome("App info", "Widgets"))
    }

    @Test
    fun folderDesc_isGenericFolder() {
        assertTrue(NodeMatch.isGenericFolder(null, "Folder: Chrome"))
        assertTrue(NodeMatch.isGenericFolder("Folder", null))
        assertFalse(NodeMatch.isGenericFolder("Chrome", null))
    }

    @Test
    fun homeQsb_bottom_withoutAz_isNotAllApps() {
        assertFalse(
            NodeMatch.isAllAppsDrawer(
                hasSearch = true,
                searchNearTop = false,
                hasAzIndex = false,
            ),
        )
    }

    @Test
    fun allAppsSearch_atTop_isAllApps() {
        assertTrue(
            NodeMatch.isAllAppsDrawer(
                hasSearch = true,
                searchNearTop = true,
                hasAzIndex = false,
            ),
        )
    }

    @Test
    fun searchPlusAz_isAllApps() {
        assertTrue(
            NodeMatch.isAllAppsDrawer(
                hasSearch = true,
                searchNearTop = false,
                hasAzIndex = true,
            ),
        )
    }

    @Test
    fun azAlone_isNotAllApps() {
        assertFalse(
            NodeMatch.isAllAppsDrawer(
                hasSearch = false,
                searchNearTop = false,
                hasAzIndex = true,
            ),
        )
    }

    @Test
    fun noSearch_top_isNotAllApps() {
        assertFalse(
            NodeMatch.isAllAppsDrawer(
                hasSearch = false,
                searchNearTop = true,
                hasAzIndex = false,
            ),
        )
    }
}
