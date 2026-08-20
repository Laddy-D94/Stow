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
}
