package nl.tweededivisiepoule.app

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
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

    @Test
    fun thuisLichtBlauw() {
        composeRule.setContent {
            PouleTheme(
                themaStand = PouleThemaStand.LICHT,
                accent = PouleAccent.BLAUW,
                forceerDynamicUit = true,
            ) {
                AppShell(
                    themaStand = PouleThemaStand.LICHT,
                    onThemaStand = {},
                    accent = PouleAccent.BLAUW,
                    onAccent = {},
                    kernGezond = true,
                    aantalSpelers = 8,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/01-thuis-licht-blauw.png")
    }

    @Test
    fun thuisDonkerBlauw() {
        composeRule.setContent {
            PouleTheme(
                themaStand = PouleThemaStand.DONKER,
                accent = PouleAccent.BLAUW,
                forceerDynamicUit = true,
            ) {
                AppShell(
                    themaStand = PouleThemaStand.DONKER,
                    onThemaStand = {},
                    accent = PouleAccent.BLAUW,
                    onAccent = {},
                    kernGezond = true,
                    aantalSpelers = 8,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/02-thuis-donker-blauw.png")
    }

    @Test
    fun thuisLichtGroen() {
        composeRule.setContent {
            PouleTheme(
                themaStand = PouleThemaStand.LICHT,
                accent = PouleAccent.GROEN,
                forceerDynamicUit = true,
            ) {
                AppShell(
                    themaStand = PouleThemaStand.LICHT,
                    onThemaStand = {},
                    accent = PouleAccent.GROEN,
                    onAccent = {},
                    kernGezond = true,
                    aantalSpelers = 8,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/03-thuis-licht-groen.png")
    }

    @Test
    fun rondeLicht() {
        composeRule.setContent {
            PouleTheme(
                themaStand = PouleThemaStand.LICHT,
                accent = PouleAccent.BLAUW,
                forceerDynamicUit = true,
            ) {
                AppShell(
                    themaStand = PouleThemaStand.LICHT,
                    onThemaStand = {},
                    accent = PouleAccent.BLAUW,
                    onAccent = {},
                    kernGezond = true,
                    aantalSpelers = 8,
                    initieelTab = HoofdTab.RONDE,
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/04-ronde-licht.png")
    }
}
