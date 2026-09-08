package app.stow

import app.stow.apply.NodeMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertTrue(NodeMatch.isAddToHome("Add to home screen", null))
        assertTrue(NodeMatch.isAddToHome(null, "Add to home"))
        assertTrue(NodeMatch.isAddToHome(null, "+ Add to Home screen"))
        assertFalse(NodeMatch.isAddToHome("App info", "Widgets"))
    }

    @Test
    fun popupAndPin_ids() {
        assertTrue(NodeMatch.isPopupContainer("com.google.android.apps.nexuslauncher:id/popup_container"))
        assertTrue(NodeMatch.isSystemShortcut("com.google.android.apps.nexuslauncher:id/system_shortcut"))
        assertTrue(NodeMatch.isDeepShortcutPin("com.google.android.apps.nexuslauncher:id/deep_shortcut_add_button"))
        assertFalse(NodeMatch.isDeepShortcutPin("com.google.android.apps.nexuslauncher:id/system_shortcut"))
        assertFalse(NodeMatch.isPopupContainer("com.google.android.apps.nexuslauncher:id/workspace"))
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

    @Test
    fun editName_isNameField() {
        assertTrue(NodeMatch.isNameField(text = "Edit Name", hint = "Edit Name"))
        assertTrue(NodeMatch.isFolderNameField("com.google.android.apps.nexuslauncher:id/folder_name"))
        assertFalse(NodeMatch.isFolderNameField("com.google.android.apps.nexuslauncher:id/workspace"))
    }

    @Test
    fun workspaceAndAllApps_ids() {
        assertTrue(NodeMatch.isDragLayer("com.google.android.apps.nexuslauncher:id/drag_layer"))
        assertFalse(NodeMatch.isDragLayer("com.google.android.apps.nexuslauncher:id/workspace"))
        assertTrue(NodeMatch.isWorkspaceContainer("com.google.android.apps.nexuslauncher:id/workspace"))
        assertTrue(NodeMatch.isWorkspaceContainer("com.google.android.apps.nexuslauncher:id/hotseat"))
        assertFalse(NodeMatch.isWorkspaceContainer("com.google.android.apps.nexuslauncher:id/search_container_workspace"))
        assertTrue(NodeMatch.isAllAppsContainer("com.google.android.apps.nexuslauncher:id/apps_list_view"))
        assertTrue(NodeMatch.isAllAppsContainer("com.google.android.apps.nexuslauncher:id/apps_view"))
        assertTrue(NodeMatch.isAllAppsContainer("com.google.android.apps.nexuslauncher:id/search_container_all_apps"))
        assertFalse(NodeMatch.isAllAppsContainer("com.google.android.apps.nexuslauncher:id/search_container_workspace"))
        assertFalse(NodeMatch.isAllAppsContainer("com.google.android.apps.nexuslauncher:id/workspace"))
    }

    @Test
    fun parkedOnWorkspace_requiresWorkspaceNotAllApps() {
        val workspace = "com.google.android.apps.nexuslauncher:id/workspace"
        val hotseat = "com.google.android.apps.nexuslauncher:id/hotseat"
        val apps = "com.google.android.apps.nexuslauncher:id/apps_list_view"
        val drag = "com.google.android.apps.nexuslauncher:id/drag_layer"
        assertTrue(NodeMatch.isParkedOnWorkspace(listOf(drag, workspace)))
        assertTrue(NodeMatch.isParkedOnWorkspace(listOf(drag, hotseat)))
        assertFalse(NodeMatch.isParkedOnWorkspace(listOf(drag, apps)))
        assertFalse(NodeMatch.isParkedOnWorkspace(listOf(drag, workspace, apps)))
        assertFalse(NodeMatch.isParkedOnWorkspace(listOf(drag)))
        assertFalse(NodeMatch.isParkedOnWorkspace(emptyList()))
        assertFalse(NodeMatch.isParkedOnWorkspace(emptyList(), allAppsClosed = false))
        assertTrue(NodeMatch.isParkedOnWorkspace(emptyList(), allAppsClosed = true))
        assertFalse(NodeMatch.isParkedOnWorkspace(listOf(apps), allAppsClosed = true))
        assertTrue(NodeMatch.isParkedOnWorkspace(listOf(drag, workspace), allAppsClosed = false))
    }

    @Test
    fun createPair_mustBeFarApart() {
        assertTrue(NodeMatch.iconsFarEnough(100f, 100f, 500f, 100f, minPx = 240))
        assertFalse(NodeMatch.iconsFarEnough(926.5f, 778.5f, 937.5f, 778.5f, minPx = 240))
        assertFalse(NodeMatch.iconsFarEnough(0f, 0f, 10f, 10f, minPx = 240))
    }

    @Test
    fun dockBand_isBelowWorkspaceGrid() {
        // mustang 1344x2992: dock Google [824,2103] wait no — dock row ~2565-2717.
        assertTrue(NodeMatch.isDockBand(bottom = 2717, screenHeight = 2992))
        assertTrue(NodeMatch.isDockBand(bottom = 2936, screenHeight = 2992))
        assertFalse(NodeMatch.isDockBand(bottom = 2065, screenHeight = 2992))
        assertFalse(NodeMatch.isDockBand(bottom = 1319, screenHeight = 2992))
        assertFalse(NodeMatch.isDockBand(bottom = 2717, screenHeight = 0))
    }

    @Test
    fun createdWorkspaceFolder_skipsDockAndPrefersTwoItems() {
        val h = 2992
        // Leftover dock Tools 2-item must never be a rename target.
        assertEquals(
            null,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: Tools, 2 items",
                text = null,
                bottom = 2717,
                screenHeight = h,
            ),
        )
        assertEquals(
            null,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: AI Box, 4 or more items",
                text = null,
                bottom = 2936,
                screenHeight = h,
            ),
        )
        assertEquals(
            0,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: Unnamed folder, 2 items",
                text = null,
                bottom = 1319,
                screenHeight = h,
            ),
        )
        assertEquals(
            0,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: Tools, 2 items",
                text = null,
                bottom = 1319,
                screenHeight = h,
            ),
        )
        assertEquals(
            1,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: Unnamed folder",
                text = null,
                bottom = 1319,
                screenHeight = h,
            ),
        )
        assertEquals(
            2,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Folder: Google, 4 or more items",
                text = null,
                bottom = 2065,
                screenHeight = h,
            ),
        )
        assertEquals(
            null,
            NodeMatch.createdWorkspaceFolderRank(
                desc = "Chrome",
                text = null,
                bottom = 1319,
                screenHeight = h,
            ),
        )
    }

    @Test
    fun workspaceFolderVisible_falseWhenOnlyDock() {
        val h = 2992
        assertFalse(NodeMatch.workspaceFolderVisible(listOf(2717, 2936), h))
        assertTrue(NodeMatch.workspaceFolderVisible(listOf(2717, 1319), h))
        assertTrue(NodeMatch.workspaceFolderVisible(listOf(1319), h))
        assertFalse(NodeMatch.workspaceFolderVisible(emptyList(), h))
    }

    @Test
    fun pixelFolderDesc_isNamedFolder() {
        assertTrue(NodeMatch.isNamedFolder("Folder: StowTest, 2 items", "StowTest"))
        assertTrue(NodeMatch.isNamedFolder("Folder: StowTest", "StowTest"))
        assertTrue(NodeMatch.isNamedFolder("Folder: Bank, 4 or more items", "Bank"))
        assertFalse(NodeMatch.isNamedFolder("Folder: Unnamed folder, 2 items", "StowTest"))
        assertFalse(NodeMatch.isNamedFolder("Folder: Stow Testing, 2 items", "Stow"))
        assertFalse(NodeMatch.isNamedFolder("Chrome", "StowTest"))
        assertFalse(NodeMatch.isNamedFolder(null, "StowTest"))
    }

    @Test
    fun searchWebAndMore_isDrawerSearch() {
        assertTrue(NodeMatch.isDrawerSearch(text = "Search web and more", desc = null, hint = "Search web and more"))
    }

    @Test
    fun scrimTaps_preferUpperBandNotIconRow() {
        val taps = NodeMatch.scrimTaps(
            fieldLeft = 798,
            fieldTop = 659,
            fieldBottom = 791,
            screenWidth = 1344,
            screenHeight = 2992,
        )
        assertTrue(taps.contains(672 to 260))
        assertTrue(taps.contains(80 to 900))
        assertTrue(taps.none { kotlin.math.abs(it.second - 518) < 40 })
        assertTrue(taps.none { it.second in 659..791 })
    }

    @Test
    fun scrimOutside_lowerSheet_tapsJustAbove() {
        // Bank folder on mustang: content 80,1298-725,2129 plus name below.
        val tap = NodeMatch.scrimTapOutsideSheet(
            sheetLeft = 80,
            sheetTop = 1298,
            sheetRight = 725,
            sheetBottom = 2261,
            screenWidth = 1344,
            screenHeight = 2992,
        )
        assertTrue(tap.second in 700..1298)
        assertTrue(tap.first in 80..725)
    }

    @Test
    fun scrimOutside_topRowSheet_tapsBesideNotOnIcons() {
        // StowTest create: name field Rect(798, 659 - 1157, 791)
        val tap = NodeMatch.scrimTapOutsideSheet(
            sheetLeft = 798,
            sheetTop = 659,
            sheetRight = 1157,
            sheetBottom = 1500,
            screenWidth = 1344,
            screenHeight = 2992,
        )
        assertTrue(tap.first >= 1157)
        assertTrue(tap.second !in 659..791 || tap.first !in 798..1157)
        assertTrue(kotlin.math.abs(tap.second - 518) >= 40 || tap.first >= 1157)
    }

    @Test
    fun moveItem_isMoveItem() {
        assertTrue(NodeMatch.isMoveItem("Move item"))
        assertTrue(NodeMatch.isMoveItem("Move Item"))
        assertFalse(NodeMatch.isMoveItem("Move to home screen"))
        assertFalse(NodeMatch.isMoveItem("Chrome"))
        assertFalse(NodeMatch.isMoveItem(null))
    }

    @Test
    fun createFolderWith_matchesOtherLabel() {
        assertTrue(NodeMatch.isCreateFolderWith("Create folder with: Settings", "Settings"))
        assertTrue(NodeMatch.isCreateFolderWith("Create folder with Settings", "Settings"))
        assertTrue(NodeMatch.isCreateFolderWith("Create folder with: Chrome", "Chrome"))
        assertFalse(NodeMatch.isCreateFolderWith("Create folder with: Chrome", "Settings"))
        assertFalse(NodeMatch.isCreateFolderWith("Add to folder: StowTest", "Settings"))
        assertFalse(NodeMatch.isCreateFolderWith(null, "Settings"))
        assertFalse(NodeMatch.isCreateFolderWith("Create folder with: Settings", ""))
    }

    @Test
    fun gboardDoneKey_isImeDone() {
        assertTrue(
            NodeMatch.isImeDone(
                resourceId = "com.google.android.inputmethod.latin:id/key_pos_ime_action",
                desc = "Done",
                packageName = "com.google.android.inputmethod.latin",
            ),
        )
        assertTrue(
            NodeMatch.isImeDone(
                resourceId = null,
                desc = "Done",
                packageName = "com.google.android.inputmethod.latin",
            ),
        )
    }

    @Test
    fun imeBackAndLauncherDone_areNotImeDone() {
        assertFalse(
            NodeMatch.isImeDone(
                resourceId = "com.google.android.inputmethod.latin:id/input_method_nav_back",
                desc = "Back",
                packageName = "com.google.android.inputmethod.latin",
            ),
        )
        assertFalse(
            NodeMatch.isImeDone(
                resourceId = null,
                desc = "Done",
                packageName = "com.google.android.apps.nexuslauncher",
            ),
        )
        assertFalse(
            NodeMatch.isImeDone(
                resourceId = "com.google.android.inputmethod.latin:id/key_pos_del",
                desc = "Delete",
                packageName = "com.google.android.inputmethod.latin",
            ),
        )
        assertFalse(NodeMatch.isImeDone(null, "Done", null))
    }

    @Test
    fun addToNamedFolder_rejectsUnnamedWithApp() {
        assertTrue(NodeMatch.isAddToNamedFolder("Add to folder: StowTest", "StowTest"))
        assertTrue(NodeMatch.isAddToNamedFolder("Add to folder: Bank", "Bank"))
        assertTrue(
            NodeMatch.isAddToNamedFolder(
                "Add to StowTest folder. Row 3, column 2 in Home screen 1 of 1",
                "StowTest",
            ),
        )
        assertFalse(
            NodeMatch.isAddToNamedFolder(
                "Add to Google folder. Row 6, column 4 in Home screen 1 of 1",
                "StowTest",
            ),
        )
        assertFalse(NodeMatch.isAddToNamedFolder("Add to folder with Chrome", "StowTest"))
        assertFalse(NodeMatch.isAddToNamedFolder("Add to folder with Settings", "Settings"))
        assertFalse(NodeMatch.isAddToNamedFolder("Add to folder: Bank", "StowTest"))
        assertFalse(NodeMatch.isAddToNamedFolder("Create folder with: Settings", "StowTest"))
        assertFalse(NodeMatch.isAddToNamedFolder(null, "StowTest"))
    }

    @Test
    fun moveItemDrop_namedFolderOrAddToFolderLabel() {
        assertTrue(
            NodeMatch.isAddToFolderDrop(null, "Folder: StowTest, 2 items", "StowTest"),
        )
        assertTrue(
            NodeMatch.isAddToFolderDrop("Add to folder: StowTest", null, "StowTest"),
        )
        assertFalse(
            NodeMatch.isAddToFolderDrop(null, "Folder: Bank, 4 or more items", "StowTest"),
        )
        assertFalse(
            NodeMatch.isAddToFolderDrop("Add to folder with Chrome", null, "StowTest"),
        )
        assertFalse(NodeMatch.isAddToFolderDrop("Calculator", "Calculator", "StowTest"))
        assertTrue(
            NodeMatch.isAddToFolderDrop(
                text = "StowTest",
                desc = null,
                folderName = "StowTest",
                resourceId = "com.google.android.apps.nexuslauncher:id/folder_icon_name",
            ),
        )
        assertTrue(
            NodeMatch.isAddToFolderDrop(
                text = "StowTest",
                desc = null,
                folderName = "StowTest",
                resourceId = null,
            ),
        )
        assertTrue(
            NodeMatch.isFolderIconName("com.google.android.apps.nexuslauncher:id/folder_icon_name"),
        )
        assertFalse(
            NodeMatch.isFolderIconName("com.google.android.apps.nexuslauncher:id/folder_name"),
        )
    }

    @Test
    fun folderContentLabel_skipsSheetTitle() {
        assertEquals("Chrome", NodeMatch.folderContentLabel("Chrome", "Chrome", "StowTest"))
        assertEquals("Calculator", NodeMatch.folderContentLabel("Calculator", null, "StowTest"))
        assertEquals(null, NodeMatch.folderContentLabel("StowTest", null, "StowTest"))
        assertEquals(null, NodeMatch.folderContentLabel(null, "Folder: StowTest, 2 items", "StowTest"))
        assertEquals(null, NodeMatch.folderContentLabel(null, null, "StowTest"))
    }

    @Test
    fun folderContentLabel_skipsMagnificationAndNotificationJunk() {
        assertEquals(
            null,
            NodeMatch.folderContentLabel("Tap a feature to start using it:", null, "StowTest"),
        )
        assertEquals(null, NodeMatch.folderContentLabel("Magnification", null, "StowTest"))
        assertEquals(
            null,
            NodeMatch.folderContentLabel("44816 from Messages and 5 more", null, "StowTest"),
        )
        assertEquals("Settings", NodeMatch.folderContentLabel("Settings", null, "StowTest"))
        assertEquals("VLC", NodeMatch.folderContentLabel("VLC", null, "StowTest"))
        assertEquals("Discord", NodeMatch.folderContentLabel("Discord", null, "StowTest"))
        assertEquals("Messages", NodeMatch.folderContentLabel("Messages", null, "StowTest"))
    }

    @Test
    fun overlayChrome_isSystemUiOrAccessibility_notLauncher() {
        assertTrue(NodeMatch.isLauncherPackage("com.google.android.apps.nexuslauncher"))
        assertFalse(NodeMatch.isOverlayChromePackage("com.google.android.apps.nexuslauncher"))
        assertTrue(NodeMatch.isOverlayChromePackage("com.android.systemui"))
        assertTrue(NodeMatch.isOverlayChromePackage("com.android.settings"))
        assertTrue(NodeMatch.isOverlayChromePackage("com.google.android.marvin.talkback"))
        assertTrue(NodeMatch.isOverlayChromePackage("com.google.android.accessibility.switchaccess"))
        assertFalse(NodeMatch.isOverlayChromePackage(null))
        assertFalse(NodeMatch.isOverlayChromePackage("com.android.chrome"))
        assertFalse(NodeMatch.isOverlayChromePackage("app.stow"))
    }

    @Test
    fun stowConfirm_isSelfOverlay_notChrome() {
        assertTrue(NodeMatch.isSelfOverlayPackage("app.stow"))
        assertTrue(NodeMatch.isSelfOverlayPackage("app.stow.debug"))
        assertTrue(NodeMatch.isIgnoredLauncherReadPackage("app.stow"))
        assertTrue(NodeMatch.isIgnoredLauncherReadPackage("com.android.systemui"))
        assertFalse(NodeMatch.isSelfOverlayPackage("com.google.android.apps.nexuslauncher"))
        assertFalse(NodeMatch.isSelfOverlayPackage(null))
        assertFalse(NodeMatch.isIgnoredLauncherReadPackage("com.google.android.apps.nexuslauncher"))
        assertFalse(NodeMatch.isIgnoredLauncherReadPackage("com.android.chrome"))
    }

    @Test
    fun confirmOverFolder_dumpPrefersLauncher_notSheetBlind() {
        val windows = listOf(
            "app.stow",
            "com.android.systemui",
            "com.google.android.apps.nexuslauncher",
            "com.google.android.inputmethod.latin",
        )
        assertEquals(
            listOf(
                "com.google.android.apps.nexuslauncher",
                "com.google.android.inputmethod.latin",
            ),
            NodeMatch.dumpPackagesForLauncherRead(windows),
        )
        assertTrue(
            NodeMatch.isLauncherFolderSheet(
                packageName = "com.google.android.apps.nexuslauncher",
                resourceId = "com.google.android.apps.nexuslauncher:id/folder_content",
                planName = "WhatsApp",
                launcherWindowPresent = true,
            ),
        )
        assertFalse(
            NodeMatch.isLauncherFolderSheet(
                packageName = "app.stow",
                resourceId = null,
                className = "android.widget.Button",
                text = "Confirm",
                planName = "WhatsApp",
                launcherWindowPresent = true,
            ),
        )
        assertFalse(
            NodeMatch.isLauncherFolderSheet(
                packageName = "app.stow",
                resourceId = null,
                className = "android.widget.TextView",
                text = "WhatsApp — merge 1 new (had 3)",
                planName = "WhatsApp",
                launcherWindowPresent = true,
            ),
        )
    }

    @Test
    fun confirmOnly_dumpIsNotFolderSheet() {
        assertEquals(emptyList<String?>(), NodeMatch.dumpPackagesForLauncherRead(listOf("app.stow")))
        assertFalse(NodeMatch.keepDumpWindowForLauncherRead("app.stow", launcherWindowPresent = false))
        assertFalse(
            NodeMatch.isLauncherFolderSheet(
                packageName = "app.stow",
                resourceId = null,
                className = "android.widget.Button",
                text = "Confirm",
                planName = "WhatsApp",
                launcherWindowPresent = false,
            ),
        )
        assertFalse(
            NodeMatch.isLauncherFolderSheet(
                packageName = "app.stow",
                resourceId = null,
                className = "android.widget.EditText",
                text = "WhatsApp",
                editable = true,
                planName = "WhatsApp",
                launcherWindowPresent = false,
            ),
        )
    }

    @Test
    fun junkFolderMemberLabel_matchesMustangOverlayPoison() {
        assertTrue(NodeMatch.isJunkFolderMemberLabel("Magnification"))
        assertTrue(NodeMatch.isJunkFolderMemberLabel("Tap a feature to start using it:"))
        assertTrue(NodeMatch.isJunkFolderMemberLabel("44816 from Messages and 5 more"))
        assertFalse(NodeMatch.isJunkFolderMemberLabel("Messages"))
        assertFalse(NodeMatch.isJunkFolderMemberLabel("Chrome"))
        assertFalse(NodeMatch.isJunkFolderMemberLabel("Calculator"))
        assertFalse(NodeMatch.isJunkFolderMemberLabel(null))
    }

    @Test
    fun magnificationOverlayLabel_isTutorialOnly_notNotificationOrMagWord() {
        assertTrue(NodeMatch.isMagnificationOverlayLabel("Tap a feature to start using it:"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel("Accessibility button"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel("Accessibility button, double tap to activate"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel("Magnification"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel("44816 from Messages and 5 more"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel("Messages"))
        assertFalse(NodeMatch.isMagnificationOverlayLabel(null))
        assertTrue(NodeMatch.isJunkFolderMemberLabel("Accessibility button"))
        assertFalse(
            NodeMatch.isActionableMagnificationTutorial(
                text = "Tap a feature to start using it:",
                desc = null,
                packageName = "com.google.android.apps.nexuslauncher",
            ),
        )
        assertFalse(
            NodeMatch.isActionableMagnificationTutorial(
                text = "Tap a feature to start using it:",
                desc = null,
                packageName = null,
            ),
        )
        assertTrue(
            NodeMatch.isActionableMagnificationTutorial(
                text = "Tap a feature to start using it:",
                desc = null,
                packageName = "com.android.settings",
            ),
        )
    }

    @Test
    fun renamedFolderEdit_withoutHint_isFolderNameEdit() {
        assertTrue(
            NodeMatch.isFolderNameEdit(
                className = "android.widget.EditText",
                resourceId = null,
                text = "StowTest",
                hint = null,
                editable = true,
                planName = "StowTest",
            ),
        )
        assertFalse(
            NodeMatch.isFolderNameEdit(
                className = "android.widget.EditText",
                resourceId = null,
                text = "Search web and more",
                hint = null,
                editable = true,
                planName = "StowTest",
            ),
        )
        assertFalse(
            NodeMatch.isFolderNameEdit(
                className = "android.widget.TextView",
                resourceId = null,
                text = "StowTest",
                hint = null,
                editable = false,
                planName = "StowTest",
            ),
        )
    }

    @Test
    fun weatherWidget_isNotWorkspaceAppIcon() {
        val workspace = listOf(
            "com.google.android.apps.nexuslauncher:id/drag_layer",
            "com.google.android.apps.nexuslauncher:id/workspace",
        )
        val smartspace = workspace + listOf(
            "com.google.android.apps.nexuslauncher:id/search_container_workspace",
            "com.google.android.apps.nexuslauncher:id/bc_smartspace_view",
        )
        val screenW = 1344
        val screenH = 2992
        // StowMid page-2 Weather app icon [316,1357][521,1692]
        assertTrue(
            NodeMatch.isWorkspaceAppIcon(
                width = 205,
                height = 335,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = workspace,
                resourceId = null,
                className = "android.widget.TextView",
                text = "Weather",
                desc = "Weather",
            ),
        )
        // At a glance card [62,282][1282,528] -- not an app
        assertFalse(
            NodeMatch.isWorkspaceAppIcon(
                width = 1220,
                height = 246,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = smartspace,
                resourceId = "com.google.android.apps.nexuslauncher:id/smartspace_card_pager",
                className = "androidx.viewpager.widget.ViewPager",
                text = null,
                desc = "At a glance",
            ),
        )
        // At a glance temp chip [97,396][215,471]
        assertFalse(
            NodeMatch.isWorkspaceAppIcon(
                width = 118,
                height = 75,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = smartspace,
                resourceId = "com.google.android.apps.nexuslauncher:id/subtitle_text",
                className = "android.widget.TextView",
                text = "82°F",
                desc = "Partly cloudy night, 82°F",
            ),
        )
        assertFalse(
            NodeMatch.isWorkspaceAppIcon(
                width = 1220,
                height = 335,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = workspace,
                resourceId = null,
                className = "com.android.launcher3.widget.LauncherAppWidgetHostView",
                text = null,
                desc = "Now Playing",
            ),
        )
        assertTrue(NodeMatch.isWidgetContainer("com.google.android.apps.nexuslauncher:id/bc_smartspace_view"))
        assertTrue(NodeMatch.isWidgetLabel(null, "At a glance"))
        assertTrue(NodeMatch.isWidgetClass("com.android.launcher3.widget.LauncherAppWidgetHostView"))
        assertTrue(NodeMatch.isAppIconSize(205, 335, screenW, screenH))
        assertFalse(NodeMatch.isAppIconSize(1220, 246, screenW, screenH))
        assertFalse(NodeMatch.isAppIconSize(118, 75, screenW, screenH))
    }

    @Test
    fun workspacePage_parsesHomeScreenTalkBack() {
        assertEquals(
            2 to 3,
            NodeMatch.workspacePage(null, "Gmail. Row 1, column 1 in Home screen 2 of 3"),
        )
        assertEquals(1 to 1, NodeMatch.workspacePage("Home screen 1 of 1", null))
        assertNull(NodeMatch.workspacePage("Gmail", "Gmail"))
    }
}
