package app.stow.persist

import app.stow.model.FolderPlan
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object PlanJson {
    fun encode(plans: List<FolderPlan>): String = Json.encodeToString(plans)

    fun decode(raw: String): List<FolderPlan> {
        if (raw.isBlank()) return emptyList()
        return try {
            Json.decodeFromString(raw)
        } catch (_: SerializationException) {
            emptyList()
        }
    }
}
