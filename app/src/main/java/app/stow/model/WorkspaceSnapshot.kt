package app.stow.model

data class WorkspaceFolder(
    val title: String,
    val packages: Set<String>,
    val inDock: Boolean = false,
)

data class WorkspaceSnapshot(
    val folders: List<WorkspaceFolder>,
    val homePackages: Set<String>,
    val verified: Boolean,
) {
    companion object {
        fun unverified(): WorkspaceSnapshot =
            WorkspaceSnapshot(emptyList(), emptySet(), verified = false)
    }

    /**
     * Dock (hotseat) folders are never merge or verify targets: the apply
     * layer skips the dock band, so matching one here would plan a MERGE
     * that cannot run. Google 71 hit this with the dock Google folder.
     */
    fun folderNamed(name: String): WorkspaceFolder? =
        folders.firstOrNull { !it.inDock && it.title.equals(name, ignoreCase = true) }
}
