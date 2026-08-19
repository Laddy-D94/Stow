package app.stow.planner

object PlanValidator {
    fun normalizeName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.equals("Unnamed folder", ignoreCase = true)) return null
        return trimmed
    }
}
