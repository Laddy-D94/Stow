package app.stow

import app.stow.apply.NodeMatch
import app.stow.apply.WorkspacePark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceParkTest {
    private val screenW = 1344
    private val screenH = 2992
    private val workspace = listOf(
        "com.google.android.apps.nexuslauncher:id/drag_layer",
        "com.google.android.apps.nexuslauncher:id/workspace",
    )
    private val smartspace = workspace + "com.google.android.apps.nexuslauncher:id/smartspace_content"

    private fun appIcon(
        label: String,
        x: Float,
        y: Float,
        width: Int = 248,
        height: Int = 300,
        bottom: Int = (y + height / 2f).toInt(),
        desc: String? = label,
    ) = WorkspacePark.SeenNode(
        label = label,
        width = width,
        height = height,
        bottom = bottom,
        x = x,
        y = y,
        ancestorIds = workspace,
        className = "com.android.launcher3.BubbleTextView",
        text = label,
        desc = desc,
    )

    private fun weatherWidget() = WorkspacePark.SeenNode(
        label = "Weather",
        width = 1200,
        height = 320,
        bottom = 540,
        x = 672f,
        y = 380f,
        ancestorIds = smartspace,
        resourceId = "com.google.android.apps.nexuslauncher:id/smartspace_content",
        className = "com.google.android.systemui.smartspace.SmartspaceView",
        text = "Weather",
        desc = "At a glance",
    )

    private fun weatherChip() = WorkspacePark.SeenNode(
        label = "Weather",
        width = 180,
        height = 80,
        bottom = 360,
        x = 980f,
        y = 320f,
        ancestorIds = smartspace,
        className = "android.widget.TextView",
        text = "Weather",
        desc = "Weather",
    )

    private fun dockIcon(label: String) = appIcon(label, 200f, 2640f, bottom = 2717)

    @Test
    fun otherPageAppIcon_countsAsParked_addToHomeNotRequired() {
        val page1 = listOf(weatherWidget(), weatherChip(), appIcon("Maps", 418.5f, 778.5f))
        val page2 = listOf(
            appIcon("Gmail", 926.5f, 1151.5f, width = 205, height = 335, bottom = 1319, desc = "Gmail has 19 notifications"),
            appIcon("YouTube", 1180f, 1151.5f, width = 204, height = 335, bottom = 1319),
            appIcon("Files", 164.5f, 1524.5f, width = 205, height = 335, bottom = 1692),
            appIcon("Weather", 418.5f, 1524.5f, width = 205, height = 335, bottom = 1692),
            appIcon("Keep Notes", 672.5f, 1524.5f, width = 205, height = 335, bottom = 1692),
        )
        val pages = listOf(page1, page2)
        for (label in listOf("Gmail", "YouTube", "Files", "Weather", "Keep Notes")) {
            assertTrue(label, WorkspacePark.parkedOnAnyPage(label, pages, screenW, screenH))
            assertFalse(label, WorkspacePark.shouldAddToHome(label, pages, screenW, screenH))
        }
        assertTrue(WorkspacePark.parkedOnAnyPage("Maps", pages, screenW, screenH))
        assertFalse(WorkspacePark.parkedOnAnyPage("Weather", listOf(page1), screenW, screenH))
        assertTrue(WorkspacePark.shouldAddToHome("Weather", listOf(page1), screenW, screenH))
    }

    @Test
    fun createPair_formsFromTwoIconsOnOtherPage() {
        val page1 = listOf(weatherWidget(), weatherChip(), appIcon("Maps", 418.5f, 778.5f))
        val page2 = listOf(
            appIcon("Gmail", 926.5f, 1151.5f),
            appIcon("YouTube", 1180f, 1151.5f),
            appIcon("Files", 164.5f, 1524.5f),
            appIcon("Weather", 418.5f, 1524.5f),
            appIcon("Keep Notes", 672.5f, 1524.5f),
        )
        val wanted = listOf("Gmail", "YouTube", "Files", "Weather", "Keep Notes", "Maps")
        assertNull(WorkspacePark.createPair(wanted, listOf(page1), screenW, screenH))
        val pair = WorkspacePark.createPair(wanted, listOf(page1, page2), screenW, screenH)
        assertEquals("Gmail" to "YouTube", pair)
        assertFalse(WorkspacePark.shouldAddToHome("Gmail", listOf(page1, page2), screenW, screenH))
    }

    @Test
    fun widgetIsNotAnApp_createPairNeedsRealIcons() {
        assertFalse(
            NodeMatch.isWorkspaceAppIcon(
                width = 1200,
                height = 320,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = smartspace,
                resourceId = "com.google.android.apps.nexuslauncher:id/smartspace_content",
                className = "com.google.android.systemui.smartspace.SmartspaceView",
                text = "Weather",
                desc = "At a glance",
            ),
        )
        assertTrue(
            NodeMatch.isWorkspaceAppIcon(
                width = 248,
                height = 300,
                screenWidth = screenW,
                screenHeight = screenH,
                ancestorIds = workspace,
                resourceId = null,
                className = "com.android.launcher3.BubbleTextView",
                text = "Weather",
                desc = "Weather",
            ),
        )
    }

    @Test
    fun trulyMissing_stillNeedsAddToHome_andCannotPair() {
        val pages = listOf(listOf(appIcon("Clock", 200f, 900f)))
        assertTrue(WorkspacePark.shouldAddToHome("Photos", pages, screenW, screenH))
        assertFalse(WorkspacePark.parkedOnAnyPage("Photos", pages, screenW, screenH))
        assertNull(
            WorkspacePark.createPair(listOf("Photos", "Gmail"), pages, screenW, screenH),
        )
    }

    @Test
    fun overlappingIcons_cannotFormPair() {
        val page = listOf(
            appIcon("Gmail", 926.5f, 778.5f),
            appIcon("YouTube", 937.5f, 778.5f),
        )
        assertNull(
            WorkspacePark.createPair(listOf("Gmail", "YouTube"), listOf(page), screenW, screenH),
        )
    }

    @Test
    fun dockIconsOnOtherPage_cannotFormPair() {
        val next = listOf(dockIcon("Phone"), dockIcon("Messages"), appIcon("Gmail", 200f, 900f))
        assertNull(
            WorkspacePark.createPair(
                listOf("Phone", "Messages", "Gmail"),
                listOf(emptyList(), next),
                screenW,
                screenH,
            ),
        )
        assertFalse(WorkspacePark.parkedOnAnyPage("Phone", listOf(next), screenW, screenH))
    }

    @Test
    fun singleOtherPageIcon_notEnoughForPair_butCountsAsParked() {
        val pages = listOf(emptyList(), listOf(appIcon("Gmail", 200f, 900f)))
        assertNull(WorkspacePark.createPair(listOf("Gmail", "YouTube"), pages, screenW, screenH))
        assertTrue(WorkspacePark.parkedOnAnyPage("Gmail", pages, screenW, screenH))
        assertTrue(WorkspacePark.shouldAddToHome("YouTube", pages, screenW, screenH))
    }

    @Test
    fun pageScanStopsWhenFingerprintUnchanged() {
        val fp = WorkspacePark.pageFingerprint(listOf("Gmail@10,20,80,90"))
        assertTrue(WorkspacePark.pageScanExhausted(fp, fp))
        assertFalse(
            WorkspacePark.pageScanExhausted(
                fp,
                WorkspacePark.pageFingerprint(listOf("YouTube@10,20,80,90")),
            ),
        )
        assertTrue(
            WorkspacePark.pageChanged(
                fp,
                WorkspacePark.pageFingerprint(listOf("YouTube@10,20,80,90")),
            ),
        )
    }

    @Test
    fun stillWorkspace_afterPageSwipe() {
        assertTrue(
            WorkspacePark.stillWorkspace(
                launcherInFront = true,
                drawerOpen = false,
                hasWorkspaceContainer = true,
                focusedPackage = app.stow.apply.MustangProfile.LAUNCHER,
            ),
        )
        assertTrue(
            WorkspacePark.stillWorkspace(
                launcherInFront = true,
                drawerOpen = false,
                hasWorkspaceContainer = false,
                focusedPackage = app.stow.apply.MustangProfile.LAUNCHER,
                hasParkedIcons = true,
            ),
        )
        assertFalse(
            WorkspacePark.stillWorkspace(
                launcherInFront = true,
                drawerOpen = true,
                hasWorkspaceContainer = true,
                focusedPackage = app.stow.apply.MustangProfile.LAUNCHER,
            ),
        )
        assertFalse(
            WorkspacePark.stillWorkspace(
                launcherInFront = true,
                drawerOpen = false,
                hasWorkspaceContainer = false,
                focusedPackage = "com.google.android.googlequicksearchbox",
            ),
        )
    }

    @Test
    fun discoverFeed_withoutWorkspace_isDiscover() {
        assertTrue(NodeMatch.isDiscoverFeed(listOf("Discover", "For you"), hasWorkspaceContainer = false))
        assertFalse(NodeMatch.isDiscoverFeed(listOf("Discover"), hasWorkspaceContainer = true))
        assertFalse(NodeMatch.isDiscoverFeed(listOf("Gmail", "YouTube"), hasWorkspaceContainer = false))
    }
}
