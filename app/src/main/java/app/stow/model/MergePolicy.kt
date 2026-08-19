package app.stow.model

import kotlinx.serialization.Serializable

@Serializable
enum class MergePolicy { MERGE, SKIP, REPLACE }
