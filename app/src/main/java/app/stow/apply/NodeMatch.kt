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
        if (!t.startsWith("add to folder")) return false
        val rest = t.removePrefix("add to folder").trimStart(':', ' ')
        if (rest.startsWith("with")) return false
        return folderName.lowercase() in rest
    }
}
