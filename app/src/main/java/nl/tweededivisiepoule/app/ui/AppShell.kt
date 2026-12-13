package nl.tweededivisiepoule.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.liveBalkInfo
import nl.tweededivisiepoule.app.fout.Foutmelder
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.melding.LinkVerzoek
import nl.tweededivisiepoule.app.data.SessieBeheer
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand

enum class HoofdTab(
    val id: String,
    val titel: String,
    val openIcoon: ImageVector,
    val actiefIcoon: ImageVector,
) {
    THUIS("thuis", "Thuis", Icons.Outlined.Home, Icons.Rounded.Home),
    RONDE("ronde", "Ronde", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    STAND("stand", "Stand", Icons.Outlined.Leaderboard, Icons.Rounded.Leaderboard),
    COMPETITIE("competitie", "Competitie", Icons.Outlined.EmojiEvents, Icons.Rounded.EmojiEvents);

    companion object {
        fun voorId(id: String?): HoofdTab = entries.firstOrNull { it.id == id } ?: THUIS
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    state: PouleState,
    instellingen: PouleInstellingen,
    themaStand: PouleThemaStand,
    onThemaStand: (PouleThemaStand) -> Unit,
    accent: PouleAccent,
    onAccent: (PouleAccent) -> Unit,
    startKeuze: String,
    onStartKeuze: (String) -> Unit,
    claudeMagNaam: Boolean,
    onClaudeMagNaam: (Boolean) -> Unit,
    onUitloggen: () -> Unit,
    initieelTab: HoofdTab = HoofdTab.voorId(startKeuze),
    initieelInstellingenOpen: Boolean = false,
    verzoek: LinkVerzoek? = null,
    onVerzoekKlaar: () -> Unit = {},
    sessie: SessieBeheer? = null,
    onTabGewisseld: (HoofdTab) -> Unit = {},
) {
    var actiefTab by rememberSaveable { mutableStateOf(initieelTab) }
    var gekozenRonde by rememberSaveable { mutableIntStateOf(state.startRonde()) }
    var rondeHandmatig by rememberSaveable { mutableStateOf(false) }
    var instellingenOpen by rememberSaveable { mutableStateOf(initieelInstellingenOpen) }
    var zoekTekst by rememberSaveable { mutableStateOf("") }
    val nav = remember { Navigatie() }
    nav.naarTab = { actiefTab = it }
    // voor "Openen op: Laatst gebruikte tabblad"
    LaunchedEffect(actiefTab) { onTabGewisseld(actiefTab) }
    LaunchedEffect(state.geladen) {
        if (state.geladen && !rondeHandmatig) gekozenRonde = state.startRonde()
    }
    nav.naarRonde = { r ->
        rondeHandmatig = true
        gekozenRonde = r
        actiefTab = HoofdTab.RONDE
    }

    // Aangetikte melding, widget of link: het juiste tabblad, de ronde en eventueel een venster openen
    LaunchedEffect(verzoek) {
        val v = verzoek ?: return@LaunchedEffect
        instellingenOpen = false
        val r = v.ronde
        if (r != null) nav.ronde(r) else nav.tab(HoofdTab.voorId(v.tab))
        when {
            v.terugblik != null -> nav.toon(Venster.Terugblik(v.terugblik))
            v.voorbeschouwing != null -> nav.toon(Venster.Voorbeschouwing(v.voorbeschouwing))
            v.prijzen != null -> nav.toon(Venster.Prijzen(v.prijzen))
        }
        onVerzoekKlaar()
    }

    // De vorige keer liep de app vast: één keer sorry zeggen (de melding gaat vanzelf naar de beheerder)
    var excuus by remember { mutableStateOf(Foutmelder.vorigeKeerVastgelopen) }
    if (excuus) {
        AlertDialog(
            onDismissRequest = { excuus = false; Foutmelder.excuusGezien() },
            confirmButton = { TextButton(onClick = { excuus = false; Foutmelder.excuusGezien() }) { Text("Oké") } },
            title = { Text("Sorry, de app liep vast") },
            text = { Text("Dit is automatisch gemeld aan de beheerder, samen met wat je aan het doen was.") },
        )
    }

    if (instellingenOpen) {
        BackHandler { instellingenOpen = false }
        InstellingenScherm(
            state = state,
            instellingen = instellingen,
            themaStand = themaStand,
            onThemaStand = onThemaStand,
            accent = accent,
            onAccent = onAccent,
            startKeuze = startKeuze,
            onStartKeuze = onStartKeuze,
            sessie = sessie,
            claudeMagNaam = claudeMagNaam,
            onClaudeMagNaam = onClaudeMagNaam,
            onUitloggen = {
                instellingenOpen = false
                onUitloggen()
            },
            onTerug = { instellingenOpen = false },
        )
        return
    }

    val openBadge = state.openTeVullenAantal()
    val scrollGedrag = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    CompositionLocalProvider(LocalNavigatie provides nav) {
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollGedrag.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                LargeTopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (actiefTab == HoofdTab.THUIS) {
                                    "${Tijd.groet(state.tikMs)}, ${state.naam(state.ik)}"
                                } else {
                                    actiefTab.titel
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (actiefTab == HoofdTab.THUIS) {
                                Text(
                                    text = "Tweede Divisie Poule · ${state.seizoenJaren ?: "2026/27"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { nav.zoekOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Zoeken in de poule",
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(CircleShape)
                                .clickable { instellingenOpen = true }
                                .semantics { contentDescription = "Instellingen openen" },
                        ) {
                            SpelerAvatar(
                                naam = state.naam(state.ik),
                                fotoDataUri = state.mijnProfiel.foto,
                                grootte = 36.dp,
                                isIk = true,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    scrollBehavior = scrollGedrag,
                )
            },
            bottomBar = {
                Column {
                state.liveBalkInfo()?.let { info -> LiveBalk(info) { nav.ronde(info.ronde) } }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    HoofdTab.entries.forEach { tab ->
                        val gekozen = tab == actiefTab
                        NavigationBarItem(
                            selected = gekozen,
                            onClick = { Foutmelder.stap("tabblad ${tab.id}"); actiefTab = tab },
                            icon = {
                                if (tab == HoofdTab.RONDE && openBadge > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("$openBadge")
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (gekozen) tab.actiefIcoon else tab.openIcoon,
                                            contentDescription = tab.titel,
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (gekozen) tab.actiefIcoon else tab.openIcoon,
                                        contentDescription = tab.titel,
                                    )
                                }
                            },
                            label = { Text(tab.titel) },
                        )
                    }
                }
                }
            },
        ) { binnenRuimte ->
            when (actiefTab) {
                HoofdTab.THUIS -> ThuisScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
                    onOpenRonde = { r ->
                        rondeHandmatig = true
                        gekozenRonde = r
                        actiefTab = HoofdTab.RONDE
                    },
                    onOpenStand = { actiefTab = HoofdTab.STAND },
                    onStopProef = if (state.proef) onUitloggen else null,
                )
                HoofdTab.RONDE -> RondeScherm(
                    state = state,
                    ronde = gekozenRonde,
                    onKiesRonde = {
                        rondeHandmatig = true
                        gekozenRonde = it
                    },
                    binnenRuimte = binnenRuimte,
                )
                HoofdTab.STAND -> StandScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
                )
                HoofdTab.COMPETITIE -> CompetitieScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
                )
            }
        }

        if (nav.zoekOpen) {
            BackHandler { nav.zoekOpen = false }
            ZoekScherm(
                state = state,
                tekst = zoekTekst,
                onTekst = { zoekTekst = it },
                onSluit = { nav.zoekOpen = false },
            )
        }

        // Pagina's (deelnemer, club, voetballer, …) schuiven over de tabbladen heen.
        AnimatedContent(
            targetState = nav.boven,
            transitionSpec = {
                if (targetState != null && (initialState == null || nav.stapel.contains(initialState))) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith fadeOut()
                } else {
                    fadeIn() togetherWith (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "pagina",
        ) { pagina ->
            if (pagina != null) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    PaginaInhoud(state, pagina)
                }
            }
        }

        nav.venster?.let { v -> VensterHost(state, v) }
    }
    }
}

