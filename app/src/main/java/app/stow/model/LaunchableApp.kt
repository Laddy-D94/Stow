package app.stow.model

data class LaunchableApp(
    val component: ComponentRef,
    val label: String,
    val category: AppCategory = AppCategory.UNDEFINED,
    val usageCount: Long = 0,
    val onHomeScreen: Boolean = false,
)
