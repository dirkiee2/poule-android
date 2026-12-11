package nl.tweededivisiepoule.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.ui.AppShell
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val instellingen = PouleInstellingen.laad(applicationContext)

        setContent {
            var themaStand by rememberSaveable { mutableStateOf(PouleThemaStand.AUTOMATISCH) }
            var accent by rememberSaveable { mutableStateOf(PouleAccent.TELEFOON) }
            var kernGezond by remember { mutableStateOf(false) }

            val donker = when (themaStand) {
                PouleThemaStand.AUTOMATISCH -> isSystemInDarkTheme()
                PouleThemaStand.LICHT -> false
                PouleThemaStand.DONKER -> true
            }

            DisposableEffect(donker) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT, // check-material: ignore=hardcoded-color
                        Color.TRANSPARENT, // check-material: ignore=hardcoded-color
                    ) { donker },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT, // check-material: ignore=hardcoded-color
                        Color.TRANSPARENT, // check-material: ignore=hardcoded-color
                    ) { donker },
                )
                onDispose {}
            }

            LaunchedEffect(Unit) {
                kernGezond = withContext(Dispatchers.Default) {
                    runCatching {
                        val kern = PouleKern.laadUitAssets(applicationContext)
                        kern.calcJson(
                            """{"id":"01-1","type":"Normaal","result":"2-1"}""",
                            """{"scores":{"01-1":"2-1"}}""",
                        )?.pts == 10
                    }.getOrDefault(false)
                }
            }

            PouleTheme(
                themaStand = themaStand,
                accent = accent,
            ) {
                AppShell(
                    themaStand = themaStand,
                    onThemaStand = { themaStand = it },
                    accent = accent,
                    onAccent = { accent = it },
                    kernGezond = kernGezond,
                    aantalSpelers = instellingen.spelers.size,
                )
            }
        }
    }
}
