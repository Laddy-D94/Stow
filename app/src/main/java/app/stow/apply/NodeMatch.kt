package app.stow.apply

object NodeMatch {
    fun isNameField(text: String?, hint: String?): Boolean =
        text in MustangProfile.nameFieldHints || hint in MustangProfile.nameFieldHints

    fun isAdd(text: String?): Boolean =
        text in MustangProfile.addLabels

    fun isCreateFolder(text: String?): Boolean =
        text in MustangProfile.createFolderLabels

    fun isDrawerSearch(text: String?, desc: String?, hint: String?): Boolean {
        val blob = listOf(text, desc, hint)
            .mapNotNull { it }
            .joinToString(" ")
            .lowercase()
        return "search" in blob
    }

    fun isAzIndex(text: String?): Boolean {
        val t = text?.trim() ?: return false
        return t.length == 1 && t[0] in 'A'..'Z'
    }

    fun isAddToHome(text: String?, desc: String?): Boolean {
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ")
        return blob.contains("Add to home", ignoreCase = true)
    }

    fun isDeepShortcutPin(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/deep_shortcut_add_button")
    }

    fun isPopupContainer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/popup_container")
    }

    fun isSystemShortcut(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/system_shortcut")
    }

    fun isGenericFolder(text: String?, desc: String?): Boolean {
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ")
        return blob.contains("Folder", ignoreCase = true)
    }

    fun isWorkspaceContainer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/workspace") || id.endsWith(":id/hotseat")
    }

    /**
     * Pixel hotseat/dock sits in the bottom ~18% of the screen.
     * View IDs are often missing, so use bounds vs screen height.
     */
    fun isDockBand(bottom: Int, screenHeight: Int): Boolean {
        if (screenHeight <= 0 || bottom <= 0) return false
        return bottom >= screenHeight * 82 / 100
    }

    /**
     * Rank a just-created Pixel folder for rename. Null = skip
     * (dock-band or not a folder). Prefer "2 items", then unnamed.
     * Dock icons are never CREATE-pair members and never rename targets.
     */
    fun createdWorkspaceFolderRank(
        desc: String?,
        text: String?,
        bottom: Int,
        screenHeight: Int,
    ): Int? {
        if (isDockBand(bottom, screenHeight)) return null
        if (!isGenericFolder(text, desc)) return null
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ").lowercase()
        return when {
            "2 items" in blob -> 0
            "unnamed" in blob -> 1
            else -> 2
        }
    }

    /**
     * After Move-item / Create-folder, Pixel can strip the workspace
     * a11y tree so only dock folders remain. Rename must wait.
     */
    fun workspaceFolderVisible(folderBottoms: List<Int>, screenHeight: Int): Boolean =
        folderBottoms.any { !isDockBand(it, screenHeight) }

    fun iconsFarEnough(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        minPx: Int = 240,
    ): Boolean {
        val dx = x1 - x2
        val dy = y1 - y2
        return dx * dx + dy * dy >= minPx * minPx
    }

    /** Pixel folder content-desc looks like "Folder: StowTest, 2 items". */
    fun isNamedFolder(desc: String?, name: String): Boolean {
        if (desc.isNullOrBlank() || name.isBlank()) return false
        val prefix = "Folder: $name"
        return desc.equals(prefix, ignoreCase = true) ||
            desc.startsWith("$prefix,", ignoreCase = true)
    }

    /**
     * True only for a home icon under workspace/hotseat. All Apps
     * (`apps_list_view` etc.) wins if both appear in the ancestor chain.
     */
    fun isParkedOnWorkspace(
        ancestorIds: List<String?>,
        allAppsClosed: Boolean = false,
    ): Boolean {
        val ids = ancestorIds.mapNotNull { it }
        if (ids.any(::isAllAppsContainer)) return false
        if (ids.any(::isWorkspaceContainer)) return true
        // Pixel 17 a11y nodes often omit view IDs. After All Apps
        // closes, a visible named icon is on workspace/hotseat.
        return allAppsClosed
    }

    fun isAllAppsContainer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/apps_list_view") ||
            id.endsWith(":id/apps_view") ||
            id.endsWith(":id/search_container_all_apps") ||
            id.endsWith(":id/all_apps_header") ||
            id.endsWith(":id/all_apps_rv")
    }

    fun isFolderNameField(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/folder_name")
    }

    fun isFolderIconName(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/folder_icon_name")
    }

    fun isDragLayer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/drag_layer")
    }

    fun isFolderContent(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/folder_content")
    }

    fun isFolderFooter(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/folder_footer")
    }

    /**
     * Point on the dimmed workspace outside an open Pixel folder sheet.
     * Back cancels rename. A tap in the At a Glance band (~y=240) does not
     * commit. A tap just above a *lower* sheet does. A *top-row* sheet sits
     * on the icon row, so tap beside it instead.
     */
    fun scrimTapOutsideSheet(
        sheetLeft: Int,
        sheetTop: Int,
        sheetRight: Int,
        sheetBottom: Int,
        screenWidth: Int,
        screenHeight: Int,
    ): Pair<Int, Int> {
        val minY = 220
        val maxY = (screenHeight - 160).coerceAtLeast(minY)
        val cx = ((sheetLeft + sheetRight) / 2).coerceIn(80, (screenWidth - 80).coerceAtLeast(80))
        val cy = ((sheetTop + sheetBottom) / 2).coerceIn(minY, maxY)
        val aboveY = sheetTop - 80
        if (aboveY >= 700) return cx to aboveY
        val rightX = sheetRight + 100
        if (rightX < screenWidth - 40) return rightX to cy
        val leftX = sheetLeft - 100
        if (leftX > 40) return leftX to cy
        val belowY = sheetBottom + 80
        if (belowY <= maxY) return cx to belowY
        return 80 to 900
    }

    /**
     * All Apps is open only when the drawer search field is present *and*
     * either that field sits near the top (Pixel All Apps) or an A–Z index
     * is visible. A home-screen QSB at the bottom is not All Apps.
     */
    fun isAllAppsDrawer(
        hasSearch: Boolean,
        searchNearTop: Boolean,
        hasAzIndex: Boolean,
    ): Boolean = hasSearch && (searchNearTop || hasAzIndex)

    /** Pixel Launcher a11y action on a workspace icon. */
    fun isMoveItem(text: String?): Boolean {
        val t = text?.trim() ?: return false
        return t.equals("Move item", ignoreCase = true)
    }

    /** Pixel: "Create folder with: Settings". */
    fun isCreateFolderWith(text: String?, otherLabel: String): Boolean {
        if (otherLabel.isBlank()) return false
        val t = text?.trim()?.lowercase() ?: return false
        if (!t.startsWith("create folder with")) return false
        return otherLabel.lowercase() in t
    }

    /**
     * Dimmed-workspace taps that commit a Pixel folder rename.
     * Back cancels. Tapping the name field or the icon row also fails.
     * Prefer the At a Glance / wallpaper band, then a point left of the sheet.
     */
    fun scrimTaps(
        fieldLeft: Int,
        fieldTop: Int,
        fieldBottom: Int,
        screenWidth: Int,
        screenHeight: Int,
    ): List<Pair<Int, Int>> {
        if (screenWidth <= 0 || screenHeight <= 0) return listOf(200 to 260)
        val cx = screenWidth / 2
        val upperY = 260
        val leftX = 160.coerceAtMost((fieldLeft - 140).coerceAtLeast(80))
        return listOf(
            cx to upperY,
            leftX to upperY,
            80 to 900,
        ).distinct()
    }

    fun isImePackage(packageName: String?): Boolean {
        val p = packageName?.lowercase() ?: return false
        return "inputmethod" in p
    }

    /**
     * Gboard's IME action key (`Done` / `key_pos_ime_action`). Pixel
     * commits a folder rename here, not on a scrim tap. Never match IME
     * Back or a launcher control labeled Done.
     */
    fun isImeDone(resourceId: String?, desc: String?, packageName: String?): Boolean {
        if (!isImePackage(packageName)) return false
        val id = resourceId.orEmpty()
        if (id.endsWith(":id/input_method_nav_back") || id.endsWith(":id/key_pos_del")) {
            return false
        }
        if (id.endsWith(":id/key_pos_ime_action")) return true
        return desc?.trim().equals("Done", ignoreCase = true)
    }

    /**
     * Pixel: "Add to folder: StowTest".
     * Rejects unnamed "Add to folder with Chrome".
     */
    fun isAddToNamedFolder(text: String?, folderName: String): Boolean {
        if (folderName.isBlank()) return false
        val t = text?.trim()?.lowercase() ?: return false
        val name = folderName.lowercase()
        if ("add to $name folder" in t) return true
        if (!t.startsWith("add to folder")) return false
        val rest = t.removePrefix("add to folder").trimStart(':', ' ')
        if (rest.startsWith("with")) return false
        return name in rest
    }

    /**
     * After Move item, Pixel may expose "Add to folder: Name" *or* the
     * closed folder icon itself (`Folder: StowTest, 2 items`) as the drop.
     */
    fun isAddToFolderDrop(
        text: String?,
        desc: String?,
        folderName: String,
        resourceId: String? = null,
    ): Boolean {
        if (isAddToNamedFolder(text, folderName) || isAddToNamedFolder(desc, folderName)) {
            return true
        }
        if (isNamedFolder(desc, folderName) || isNamedFolder(text, folderName)) return true
        if (folderName.isBlank()) return false
        if (isFolderIconName(resourceId) && text.equals(folderName, ignoreCase = true)) {
            return true
        }
        return text.equals(folderName, ignoreCase = true)
    }

    /**
     * Open Pixel folder title after SET_TEXT: hint is often empty and
     * view IDs may be missing, but the EditText still holds the plan name.
     */
    fun isFolderNameEdit(
        className: String?,
        resourceId: String?,
        text: String?,
        hint: String?,
        editable: Boolean,
        planName: String,
    ): Boolean {
        if (isFolderNameField(resourceId) || isNameField(text, hint)) return true
        if (!editable || planName.isBlank()) return false
        val cls = className.orEmpty()
        if (!cls.contains("EditText")) return false
        return text.equals(planName, ignoreCase = true)
    }

    /** App label inside an open folder sheet; not the sheet title. */
    fun folderContentLabel(text: String?, desc: String?, planName: String): String? {
        val t = text?.trim()?.takeIf { it.isNotEmpty() }
            ?: desc?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        if (planName.isNotBlank() && t.equals(planName, ignoreCase = true)) return null
        if (t.startsWith("Folder:", ignoreCase = true)) return null
        if (isJunkFolderMemberLabel(t)) return null
        return t
    }

    fun isLauncherPackage(packageName: String?): Boolean =
        packageName == MustangProfile.LAUNCHER

    /** Stow's own activity / Confirm overlay (`app.stow`). */
    fun isSelfOverlayPackage(packageName: String?): Boolean {
        val p = packageName ?: return false
        return p == STOW_PACKAGE || p.startsWith("$STOW_PACKAGE.")
    }

    /**
     * Packages that must not be treated as launcher folder sheets
     * or workspace icons: Stow Confirm, System UI, Settings, TalkBack.
     */
    fun isIgnoredLauncherReadPackage(packageName: String?): Boolean =
        isSelfOverlayPackage(packageName) || isOverlayChromePackage(packageName)

    /**
     * System UI / Settings / TalkBack windows that sit on top of
     * Pixel Launcher. Their nodes leak into `windows` walks and
     * must not be treated as folders or folder members.
     * Stow Confirm is [isSelfOverlayPackage], not chrome — Mag
     * tutorial matching must stay Settings/System UI only.
     */
    fun isOverlayChromePackage(packageName: String?): Boolean {
        val p = packageName ?: return false
        if (isLauncherPackage(p) || isSelfOverlayPackage(p)) return false
        val lower = p.lowercase()
        return lower == "com.android.systemui" ||
            lower == "com.android.settings" ||
            "accessibility" in lower ||
            "talkback" in lower ||
            "marvin" in lower
    }

    /**
     * Windows to walk when reading an open Pixel folder
     * (`mergeInto: open`). uiautomator / `rootInActiveWindow` is
     * window-blind: Stow Confirm over the sheet dumps as
     * members=[] sheet=false. Prefer launcher (and IME for
     * rename Done). Never keep Confirm.
     */
    fun keepDumpWindowForLauncherRead(
        packageName: String?,
        launcherWindowPresent: Boolean,
    ): Boolean {
        if (isSelfOverlayPackage(packageName)) return false
        if (isOverlayChromePackage(packageName)) return false
        if (isImePackage(packageName)) return true
        if (launcherWindowPresent) return isLauncherPackage(packageName)
        return true
    }

    fun dumpPackagesForLauncherRead(windowPackages: List<String?>): List<String?> {
        val hasLauncher = windowPackages.any(::isLauncherPackage)
        return windowPackages.filter { keepDumpWindowForLauncherRead(it, hasLauncher) }
    }

    /**
     * True when this node is the open Pixel folder sheet — not
     * Stow Confirm, not overlay chrome. A Confirm-only dump is
     * not a sheet even if labels mention the plan name.
     */
    fun isLauncherFolderSheet(
        packageName: String?,
        resourceId: String?,
        className: String? = null,
        text: String? = null,
        hint: String? = null,
        editable: Boolean = false,
        planName: String,
        launcherWindowPresent: Boolean,
    ): Boolean {
        if (!keepDumpWindowForLauncherRead(packageName, launcherWindowPresent)) {
            return false
        }
        return isFolderContent(resourceId) ||
            isFolderNameEdit(className, resourceId, text, hint, editable, planName)
    }

    /**
     * Magnification / accessibility-button tutorial and notification
     * shade rows observed on mustang: "Tap a feature to start using it:",
     * "Magnification", "44816 from Messages and 5 more".
     */
    fun isJunkFolderMemberLabel(label: String?): Boolean {
        val t = label?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val lower = t.lowercase()
        if (lower in OVERLAY_FEATURE_LABELS) return true
        if (lower.startsWith("accessibility button")) return true
        if (isMagnificationOverlayLabel(t)) return true
        if (NOTIFICATION_AND_MORE.containsMatchIn(t)) return true
        return false
    }

    /**
     * The tutorial *sentence* only. Not enough to BACK: Pixel keeps
     * this string in the a11y tree with Mag off (Hands mustang).
     */
    fun isMagnificationOverlayLabel(label: String?): Boolean {
        val t = label?.trim()?.lowercase() ?: return false
        return t.startsWith("tap a feature to start using it")
    }

    /**
     * Real Magnification tutorial UI: the sentence in a Settings /
     * System UI overlay window. Launcher leftovers must not match.
     * MERGE still must not BACK even when this is true — shade/scrim
     * only — but this is what Hands can treat as "tutorial is up."
     */
    fun isActionableMagnificationTutorial(
        text: String?,
        desc: String?,
        packageName: String?,
    ): Boolean {
        if (!isOverlayChromePackage(packageName)) return false
        return isMagnificationOverlayLabel(text) || isMagnificationOverlayLabel(desc)
    }

    private const val STOW_PACKAGE = "app.stow"

    private val OVERLAY_FEATURE_LABELS = setOf(
        "magnification",
        "accessibility",
        "accessibility menu",
        "select to speak",
        "live transcribe",
        "voice access",
    )

    private val NOTIFICATION_AND_MORE =
        Regex("""\d+\s+from\s+.+\s+and\s+\d+\s+more""", RegexOption.IGNORE_CASE)

    fun isWidgetContainer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        val tail = id.substringAfterLast('/')
        return tail.contains("widget", ignoreCase = true) ||
            tail.contains("smartspace", ignoreCase = true) ||
            id.endsWith(":id/search_container_workspace")
    }

    fun isWidgetClass(className: String?): Boolean {
        val cls = className ?: return false
        return cls.contains("AppWidget", ignoreCase = true) ||
            cls.contains("Smartspace", ignoreCase = true)
    }

    fun isLauncherAppIconClass(className: String?): Boolean {
        val cls = className ?: return false
        return cls.contains("BubbleTextView")
    }

    fun isWidgetAncestry(ancestorIds: List<String?>): Boolean =
        ancestorIds.any(::isWidgetContainer)

    fun isWidgetLabel(text: String?, desc: String?): Boolean {
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ").lowercase()
        if (blob.isEmpty()) return false
        if ("at a glance" in blob || "at-a-glance" in blob) return true
        if ("smartspace" in blob) return true
        return "widget" in blob
    }

    /**
     * Pixel app icons occupy about one workspace cell. At a Glance
     * / Weather widgets are much wider. Thin weather chips in the
     * date row are shorter than an icon+label.
     */
    fun isAppIconSize(
        width: Int,
        height: Int,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean {
        if (width <= 0 || height <= 0) return false
        if (screenWidth > 0 && width > screenWidth * 32 / 100) return false
        if (screenHeight > 0 && height > screenHeight * 18 / 100) return false
        if (width < 72 || height < 96) return false
        val ratio = height.toFloat() / width.toFloat()
        return ratio in 0.75f..2.4f
    }

    /**
     * A parked *app* icon, not a widget that shares the app label
     * (Weather vs At a Glance).
     */
    fun isWorkspaceAppIcon(
        width: Int,
        height: Int,
        screenWidth: Int,
        screenHeight: Int,
        ancestorIds: List<String?>,
        resourceId: String?,
        className: String?,
        text: String?,
        desc: String?,
    ): Boolean {
        if (isWidgetClass(className) || isWidgetContainer(resourceId)) return false
        if (isWidgetAncestry(ancestorIds)) return false
        if (isWidgetLabel(text, desc)) return false
        if (isLauncherAppIconClass(className) && screenWidth <= 0 && screenHeight <= 0) {
            return true
        }
        return isAppIconSize(width, height, screenWidth, screenHeight)
    }

    /**
     * TalkBack / launcher: "... in Home screen 2 of 3".
     * 1-based page to total, or null.
     */
    fun workspacePage(text: String?, desc: String?): Pair<Int, Int>? {
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ")
        val match = HOME_SCREEN_PAGE.find(blob) ?: return null
        val page = match.groupValues[1].toIntOrNull() ?: return null
        val total = match.groupValues[2].toIntOrNull() ?: return null
        if (page <= 0 || total <= 0 || page > total) return null
        return page to total
    }

    fun isDiscoverFeed(texts: List<String?>, hasWorkspaceContainer: Boolean): Boolean {
        if (hasWorkspaceContainer) return false
        val blob = texts.mapNotNull { it }.joinToString(" ").lowercase()
        return "discover" in blob
    }

    private val HOME_SCREEN_PAGE =
        Regex("""Home screen\s+(\d+)\s+of\s+(\d+)""", RegexOption.IGNORE_CASE)
}
