package nl.tweededivisiepoule.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.data.enLijst
import nl.tweededivisiepoule.app.data.rondePlaatje
import nl.tweededivisiepoule.app.data.waaromTekst
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.MeldingVoorkeuren
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.isEigenDoelpunt
import nl.tweededivisiepoule.app.ui.LocalNavigatie
import nl.tweededivisiepoule.app.ui.Navigatie
import nl.tweededivisiepoule.app.ui.RondePlaatjeKaart
import nl.tweededivisiepoule.app.ui.START_KEUZES
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme
import androidx.compose.foundation.layout.PaddingValues
import nl.tweededivisiepoule.app.ui.StandScherm
import nl.tweededivisiepoule.app.data.watAls
import nl.tweededivisiepoule.app.ui.CompetitieScherm
import nl.tweededivisiepoule.app.ui.CompDeel
import nl.tweededivisiepoule.app.ui.DeelnemerRondePagina
import nl.tweededivisiepoule.app.ui.DeelnemerPagina
import nl.tweededivisiepoule.app.ui.LoginScherm
import nl.tweededivisiepoule.app.ui.KoppelScherm
import nl.tweededivisiepoule.app.data.SessieBeheer
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Wat de Android-app nu net als de iPhone-app doet (Instellingen, Ronde, rondeoverzicht). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class GelijkMetIphoneTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun maakState(): PouleState {
        val prop = System.getProperty("poule.kern.dir")
        val map = if (!prop.isNullOrBlank()) File(prop) else File("kern")
        return PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = PouleKern(File(map, "punten.mjs").readText()),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            nuMsInit = Tijd.ams("2026-10-17", "15:00")!!,
        )
    }

    @Test
    fun meldingRondeKlaarHeetUitslagZoalsDeMeldingentaak() {
        // de meldingentaak (`meldingen.mjs`) en de webapp lezen `notif.uitslag`
        val uit = MeldingVoorkeuren.uitMap(mapOf("uitslag" to false))
        assertFalse(uit.uitslag)
        assertTrue("uitslag" in MeldingVoorkeuren().alsMap())
        assertFalse("rondeKlaar" in MeldingVoorkeuren().alsMap())
        // live doelpunten van alle wedstrijden staan standaard uit, de rest aan
        val leeg = MeldingVoorkeuren.uitMap(emptyMap<String, Any>())
        assertFalse(leeg.doelpunten)
        assertTrue(leeg.herinnering && leeg.uitslag && leeg.doelpuntenWvdd)
        // oude profielen: drie losse herinneringen die alle drie uit staan = herinnering uit
        assertFalse(MeldingVoorkeuren.uitMap(mapOf("avond" to false, "aftrap" to false, "vrijdag" to false)).herinnering)
        assertTrue(MeldingVoorkeuren.uitMap(mapOf("avond" to false)).herinnering)
    }

    @Test
    fun openenOpKentLaatstGebruikteTabblad() {
        assertEquals(listOf("thuis", "last", "ronde", "stand", "competitie"), START_KEUZES.map { it.first })
        assertEquals("Laatst gebruikte tabblad", START_KEUZES[1].second)
    }

    @Test
    fun eigenDoelpuntZoalsDePuntentelling() {
        listOf("Eigen doelpunt", "eigen goal", " ED ", "e.d.", "Own goal").forEach { assertTrue(it, isEigenDoelpunt(it)) }
        listOf("", "Eden Hazard", "eigen", "Doelpunt").forEach { assertFalse(it, isEigenDoelpunt(it)) }
    }

    @Test
    fun rondeoverzichtRekentZoalsDeIphoneApp() {
        assertEquals("Piet", enLijst(listOf("Piet")))
        assertEquals("Piet, Klaas en Jan", enLijst(listOf("Piet", "Klaas", "Jan")))
        assertEquals(
            "exacte uitslag + 1 doelpuntenmaker",
            waaromTekst(PouleKern.Uitkomst(pts = 16, base = 12, hitH = true, perfect = false, cat = "Exacte uitslag")),
        )
        val state = maakState()
        composeRule.waitUntil(30_000) { state.geladen }
        val d = state.rondePlaatje(8)
        assertEquals(Proefdata.spelers.size, d.rijen.size)
        assertEquals(d.rijen.first().pts, d.top)
        assertTrue(d.winnaars.isNotEmpty())
        assertTrue(d.rijen.zipWithNext().all { (a, b) -> a.pts >= b.pts })
        assertEquals(3, d.stand.size)
        assertEquals(state.wedstrijden(8).all { nl.tweededivisiepoule.app.model.parseScore(it.result) != null }, d.klaar)
    }

    @Test
    fun rondeoverzichtPlaatje() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.padding(16.dp)) {
                            if (state.geladen) RondePlaatjeKaart(state, state.rondePlaatje(8))
                        }
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("RONDEWINNAAR", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/21-rondeoverzicht.png")
    }
    @Test
    fun watAlsRekentZoalsDeIphoneApp() {
        val state = maakState()
        val w = requireNotNull(state.watAls())
        val basis = state.stand(tot = state.laatsteAfgeslotenRonde(), metExtras = false)
        assertEquals(basis.size, w.rijen.size)
        // "Nu" is de vaste stand na de laatste afgesloten ronde, zonder extra punten.
        val nu = basis.associate { it.p to it.pts }
        w.rijen.forEach { x ->
            assertEquals(nu[x.p], x.nu)
            assertTrue(x.topscorer == 0 || x.topscorer == 30)
            assertEquals(x.nuPlek - x.rank, x.verschil)
        }
        assertTrue(w.rijen.zipWithNext().all { (a, b) -> a.pts >= b.pts })
        assertTrue(w.rondesOver > 0)
        assertTrue(w.maxOver >= w.rondesOver * 10)
    }

    @Test
    @Config(qualifiers = "w412dp-h2400dp")
    fun standOfficieelMetWatAls() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) StandScherm(state, PaddingValues(0.dp), startOfficieel = true)
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Als het seizoen nu stopt").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/22-stand-officieel.png")
    }

    @Test
    fun standLiveMetWissel() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.DONKER, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) StandScherm(state, PaddingValues(0.dp))
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Officieel").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/23-stand-live-donker.png")
    }
    @Test
    @Config(qualifiers = "w412dp-h2400dp")
    fun competitieClubs() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) CompetitieScherm(state, PaddingValues(0.dp), startDeel = CompDeel.CLUBS)
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Puntenaftrek", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/24-competitie-clubs.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h2400dp")
    fun competitieTopscorers() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.DONKER, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) CompetitieScherm(state, PaddingValues(0.dp), startDeel = CompDeel.TOPSCORERS)
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Bron: VI.nl", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/25-competitie-topscorers.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h2400dp")
    fun competitieExtra() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) CompetitieScherm(state, PaddingValues(0.dp), startDeel = CompDeel.EXTRA)
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Eindstand van jou", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/26-competitie-extra.png")
    }
    @Test
    @Config(qualifiers = "w412dp-h1800dp")
    fun deelnemerRonde() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) DeelnemerRondePagina(state, state.spelers[1], 8)
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Voorspeld", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/27-deelnemer-ronde.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h1800dp")
    fun deelnemerPagina() {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (state.geladen) DeelnemerPagina(state, state.spelers[2])
                    }
                }
            }
        }
        composeRule.waitUntil(30_000) {
            composeRule.onAllNodesWithText("Alle rondes", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/28-deelnemer.png")
    }

    private fun maakSessie(): SessieBeheer {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val inst = PouleInstellingen(spelers = Proefdata.spelers, webadres = "https://voorbeeld.web.app")
        return SessieBeheer(ctx, inst, CoroutineScope(SupervisorJob() + Dispatchers.Main), ctx.getSharedPreferences("test-sessie", Context.MODE_PRIVATE))
    }

    @Test
    fun inloggen() {
        val sessie = maakSessie()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.LICHT, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                LoginScherm(sessie)
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Nog geen account? Maak er een aan").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Log in met hetzelfde account als in de webapp.").fetchSemanticsNodes().isNotEmpty())
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/29-inloggen.png")
    }

    @Test
    fun koppelen() {
        val sessie = maakSessie()
        composeRule.setContent {
            PouleTheme(themaStand = PouleThemaStand.DONKER, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                KoppelScherm(sessie)
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Kies je naam").fetchSemanticsNodes().isNotEmpty())
        composeRule.onAllNodesWithText(Proefdata.spelers[1]).onFirst().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText("Ja, ik ben ${Proefdata.spelers[1]}").fetchSemanticsNodes().isNotEmpty())
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/30-koppelen.png")
    }
}
