package app.stow.model

import kotlinx.serialization.Serializable

@Serializable
data class FolderPlan(
    val id: String,
    val name: String,
    val apps: List<ComponentRef>,
    val templateId: TemplateId? = null,
    val mergePolicy: MergePolicy = MergePolicy.MERGE,
)
