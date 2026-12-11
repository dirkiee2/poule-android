package nl.tweededivisiepoule.app

import androidx.compose.ui.graphics.luminance
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.maakMaterialYouSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PouleKleurenTest {

    @Test
    fun alleAccentenBouwenGeldigeMaterialYouSchemasInLichtEnDonker() {
        assertEquals(8, PouleAccent.entries.size)

        PouleAccent.entries.forEach { accent ->
            val licht = maakMaterialYouSchema(accent.bronArgb, donker = false)
            val donker = maakMaterialYouSchema(accent.bronArgb, donker = true)

            assertTrue("${accent.naam} licht surface moet helder zijn", licht.surface.luminance() > 0.85f)
            assertTrue("${accent.naam} donker surface moet donker zijn", donker.surface.luminance() < 0.12f)
            assertNotEquals("${accent.naam} licht surface vs container", licht.surface, licht.surfaceContainerHigh)
            assertNotEquals("${accent.naam} donker surface vs container", donker.surface, donker.surfaceContainerHigh)
            assertNotEquals("${accent.naam} primary vs surface", licht.primary, licht.surface)
        }
    }

    @Test
    fun verschillendePouleAccentenGevenVerschillendePrimaryKleuren() {
        val blauw = maakMaterialYouSchema(PouleAccent.BLAUW.bronArgb, donker = false)
        val groen = maakMaterialYouSchema(PouleAccent.GROEN.bronArgb, donker = false)
        val oranje = maakMaterialYouSchema(PouleAccent.ORANJE.bronArgb, donker = false)

        assertNotEquals(blauw.primary, groen.primary)
        assertNotEquals(groen.primary, oranje.primary)
        assertNotEquals(blauw.primaryContainer, groen.primaryContainer)
    }
}
