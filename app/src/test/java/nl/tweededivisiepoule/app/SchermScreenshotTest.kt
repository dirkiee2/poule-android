package nl.tweededivisiepoule.app

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.AppShell
import nl.tweededivisiepoule.app.ui.HoofdTab
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SchermScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val kern: PouleKern by lazy {
        val prop = System.getProperty("poule.kern.dir")
        val map = if (!prop.isNullOrBlank()) File(prop) else File("kern")
        PouleKern(File(map, "punten.mjs").readText())
    }

    private fun maakProefState(): PouleState {
        val nu = Tijd.ams("2026-10-17", "15:00")!!
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        return PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = kern,
            scope = scope,
            nuMsInit = nu,
        )
    }

    private fun neemShot(
        bestand: String,
        thema: PouleThemaStand = PouleThemaStand.LICHT,
        accent: PouleAccent = PouleAccent.BLAUW,
        tab: HoofdTab = HoofdTab.THUIS,
        instellingenOpen: Boolean = false,
    ) {
        val state = maakProefState()
        val inst = PouleInstellingen(spelers = Proefdata.spelers, webadres = "https://voorbeeld.web.app")
        composeRule.setContent {
            PouleTheme(
                themaStand = thema,
                accent = accent,
                forceerDynamicUit = true,
            ) {
                AppShell(
                    state = state,
                    instellingen = inst,
                    themaStand = thema,
                    onThemaStand = {},
                    accent = accent,
                    onAccent = {},
                    startTab = tab,
                    onStartTab = {},
                    claudeMagNaam = true,
                    onClaudeMagNaam = {},
                    onUitloggen = {},
                    initieelTab = tab,
                    initieelInstellingenOpen = instellingenOpen,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/$bestand")
    }

    @Test
    fun thuisLichtBlauw() = neemShot("01-thuis-licht-blauw.png", PouleThemaStand.LICHT, PouleAccent.BLAUW, HoofdTab.THUIS)

    @Test
    fun thuisDonkerBlauw() = neemShot("02-thuis-donker-blauw.png", PouleThemaStand.DONKER, PouleAccent.BLAUW, HoofdTab.THUIS)

    @Test
    fun thuisLichtGroen() = neemShot("03-thuis-licht-groen.png", PouleThemaStand.LICHT, PouleAccent.GROEN, HoofdTab.THUIS)

    @Test
    fun rondeLicht() = neemShot("04-ronde-licht.png", PouleThemaStand.LICHT, PouleAccent.BLAUW, HoofdTab.RONDE)

    @Test
    fun standLicht() = neemShot("05-stand-licht.png", PouleThemaStand.LICHT, PouleAccent.BLAUW, HoofdTab.STAND)

    @Test
    fun competitieLicht() = neemShot("06-competitie-licht.png", PouleThemaStand.LICHT, PouleAccent.BLAUW, HoofdTab.COMPETITIE)

    @Test
    fun instellingenDonker() = neemShot(
        bestand = "07-instellingen-donker.png",
        thema = PouleThemaStand.DONKER,
        accent = PouleAccent.BLAUW,
        instellingenOpen = true,
    )
}
