package nl.tweededivisiepoule.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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
import nl.tweededivisiepoule.app.ui.ClubLogos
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

    private fun maakProefState(tijd: String = "15:00"): PouleState {
        val nu = Tijd.ams("2026-10-17", tijd)!!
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
        metLogos: Boolean = false,
        tijd: String = "15:00",
        scrollNaarInvullen: Boolean = false,
    ) {
        if (metLogos) {
            Proefdata.clubs.forEachIndexed { i, club -> ClubLogos.zetInGeheugen(club, nepLogo(i)) }
        }
        val state = maakProefState(tijd)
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
                    startKeuze = tab.id,
                    onStartKeuze = {},
                    claudeMagNaam = true,
                    onClaudeMagNaam = {},
                    onUitloggen = {},
                    initieelTab = tab,
                    initieelInstellingenOpen = instellingenOpen,
                )
            }
        }
        if (scrollNaarInvullen) {
            composeRule.onAllNodes(hasScrollToNodeAction()).onFirst()
                .performScrollToNode(hasContentDescription("Doelpunten", substring = true))
            composeRule.onAllNodes(hasScrollToNodeAction()).onFirst()
                .performTouchInput { swipeUp(startY = bottom * 0.6f, endY = bottom * 0.4f) }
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
    fun rondeMetLogos() = neemShot("08-ronde-logos.png", tab = HoofdTab.RONDE, metLogos = true)

    @Test
    fun rondeInvullenMetLogos() = neemShot("09-ronde-invullen-logos.png", tab = HoofdTab.RONDE, metLogos = true, scrollNaarInvullen = true)

    /** Verzonnen logo: gekleurd schildje (echte logo's komen nooit in deze openbare repository). */
    private fun nepLogo(i: Int): Bitmap {
        val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val verf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.HSVToColor(floatArrayOf(i * 47f % 360, 0.7f, 0.8f)) }
        Canvas(bmp).drawRoundRect(8f, 4f, 88f, 92f, 20f, 20f, verf)
        return bmp
    }

    @Test
    fun instellingenDonker() = neemShot(
        bestand = "07-instellingen-donker.png",
        thema = PouleThemaStand.DONKER,
        accent = PouleAccent.BLAUW,
        instellingenOpen = true,
    )
}
