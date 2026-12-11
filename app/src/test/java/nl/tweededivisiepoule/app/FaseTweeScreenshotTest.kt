package nl.tweededivisiepoule.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.GelukInhoud
import nl.tweededivisiepoule.app.ui.LocalNavigatie
import nl.tweededivisiepoule.app.ui.Navigatie
import nl.tweededivisiepoule.app.ui.NieuwsLijstInhoud
import nl.tweededivisiepoule.app.ui.Pagina
import nl.tweededivisiepoule.app.ui.PaginaInhoud
import nl.tweededivisiepoule.app.ui.PrijzenInhoud
import nl.tweededivisiepoule.app.ui.StatistiekenDeel
import nl.tweededivisiepoule.app.ui.TerugblikInhoud
import nl.tweededivisiepoule.app.ui.VerslagInhoud
import nl.tweededivisiepoule.app.ui.WeetjesDeel
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Schermafbeeldingen van de pagina's en vensters uit fase 2, met verzonnen gegevens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class FaseTweeScreenshotTest {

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

    private fun shot(
        bestand: String,
        wachtOp: String? = null,
        thema: PouleThemaStand = PouleThemaStand.LICHT,
        scroll: Boolean = true,
        inhoud: @Composable (PouleState) -> Unit,
    ) {
        val state = maakState()
        composeRule.setContent {
            PouleTheme(themaStand = thema, accent = PouleAccent.BLAUW, forceerDynamicUit = true) {
                CompositionLocalProvider(LocalNavigatie provides Navigatie()) {
                    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                        if (scroll) {
                            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { inhoud(state) }
                        } else {
                            inhoud(state)
                        }
                    }
                }
            }
        }
        if (wachtOp != null) {
            composeRule.waitUntil(30_000) {
                composeRule.onAllNodesWithText(wachtOp, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/$bestand")
    }

    @Test
    fun club() = shot("10-club.png", scroll = false) { PaginaInhoud(it, Pagina.Club(Proefdata.clubs[0])) }

    @Test
    fun deelnemer() = shot("11-deelnemer.png", scroll = false) { PaginaInhoud(it, Pagina.Deelnemer("Speler 2")) }

    @Test
    fun vergelijk() = shot("12-head-to-head.png", scroll = false) { PaginaInhoud(it, Pagina.Vergelijk(8, "Speler 1", "Speler 3")) }

    @Test
    fun statistieken() = shot("13-statistieken.png", wachtOp = "Per speler") { StatistiekenDeel(it) }

    @Test
    fun weetjes() = shot("14-weetjes.png", thema = PouleThemaStand.DONKER, wachtOp = "Geluk") { WeetjesDeel(it) }

    @Test
    fun terugblik() = shot("15-terugblik.png", scroll = false) { TerugblikInhoud(it, 8) }

    @Test
    fun verslag() = shot("16-verslag.png", scroll = false) { VerslagInhoud(it, 8, "08-5") }

    @Test
    fun nieuws() = shot("17-nieuws.png", scroll = false) { NieuwsLijstInhoud(it) }

    @Test
    fun prijzen() = shot("18-prijzen.png", scroll = false) { PrijzenInhoud(it, "half") }

    @Test
    fun geluk() = shot("19-geluk.png", wachtOp = "netto", scroll = false) { GelukInhoud(it, "Speler 1") }

    @Test
    fun seizoen() = shot("20-jouw-seizoen.png", wachtOp = "Tot en met ronde", scroll = false) { PaginaInhoud(it, Pagina.Seizoen("Speler 1", "half", 7)) }
}
