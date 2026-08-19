package app.stow.planner

import app.stow.model.AppCategory
import app.stow.model.LaunchableApp
import app.stow.model.TemplateId

data class TemplateDefinition(
    val id: TemplateId,
    val suggestedName: String,
)

object Templates {
    val all: List<TemplateDefinition> = listOf(
        TemplateDefinition(TemplateId.GAMES, "Games"),
        TemplateDefinition(TemplateId.SOCIAL, "Social"),
        TemplateDefinition(TemplateId.PRODUCTIVITY, "Productivity"),
        TemplateDefinition(TemplateId.MAPS, "Maps"),
        TemplateDefinition(TemplateId.NEWS, "News"),
        TemplateDefinition(TemplateId.VIDEO, "Video"),
        TemplateDefinition(TemplateId.AUDIO, "Audio"),
        TemplateDefinition(TemplateId.IMAGE, "Image"),
        TemplateDefinition(TemplateId.ACCESSIBILITY, "Accessibility"),
        TemplateDefinition(TemplateId.MOST_USED, "Most used"),
        TemplateDefinition(TemplateId.GOOGLE, "Google"),
        TemplateDefinition(TemplateId.FINANCE, "Finance"),
        TemplateDefinition(TemplateId.OTHER, "Other"),
    )
}

class TemplateMatcher(
    private val googleExtraPackages: Set<String>,
    private val financePackages: Set<String>,
    private val mostUsedLimit: Int = 12,
    private val usageStatsAvailable: Boolean = false,
) {
    fun visibleTemplates(): List<TemplateDefinition> {
        if (usageStatsAvailable) return Templates.all
        return Templates.all.filter { it.id != TemplateId.MOST_USED }
    }

    fun match(id: TemplateId, apps: List<LaunchableApp>): List<LaunchableApp> {
        return when (id) {
            TemplateId.GAMES -> apps.filter { it.category == AppCategory.GAME }
            TemplateId.SOCIAL -> apps.filter { it.category == AppCategory.SOCIAL }
            TemplateId.PRODUCTIVITY -> apps.filter { it.category == AppCategory.PRODUCTIVITY }
            TemplateId.MAPS -> apps.filter { it.category == AppCategory.MAPS }
            TemplateId.NEWS -> apps.filter { it.category == AppCategory.NEWS }
            TemplateId.VIDEO -> apps.filter { it.category == AppCategory.VIDEO }
            TemplateId.AUDIO -> apps.filter { it.category == AppCategory.AUDIO }
            TemplateId.IMAGE -> apps.filter { it.category == AppCategory.IMAGE }
            TemplateId.ACCESSIBILITY -> apps.filter { it.category == AppCategory.ACCESSIBILITY }
            TemplateId.GOOGLE -> apps.filter { isGoogle(it) }
            TemplateId.FINANCE -> apps.filter { isFinance(it) }
            TemplateId.OTHER -> apps.filter {
                it.category == AppCategory.UNDEFINED && !isGoogle(it) && !isFinance(it)
            }
            TemplateId.MOST_USED -> {
                if (!usageStatsAvailable) emptyList()
                else {
                    apps.filter { it.usageCount != 0L }
                        .sortedByDescending { it.usageCount }
                        .take(mostUsedLimit)
                }
            }
        }
    }

    private fun isGoogle(app: LaunchableApp): Boolean {
        val packageName = app.component.packageName
        return packageName.startsWith("com.google.") || packageName in googleExtraPackages
    }

    private fun isFinance(app: LaunchableApp): Boolean =
        app.component.packageName in financePackages
}

object AllowlistParser {
    fun parse(raw: String): Set<String> =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toSet()
}
