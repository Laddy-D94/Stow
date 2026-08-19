package app.stow.planner

import app.stow.model.ComponentRef
import app.stow.model.FolderPlan
import app.stow.model.LaunchableApp
import app.stow.model.MergePolicy
import app.stow.model.TemplateId

object EditorReducer {
    fun toggle(selected: Set<ComponentRef>, ref: ComponentRef): Set<ComponentRef> =
        if (ref in selected) selected - ref else selected + ref

    fun save(
        id: String,
        name: String,
        selected: Set<ComponentRef>,
        catalog: List<LaunchableApp>,
        templateId: TemplateId?,
        policy: MergePolicy,
    ): FolderPlan? {
        val normalized = PlanValidator.normalizeName(name) ?: return null
        val apps = catalog.map { it.component }.filter { it in selected }
        return FolderPlan(
            id = id,
            name = normalized,
            apps = apps,
            templateId = templateId,
            mergePolicy = policy,
        )
    }
}
