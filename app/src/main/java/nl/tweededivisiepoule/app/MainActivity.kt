package nl.tweededivisiepoule.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SessieBeheer
import nl.tweededivisiepoule.app.data.SessieFase
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.ui.AppShell
import nl.tweededivisiepoule.app.ui.HoofdTab
import nl.tweededivisiepoule.app.ui.KoppelScherm
import nl.tweededivisiepoule.app.ui.LoginScherm
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences("poule_voorkeuren", Context.MODE_PRIVATE)
        val instellingen = PouleInstellingen.laad(applicationContext)
        val kern = PouleKern.laadUitAssets(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            var themaStand by rememberSaveable {
                mutableStateOf(PouleThemaStand.voorId(prefs.getString("thema", "auto")))
            }
            var accent by rememberSaveable {
                mutableStateOf(PouleAccent.voorId(prefs.getString("accent", "telefoon")))
            }
            var startTab by rememberSaveable {
                mutableStateOf(HoofdTab.voorId(prefs.getString("startTab", "thuis")))
            }

            val sessie = remember {
                SessieBeheer(
                    context = applicationContext,
                    instellingen = instellingen,
                    scope = scope,
                    prefs = prefs,
                )
            }
            DisposableEffect(sessie) {
                onDispose { sessie.stop() }
            }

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

            PouleTheme(
                themaStand = themaStand,
                accent = accent,
            ) {
                when (val fase = sessie.fase) {
                    SessieFase.Laden -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    SessieFase.Uitgelogd -> LoginScherm(sessie = sessie)

                    SessieFase.Koppelen -> KoppelScherm(sessie = sessie)

                    is SessieFase.Ingelogd -> {
                        val pouleState = remember(fase.naam, fase.proef) {
                            PouleState(
                                ik = fase.naam,
                                spelers = sessie.spelers,
                                email = sessie.email,
                                proef = fase.proef,
                                kern = kern,
                                scope = scope,
                                prefs = prefs,
                            )
                        }
                        DisposableEffect(pouleState) {
                            onDispose { pouleState.stop() }
                        }

                        // Sync profielthema zodra Firestore profiel geladen is (alleen als profiel iets anders heeft)
                        LaunchedEffect(pouleState.mijnProfiel.theme, pouleState.mijnProfiel.accent, pouleState.mijnProfiel.startTab) {
                            if (!fase.proef && pouleState.geladen) {
                                val pt = PouleThemaStand.voorId(pouleState.mijnProfiel.theme)
                                val pa = PouleAccent.voorId(pouleState.mijnProfiel.accent)
                                val ps = HoofdTab.voorId(pouleState.mijnProfiel.startTab)
                                themaStand = pt
                                accent = pa
                                startTab = ps
                                prefs.edit()
                                    .putString("thema", pt.id)
                                    .putString("accent", pa.id)
                                    .putString("startTab", ps.id)
                                    .apply()
                            }
                        }

                        AppShell(
                            state = pouleState,
                            instellingen = instellingen,
                            themaStand = themaStand,
                            onThemaStand = { nieuw ->
                                themaStand = nieuw
                                prefs.edit().putString("thema", nieuw.id).apply()
                            },
                            accent = accent,
                            onAccent = { nieuw ->
                                accent = nieuw
                                prefs.edit().putString("accent", nieuw.id).apply()
                            },
                            startTab = startTab,
                            onStartTab = { nieuw ->
                                startTab = nieuw
                                prefs.edit().putString("startTab", nieuw.id).apply()
                            },
                            claudeMagNaam = sessie.claudeMagNaam,
                            onClaudeMagNaam = { aan ->
                                scope.launch { sessie.zetClaudeMagNaam(aan) }
                            },
                            onUitloggen = { sessie.uitloggen() },
                        )
                    }
                }
            }
        }
    }
}
