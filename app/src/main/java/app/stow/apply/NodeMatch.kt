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

    fun isGenericFolder(text: String?, desc: String?): Boolean {
        val blob = listOf(text, desc).mapNotNull { it }.joinToString(" ")
        return blob.contains("Folder", ignoreCase = true)
    }

    fun isWorkspaceContainer(resourceId: String?): Boolean {
        val id = resourceId ?: return false
        return id.endsWith(":id/workspace") || id.endsWith(":id/hotseat")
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
