package app.stow.model

import kotlinx.serialization.Serializable

@Serializable
data class ComponentRef(val packageName: String, val activityName: String)