/** Kiest het scherm bij een pagina op de stapel. */
@Composable
fun PaginaInhoud(state: PouleState, pagina: Pagina) {
    when (pagina) {
        is Pagina.Deelnemer -> DeelnemerPagina(state, pagina.p)
        is Pagina.DeelnemerRonde -> DeelnemerRondePagina(state, pagina.p, pagina.r)
        is Pagina.Club -> ClubPagina(state, pagina.club)
        is Pagina.Voetballer -> VoetballerPagina(state, pagina.club, pagina.naam)
        is Pagina.Vergelijk -> VergelijkPagina(state, pagina.r, pagina.a, pagina.b)
        is Pagina.Seizoen -> SeizoenVerhaal(state, pagina.p, pagina.soort, pagina.tot)
    }
}

/** Het open venster (Material 3 `ModalBottomSheet`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VensterHost(state: PouleState, v: Venster) {
    val nav = LocalNavigatie.current
    if (v is Venster.Foto) {
        FotoVenster(state, v.p) { nav.sluitVenster() }
        return
    }
    // `key`: een nieuw venster (of terug naar het vorige) krijgt een eigen, open venster
    key(v) {
    ModalBottomSheet(
        onDismissRequest = { nav.sluitVenster() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        when (v) {
            is Venster.Verslag -> VerslagInhoud(state, v.r, v.mid, v.tab)
            is Venster.Terugblik -> TerugblikInhoud(state, v.r)
            is Venster.Voorbeschouwing -> VoorbeschouwingInhoud(state, v.r)
            is Venster.Nieuws -> NieuwsInhoud(state, v.id)
            Venster.NieuwsLijst -> NieuwsLijstInhoud(state)
            is Venster.Reacties -> ReactieInhoud(state, v.r, v.mid, v.p)
            is Venster.Prijzen -> PrijzenInhoud(state, v.soort)
            is Venster.Geluk -> GelukInhoud(state, v.p)
            is Venster.Foto -> Unit
        }
    }
    }
}
