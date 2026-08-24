package app.stow.workspace

import app.stow.model.LaunchableApp

object LabelPackages {
    fun packagesFor(labels: Set<String>, catalog: List<LaunchableApp>): Set<String> {
        if (labels.isEmpty() || catalog.isEmpty()) return emptySet()
        return labels.mapNotNull { label ->
            catalog.find { it.label.equals(label, ignoreCase = true) }
                ?.component
                ?.packageName
        }.toSet()
    }
}
