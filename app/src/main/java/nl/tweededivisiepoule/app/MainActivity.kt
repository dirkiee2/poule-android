package nl.tweededivisiepoule.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SessieBeheer
import nl.tweededivisiepoule.app.data.SessieFase
import nl.tweededivisiepoule.app.data.widgetGegevens
import nl.tweededivisiepoule.app.fout.Foutmelder
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.melding.LinkVerzoek
import nl.tweededivisiepoule.app.melding.Meldingen
import nl.tweededivisiepoule.app.melding.Registratie
import nl.tweededivisiepoule.app.ui.AppShell
import nl.tweededivisiepoule.app.ui.ClubLogos
import nl.tweededivisiepoule.app.ui.HoofdTab
import nl.tweededivisiepoule.app.ui.KoppelScherm
import nl.tweededivisiepoule.app.ui.LoginScherm
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand
import nl.tweededivisiepoule.app.ui.theme.PouleTheme
import nl.tweededivisiepoule.app.widget.WidgetOpslag

@OptIn(FlowPreview::class)
class MainActivity : ComponentActivity() {
    /** Wat een aangetikte melding, widget of link wil openen; AppShell voert het uit en maakt het weer leeg. */
    private var verzoek by mutableStateOf<LinkVerzoek?>(null)

    private fun leesVerzoek(intent: Intent?): LinkVerzoek? {
        intent ?: return null
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val notifId = intent.getIntExtra(Meldingen.EXTRA_NOTIF_ID, 0)
        if (notifId != 0) {
            runCatching { androidx.core.app.NotificationManagerCompat.from(applicationContext).cancel(notifId) }
        }
        intent.getStringExtra(Meldingen.EXTRA_URL)?.let { return LinkVerzoek.vanLink(it) }
        intent.getStringExtra("url")?.let { return LinkVerzoek.vanLink(it) }
        return LinkVerzoek.vanUri(intent.data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        leesVerzoek(intent)?.let { verzoek = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Foutmelder.installeer(applicationContext)
        Meldingen.maakKanalen(applicationContext)
        if (savedInstanceState == null) verzoek = leesVerzoek(intent)
        enableEdgeToEdge()

        val prefs = getSharedPreferences("poule_voorkeuren", Context.MODE_PRIVATE)
        val instellingen = PouleInstellingen.laad(applicationContext)
        ClubLogos.stel(applicationContext, instellingen.webadres)
        val kern = PouleKern.laadUitAssets(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            var themaStand by rememberSaveable {
                mutableStateOf(PouleThemaStand.voorId(prefs.getString("thema", "auto")))
            }
            var accent by rememberSaveable {
                mutableStateOf(PouleAccent.voorId(prefs.getString("accent", "telefoon")))
            }
            var startKeuze by rememberSaveable {
                mutableStateOf(geldigeStart(prefs.getString("startTab", "thuis")))
            }
            // tabblad waarop de app opent (bij "last": waar je de vorige keer was)
            val eersteTab = rememberSaveable {
                val k = geldigeStart(prefs.getString("startTab", "thuis"))
                HoofdTab.voorId(if (k == "last") prefs.getString("laatsteTab", "thuis") else k).id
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

                        // Meldingen: de eerste keer om toestemming vragen, daarna dit toestel aanmelden
                        val toestemming = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                            scope.launch { Registratie.bijwerken(applicationContext, fase.naam) }
                        }
                        LaunchedEffect(fase.naam, fase.proef) {
                            if (fase.proef) return@LaunchedEffect
                            if (Build.VERSION.SDK_INT >= 33 && !Meldingen.toegestaan(applicationContext) &&
                                !prefs.getBoolean("meldingGevraagd", false)
                            ) {
                                prefs.edit().putBoolean("meldingGevraagd", true).apply()
                                toestemming.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                Registratie.bijwerken(applicationContext, fase.naam)
                            }
                        }
                        // Terug in de app: klok verversen en meldingen opnieuw aanmelden
                        LifecycleResumeEffect(pouleState, fase.naam, fase.proef) {
                            pouleState.verversTijd()
                            if (!fase.proef) scope.launch { Registratie.bijwerken(applicationContext, fase.naam) }
                            onPauseOrDispose {}
                        }
                        // Widgets op het startscherm bijwerken als er iets verandert (niet in de proefmodus)
                        LaunchedEffect(pouleState, fase.proef) {
                            if (fase.proef) return@LaunchedEffect
                            snapshotFlow { listOf<Any?>(pouleState.geladen, pouleState.rondes, pouleState.voorspellingen, pouleState.predStatus, pouleState.liveStanden, pouleState.liveFs, pouleState.tikMs / 60_000L) }
                                .debounce(1_500)
                                .collectLatest {
                                    val g = withContext(Dispatchers.Default) { runCatching { pouleState.widgetGegevens() }.getOrNull() }
                                    if (g != null) WidgetOpslag.bewaar(applicationContext, g)
                                }
                        }
                        // Liep de app de vorige keer vast? Dan nu de melding naar de beheerder sturen
                        LaunchedEffect(pouleState.hulpUrl, fase.proef) {
                            if (!fase.proef) Foutmelder.verstuur(pouleState.hulpUrl)
                        }

                        // Sync profielthema zodra Firestore profiel geladen is (alleen als profiel iets anders heeft)
                        LaunchedEffect(pouleState.geladen, pouleState.mijnProfiel.theme, pouleState.mijnProfiel.accent, pouleState.mijnProfiel.startTab) {
                            if (!fase.proef && pouleState.geladen) {
                                val pt = PouleThemaStand.voorId(pouleState.mijnProfiel.theme)
                                val pa = PouleAccent.voorId(pouleState.mijnProfiel.accent)
                                val ps = geldigeStart(pouleState.mijnProfiel.startTab)
                                themaStand = pt
                                accent = pa
                                startKeuze = ps
                                prefs.edit()
                                    .putString("thema", pt.id)
                                    .putString("accent", pa.id)
                                    .putString("startTab", ps)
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
                            startKeuze = startKeuze,
                            onStartKeuze = { nieuw ->
                                startKeuze = nieuw
                                prefs.edit().putString("startTab", nieuw).apply()
                            },
                            initieelTab = HoofdTab.voorId(eersteTab),
                            sessie = sessie,
                            onTabGewisseld = { t -> prefs.edit().putString("laatsteTab", t.id).apply() },
                            claudeMagNaam = sessie.claudeMagNaam,
                            onClaudeMagNaam = { aan ->
                                scope.launch { sessie.zetClaudeMagNaam(aan) }
                            },
                            onUitloggen = { sessie.uitloggen() },
                            verzoek = verzoek,
                            onVerzoekKlaar = { verzoek = null },
                        )
                    }
                }
            }
        }
    }
}

/** Een geldige keuze voor "Openen op" (thuis, last, ronde, stand of competitie). */
private fun geldigeStart(id: String?): String =
    if (id == "last" || HoofdTab.entries.any { it.id == id }) id!! else "thuis"
