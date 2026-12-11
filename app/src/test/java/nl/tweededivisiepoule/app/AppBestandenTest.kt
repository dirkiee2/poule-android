package nl.tweededivisiepoule.app

import java.io.File
import nl.tweededivisiepoule.app.kern.PouleKern
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * De app leest de puntentelling bij het openen uit zijn eigen bestanden (assets).
 * Ontbreekt `punten.mjs` daar, dan loopt de app meteen vast. Deze test kijkt in de
 * samengevoegde assets van de bouw, net als de echte app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppBestandenTest {

    @Test
    fun puntenMjsZitInDeApp() {
        val context = RuntimeEnvironment.getApplication()
        val inApp = context.assets.open("punten.mjs").bufferedReader().use { it.readText() }
        val map = System.getProperty("poule.kern.dir")?.let(::File) ?: File("../kern")
        assertEquals(File(map, "punten.mjs").readText(), inApp)
        PouleKern.laadUitAssets(context)
    }
}
