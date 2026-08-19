package app.stow

import app.stow.catalog.AppCatalog
import app.stow.model.AppCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogTest {
    @Test
    fun categoryOf_mapsAndroidCategoryInts() {
        assertEquals(AppCategory.GAME, AppCatalog.categoryOf(0))
        assertEquals(AppCategory.PRODUCTIVITY, AppCatalog.categoryOf(7))
        assertEquals(AppCategory.UNDEFINED, AppCatalog.categoryOf(-1))
        assertEquals(AppCategory.UNDEFINED, AppCatalog.categoryOf(99))
    }
}
