package app.stow.model

data class WorkspaceFolder(
    val title: String,
    val packages: Set<String>,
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

    fun folderNamed(name: String): WorkspaceFolder? =
        folders.firstOrNull { it.title.equals(name, ignoreCase = true) }
}
