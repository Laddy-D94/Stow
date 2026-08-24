package app.stow

import app.stow.model.ComponentRef
import app.stow.model.LaunchableApp
import app.stow.workspace.LabelPackages
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelPackagesTest {
    private val chrome = LaunchableApp(
        component = ComponentRef("com.android.chrome", "Main"),
        label = "Chrome",
    )
    private val settings = LaunchableApp(
        component = ComponentRef("com.android.settings", "Settings"),
        label = "Settings",
    )
    private val calc = LaunchableApp(
        component = ComponentRef("com.google.android.calculator", "Calculator"),
        label = "Calculator",
    )

    @Test
    fun mapsFolderLabelsToPackages() {
        val packages = LabelPackages.packagesFor(
            labels = setOf("Chrome", "Settings", "Calculator"),
            catalog = listOf(chrome, settings, calc),
        )
        assertEquals(
            setOf("com.android.chrome", "com.android.settings", "com.google.android.calculator"),
            packages,
        )
    }

    @Test
    fun ignoresUnknownLabels() {
        val packages = LabelPackages.packagesFor(
            labels = setOf("Chrome", "NotAnApp"),
            catalog = listOf(chrome, settings),
        )
        assertEquals(setOf("com.android.chrome"), packages)
    }
}
