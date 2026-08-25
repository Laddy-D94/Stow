package app.stow.apply

/**
 * CREATE park across Pixel home pages. An icon already on another
 * workspace page is parked -- do not Add-to-home, swipe to it.
 * Pair two such icons on the same page. Dock-band and widgets
 * (At a Glance / Weather card) stay out.
 */
object WorkspacePark {
    data class SeenNode(
        val label: String,
        val width: Int,
        val height: Int,
        val bottom: Int,
        val x: Float,
        val y: Float,
        val ancestorIds: List<String?> = emptyList(),
        val resourceId: String? = null,
        val className: String? = null,
        val text: String? = null,
        val desc: String? = null,
    )

    data class ParkedIcon(
        val label: String,
        val x: Float,
        val y: Float,
        val bottom: Int,
    )

    data class CreatePair(
        val pageIndex: Int,
        val firstLabel: String,
        val secondLabel: String,
    )

    fun pageFingerprint(parts: List<String>): String = parts.sorted().joinToString("|")

    fun pageScanExhausted(before: String, after: String): Boolean = before == after

    fun pageChanged(before: String, after: String): Boolean = before != after

    /**
     * Still a home workspace after a horizontal page swipe.
     * Discover / another app is not. Missing view IDs on Pixel 17
     * are OK when the launcher is in front and All Apps is closed.
     */
    fun stillWorkspace(
        launcherInFront: Boolean,
        drawerOpen: Boolean,
        hasWorkspaceContainer: Boolean,
        focusedPackage: String?,
        hasParkedIcons: Boolean = false,
    ): Boolean {
        if (drawerOpen || !launcherInFront) return false
        val pkg = focusedPackage
        if (pkg != null &&
            pkg != MustangProfile.LAUNCHER &&
            pkg != "com.android.systemui"
        ) {
            return false
        }
        return hasWorkspaceContainer || hasParkedIcons || pkg == MustangProfile.LAUNCHER
    }

    fun pageChanged(before: Set<String>, after: Set<String>): Boolean = before != after

    fun countsAsParked(foundOnAnyWorkspacePage: Boolean): Boolean = foundOnAnyWorkspacePage

    fun needsAddToHome(foundOnAnyWorkspacePage: Boolean): Boolean = !foundOnAnyWorkspacePage

    fun shouldSearchOtherPages(
        foundOnCurrentPage: Boolean,
        alreadyScannedOtherPages: Boolean,
    ): Boolean = !foundOnCurrentPage && !alreadyScannedOtherPages

    fun isPageIndicator(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/page_indicator") ||
            id.endsWith(":id/page_indicator_dots") ||
            id.endsWith(":id/page_indicator_content_container")
    }

    fun stillWorkspace(
        launcherInFront: Boolean,
        drawerOpen: Boolean,
        hasWorkspaceContainer: Boolean,
        focusedPackage: String?,
        hasParkedIcons: Boolean = false,
    ): Boolean {
        if (drawerOpen || !launcherInFront) return false
        val pkg = focusedPackage
        if (pkg != null &&
            pkg != MustangProfile.LAUNCHER &&
            pkg != "com.android.systemui"
        ) {
            return false
        }
        return hasWorkspaceContainer || hasParkedIcons || pkg == MustangProfile.LAUNCHER
    }

    fun matchesLabel(node: SeenNode, wanted: String): Boolean {
        if (wanted.isBlank()) return false
        if (node.label == wanted || node.text == wanted || node.desc == wanted) return true
        val d = node.desc ?: return false
        return d.startsWith("$wanted ")
    }

    fun isParkedApp(node: SeenNode, screenWidth: Int, screenHeight: Int): Boolean {
        if (NodeMatch.isDockBand(node.bottom, screenHeight)) return false
        if (!NodeMatch.isParkedOnWorkspace(node.ancestorIds, allAppsClosed = true)) {
            return false
        }
        return NodeMatch.isWorkspaceAppIcon(
            width = node.width,
            height = node.height,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            ancestorIds = node.ancestorIds,
            resourceId = node.resourceId,
            className = node.className,
            text = node.text,
            desc = node.desc,
        )
    }

    fun parkedOnAnyPage(
        label: String,
        pages: List<List<SeenNode>>,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean = pages.any { page ->
        page.any { isParkedApp(it, screenWidth, screenHeight) && matchesLabel(it, label) }
    }

    fun shouldAddToHome(
        label: String,
        pages: List<List<SeenNode>>,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean = !parkedOnAnyPage(label, pages, screenWidth, screenHeight)

    /**
     * First far-apart, non-dock app-icon pair of [wanted] labels on
     * one page. Walks pages in scan order (HOME first).
     */
    fun createPair(
        wanted: List<String>,
        pages: List<List<SeenNode>>,
        screenWidth: Int,
        screenHeight: Int,
        minPx: Int = 240,
    ): Pair<String, String>? {
        for (page in pages) {
            val ordered = wanted.mapNotNull { label ->
                page.firstOrNull { node ->
                    matchesLabel(node, label) && isParkedApp(node, screenWidth, screenHeight)
                }?.let { label to it }
            }
            for (i in ordered.indices) {
                for (j in i + 1 until ordered.size) {
                    val a = ordered[i].second
                    val b = ordered[j].second
                    if (NodeMatch.iconsFarEnough(a.x, a.y, b.x, b.y, minPx)) {
                        return ordered[i].first to ordered[j].first
                    }
                }
            }
        }
        return null
    }

    fun pickCreatePair(
        pages: List<List<ParkedIcon>>,
        wantedInOrder: List<String>,
        screenHeight: Int,
        minPx: Int = 240,
    ): CreatePair? {
        pages.forEachIndexed { index, icons ->
            val usable = icons.filter { icon ->
                icon.label in wantedInOrder &&
                    !NodeMatch.isDockBand(icon.bottom, screenHeight)
            }
            val ordered = wantedInOrder.mapNotNull { label ->
                usable.firstOrNull { it.label == label }
            }
            for (i in ordered.indices) {
                for (j in i + 1 until ordered.size) {
                    val a = ordered[i]
                    val b = ordered[j]
                    if (NodeMatch.iconsFarEnough(a.x, a.y, b.x, b.y, minPx)) {
                        return CreatePair(index, a.label, b.label)
                    }
                }
            }
        }
        return null
    }

    fun failClosedNoPair(
        pages: List<List<ParkedIcon>>,
        wantedInOrder: List<String>,
        screenHeight: Int,
    ): Boolean = pickCreatePair(pages, wantedInOrder, screenHeight) == null
}
