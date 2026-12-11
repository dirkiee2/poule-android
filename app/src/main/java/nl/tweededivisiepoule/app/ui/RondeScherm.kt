package nl.tweededivisiepoule.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material3.AssistChip
import nl.tweededivisiepoule.app.data.heeftVerslag
import nl.tweededivisiepoule.app.data.reactieAantal
import nl.tweededivisiepoule.app.data.verslag
import nl.tweededivisiepoule.app.data.volgVerslag
import androidx.compose.material3.OutlinedButton
import nl.tweededivisiepoule.app.data.jouwrondeId
import nl.tweededivisiepoule.app.data.terugblikId
import nl.tweededivisiepoule.app.data.tekst
import nl.tweededivisiepoule.app.data.volgReacties
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.OpslagStatus
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.EIGEN_DOELPUNT
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

private data class MakerKeuzeVerzoek(
    val wedstrijd: Wedstrijd,
    val isThuis: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RondeScherm(
    state: PouleState,
    ronde: Int,
    onKiesRonde: (Int) -> Unit,
    binnenRuimte: PaddingValues,
) {
    val scope = rememberCoroutineScope()
    val nummers = state.rondeNummers
    val idx = nummers.indexOf(ronde)
    val wedstrijden = state.wedstrijden(ronde)
    val klaarLijst = state.klaarStatus(ronde)
    val aantalKlaar = klaarLijst.count { it.klaar }
    val mijnPunten = state.rondePunten(ronde, state.ik, liveMee = true)
    val heeftPunten = state.rondeHeeftUitslag(ronde) || state.rondeHeeftLive(ronde)
    val eerstvolgende = wedstrijden.filter { !Tijd.opSlot(it, state.tikMs) && !Tijd.uitgesteld(it) }
        .minOfOrNull { Tijd.aftrap(it) }

    var toonRondeSheet by remember { mutableStateOf(false) }
    var toonUitlegSheet by remember { mutableStateOf(false) }
    var toonKlaarDetails by remember { mutableStateOf(false) }
    var makerVerzoek by remember { mutableStateOf<MakerKeuzeVerzoek?>(null) }

    val ietsBegonnen = wedstrijden.any { Tijd.aftrap(it) - state.tikMs < 2 * 3_600_000L }
    val echtBegonnen = wedstrijden.any { Tijd.begonnen(it, state.tikMs) }
    val nav = LocalNavigatie.current
    LaunchedEffect(ronde, ietsBegonnen) {
        if (ietsBegonnen) {
            state.volgVerslag(ronde)
            state.volgSeizoen(terugblikId(ronde))
            state.volgSeizoen(jouwrondeId(ronde))
            state.volgReacties(ronde)
        }
    }

    // Gespeelde wedstrijden staan standaard ingeklapt; live wedstrijden staan open
    val uitgeklapt = remember(ronde) { mutableStateMapOf<String, Boolean>() }

    // Opslagpil klapt na 3 seconden in na Opgeslagen
    var pilCompact by remember { mutableStateOf(false) }
    LaunchedEffect(state.opslag) {
        if (state.opslag is OpslagStatus.Opgeslagen) {
            pilCompact = false
            delay(3_000L)
            pilCompact = true
        } else {
            pilCompact = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = binnenRuimte.calculateTopPadding() + 8.dp,
                bottom = binnenRuimte.calculateBottomPadding() + 84.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Ronde-kiezer en overzichtskaart
            item(key = "kop") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            IconButton(
                                onClick = { if (idx > 0) onKiesRonde(nummers[idx - 1]) },
                                enabled = idx > 0,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Vorige ronde",
                                )
                            }

                            FilledTonalButton(onClick = { toonRondeSheet = true }) {
                                Text("Ronde $ronde", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Kies ronde",
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            IconButton(
                                onClick = { if (idx >= 0 && idx < nummers.lastIndex) onKiesRonde(nummers[idx + 1]) },
                                enabled = idx >= 0 && idx < nummers.lastIndex,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Volgende ronde",
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { toonKlaarDetails = !toonKlaarDetails }
                                    .padding(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (eerstvolgende != null && eerstvolgende > state.tikMs) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Volgende aftrap ${Tijd.nogTekst(eerstvolgende - state.tikMs)}",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                                Text(
                                    text = "$aantalKlaar van ${state.spelers.size} klaar" +
                                        if (heeftPunten) " · Jij hebt $mijnPunten pnt" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            IconButton(onClick = { toonUitlegSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Uitleg puntentelling",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        AnimatedVisibility(visible = toonKlaarDetails) {
                            val nietKlaar = klaarLijst.filter { !it.klaar }.map { state.naam(it.p) }
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Text(
                                    text = if (nietKlaar.isEmpty()) {
                                        "Iedereen heeft deze ronde compleet ingevuld!"
                                    } else {
                                        "Nog niet klaar: ${nietKlaar.joinToString(", ")}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // 2. Wedstrijden gegroepeerd op dag
            val gegroepeerd = wedstrijden.groupBy { it.date }
            gegroepeerd.forEach { (datum, dagWedstrijden) ->
                item(key = "dag_$datum") {
                    Text(
                        text = Tijd.datumLang(datum),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                }

                items(dagWedstrijden, key = { it.id }) { m ->
                    val opSlot = Tijd.opSlot(m, state.tikMs)
                    val l = state.live(m)
                    val standaardOpen = l != null
                    val open = uitgeklapt[m.id] ?: standaardOpen

                    WedstrijdKaart(
                        state = state,
                        ronde = ronde,
                        wedstrijd = m,
                        opSlot = opSlot,
                        uitgeklapt = open,
                        onToggleUitklap = { uitgeklapt[m.id] = !open },
                        onKiesMaker = { isThuis -> makerVerzoek = MakerKeuzeVerzoek(m, isThuis) },
                    )
                }
            }

            // 3. Rondepunten overzicht onderaan als er uitslagen of live standen zijn
            if (heeftPunten) {
                item(key = "rondepunten") {
                    RondepuntenKaart(state = state, ronde = ronde)
                }
            }

            // 4. Onderaan (`rondeTail`): verloop, Jouw ronde, terugblik en head-to-head
            if (echtBegonnen) {
                item(key = "verloop") { VerloopKaart(state, ronde) }
            }
            item(key = "jouwronde") { JouwRondeKaart(state, ronde) }
            item(key = "terugblik") {
                state.tekst(terugblikId(ronde))?.let { t ->
                    TekstKaart("Terugblik", ronde, t) { nav.toon(Venster.Terugblik(ronde)) }
                }
            }
            if (echtBegonnen && state.spelers.size > 1) {
                item(key = "h2h") {
                    val tegen = state.standaardTegenstander(state.ik)
                    OutlinedButton(
                        onClick = { nav.open(Pagina.Vergelijk(ronde, state.ik, tegen)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Head-to-head") }
                }
            }
        }

        // Zwevende opslagstatuspil onderin
        if (state.opslag != OpslagStatus.Rust) {
            OpslagPil(
                status = state.opslag,
                compact = pilCompact,
                onTik = {
                    if (state.opslag is OpslagStatus.Fout) {
                        scope.launch { state.slaAllesOp() }
                    } else {
                        pilCompact = !pilCompact
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = binnenRuimte.calculateBottomPadding() + 14.dp),
            )
        }
    }

    if (toonRondeSheet) {
        ModalBottomSheet(onDismissRequest = { toonRondeSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Kies een speelronde", style = MaterialTheme.typography.titleLarge)
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(nummers, key = { it }) { r ->
                        val gekozen = r == ronde
                        val live = state.rondeHeeftLive(r)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (gekozen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onKiesRonde(r)
                                    toonRondeSheet = false
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Ronde $r",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (live) {
                                        val sem = LocalPouleKleuren.current
                                        StatusPil("Live", sem.liveContainer, sem.liveOpContainer)
                                    }
                                    if (gekozen) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Gekozen")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (toonUitlegSheet) {
        ModalBottomSheet(onDismissRequest = { toonUitlegSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Puntentelling", style = MaterialTheme.typography.titleLarge)
                PuntenRegel("Exacte uitslag", "10 pnt (WvdD: 12 pnt)")
                PuntenRegel("Winnaar + goals één ploeg / gelijkspel goed", "7 pnt (WvdD: 8 pnt)")
                PuntenRegel("Alleen winnaar goed", "5 pnt (WvdD: 6 pnt)")
                PuntenRegel("Alleen goals van één ploeg goed", "2 pnt")
                PuntenRegel("Eerste doelpuntenmaker goed (WvdD)", "+4 pnt per ploeg")
                Text(
                    text = "Voorspel je dat een ploeg 0 goals maakt en blijft het bij 0, dan krijg je ook +4 punten als je geen doelpuntenmaker invult.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    makerVerzoek?.let { req ->
        val club = if (req.isThuis) req.wedstrijd.home else req.wedstrijd.away
        val groepen = state.selectie(club)
        val huidigeKeuze = state.makerKeuze(ronde, req.wedstrijd).let { if (req.isThuis) it.h else it.a }

        ModalBottomSheet(onDismissRequest = { makerVerzoek = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Eerste doelpuntenmaker · $club",
                    style = MaterialTheme.typography.titleLarge,
                )
                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "leeg") {
                        MakerOptieRij(
                            tekst = "Geen keuze / wissen",
                            gekozen = huidigeKeuze.isBlank(),
                            onClick = {
                                if (req.isThuis) state.zetMaker(ronde, req.wedstrijd, thuis = "")
                                else state.zetMaker(ronde, req.wedstrijd, uit = "")
                                makerVerzoek = null
                            },
                        )
                    }
                    item(key = "ed") {
                        MakerOptieRij(
                            tekst = EIGEN_DOELPUNT,
                            gekozen = huidigeKeuze == EIGEN_DOELPUNT,
                            onClick = {
                                if (req.isThuis) state.zetMaker(ronde, req.wedstrijd, thuis = EIGEN_DOELPUNT)
                                else state.zetMaker(ronde, req.wedstrijd, uit = EIGEN_DOELPUNT)
                                makerVerzoek = null
                            },
                        )
                    }
                    groepen.forEach { groep ->
                        item(key = "groep_${groep.groep}") {
                            Text(
                                text = groep.groep,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(groep.namen, key = { "${groep.groep}_$it" }) { speler ->
                            MakerOptieRij(
                                tekst = speler,
                                gekozen = huidigeKeuze == speler,
                                onClick = {
                                    if (req.isThuis) state.zetMaker(ronde, req.wedstrijd, thuis = speler)
                                    else state.zetMaker(ronde, req.wedstrijd, uit = speler)
                                    makerVerzoek = null
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WedstrijdKaart(
    state: PouleState,
    ronde: Int,
    wedstrijd: Wedstrijd,
    opSlot: Boolean,
    uitgeklapt: Boolean,
    onToggleUitklap: () -> Unit,
    onKiesMaker: (isThuis: Boolean) -> Unit,
) {
    val sem = LocalPouleKleuren.current
    val haptic = LocalHapticFeedback.current
    val live = state.live(wedstrijd)
    val uitgesteld = Tijd.uitgesteld(wedstrijd)
    val (sh, sa) = state.vakjes(ronde, wedstrijd)
    val makers = state.makerKeuze(ronde, wedstrijd)
    val uitFocus = remember { FocusRequester() }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (wedstrijd.isWvdD) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (opSlot) Modifier.clickable(onClick = onToggleUitklap) else Modifier)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Kopregel: tijd, WvdD, uitgesteld of live
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (Tijd.geenNieuweDatum(wedstrijd)) {
                            "Nieuwe datum volgt"
                        } else {
                            wedstrijd.time.ifEmpty { Tijd.STANDAARD_AFTRAP }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (wedstrijd.isWvdD) {
                        StatusPil(
                            tekst = "Wedstrijd van de Dag",
                            achtergrond = MaterialTheme.colorScheme.primaryContainer,
                            voorgrond = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (uitgesteld) {
                        StatusPil(
                            tekst = if (wedstrijd.status == "gestaakt") "Gestaakt" else "Uitgesteld",
                            achtergrond = sem.waarschuwingContainer,
                            voorgrond = sem.waarschuwingOpContainer,
                        )
                    }
                }

                when {
                    live != null -> LivePil(live = live)
                    parseScore(wedstrijd.result) != null -> {
                        Icon(
                            imageVector = if (uitgeklapt) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (uitgeklapt) "Inklappen" else "Uitklappen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    opSlot -> {
                        Text(
                            text = "Begonnen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Clubs + invulvakjes (open) óf uitslag (begonnen/gespeeld)
            if (!opSlot) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClubMetLogo(
                        club = wedstrijd.home,
                        style = MaterialTheme.typography.titleMedium,
                        grootte = 28.dp,
                        gestapeld = true,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )

                    ScoreVakje(
                        waarde = sh,
                        omschrijving = "Doelpunten ${wedstrijd.home}",
                        onWaarde = { nieuw ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.zetScore(ronde, wedstrijd, thuis = nieuw)
                            if (state.snelInvullen && nieuw.length == 1) {
                                runCatching { uitFocus.requestFocus() }
                            }
                        },
                    )
                    Text("–", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ScoreVakje(
                        waarde = sa,
                        omschrijving = "Doelpunten ${wedstrijd.away}",
                        modifier = Modifier.focusRequester(uitFocus),
                        onWaarde = { nieuw ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.zetScore(ronde, wedstrijd, uit = nieuw)
                        },
                    )

                    ClubMetLogo(
                        club = wedstrijd.away,
                        style = MaterialTheme.typography.titleMedium,
                        grootte = 28.dp,
                        gestapeld = true,
                        uit = true,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }

                WedstrijdActies(state, ronde, wedstrijd)

                // Doelpuntenmakers bij WvdD (niet tonen als ploeg op 0 is voorspeld)
                if (wedstrijd.isWvdD) {
                    val hi = sh.toIntOrNull()
                    val ai = sa.toIntOrNull()
                    val toonThuis = hi == null || hi > 0
                    val toonUit = ai == null || ai > 0
                    if (toonThuis || toonUit) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Eerste doelpuntenmaker (+4 pnt)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (toonThuis) {
                                MakerKnopRij(
                                    club = wedstrijd.home,
                                    gekozen = makers.h,
                                    onClick = { onKiesMaker(true) },
                                )
                            }
                            if (toonUit) {
                                MakerKnopRij(
                                    club = wedstrijd.away,
                                    gekozen = makers.a,
                                    onClick = { onKiesMaker(false) },
                                )
                            }
                        }
                    }
                }
            } else {
                // Op slot: toon uitslag/live-stand en jouw voorspelling + punten
                val getoondeStand = when {
                    parseScore(wedstrijd.result) != null -> wedstrijd.result.replace("-", " – ")
                    live != null -> live.score.replace("-", " – ")
                    else -> "–"
                }
                val mijnScore = state.voorspelling(ronde, state.ik)?.scores?.get(wedstrijd.id)
                val mijnUitkomst = state.punten(ronde, wedstrijd, state.ik, liveMee = true)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ClubMetLogo(
                        club = wedstrijd.home,
                        style = MaterialTheme.typography.titleMedium,
                        grootte = 28.dp,
                        gestapeld = true,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = getoondeStand,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    ClubMetLogo(
                        club = wedstrijd.away,
                        style = MaterialTheme.typography.titleMedium,
                        grootte = 28.dp,
                        gestapeld = true,
                        uit = true,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (mijnScore != null) {
                            "Jij: ${mijnScore.replace("-", " – ")}"
                        } else {
                            "Jij: niet ingevuld"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (mijnUitkomst != null) {
                        PuntenPil(uitkomst = mijnUitkomst)
                    }
                }

                WedstrijdActies(state, ronde, wedstrijd)

                // Uitgeklapt: alle 8 voorspellingen
                AnimatedVisibility(visible = uitgeklapt) {
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        if (wedstrijd.isWvdD && (wedstrijd.scorerHome.isNotBlank() || wedstrijd.scorerAway.isNotBlank())) {
                            Text(
                                text = "1e goal: ${wedstrijd.scorerHome.ifBlank { "–" }} / ${wedstrijd.scorerAway.ifBlank { "–" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        state.spelers.forEach { p ->
                            val s = state.voorspelling(ronde, p)?.scores?.get(wedstrijd.id)
                            val c = state.punten(ronde, wedstrijd, p, liveMee = true)
                            val isIk = p == state.ik
                            val nav = LocalNavigatie.current
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { nav.open(Pagina.Deelnemer(p)) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SpelerAvatar(
                                    naam = state.naam(p),
                                    fotoDataUri = state.foto(p),
                                    grootte = 24.dp,
                                    isIk = isIk,
                                )
                                Text(
                                    text = state.naam(p),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isIk) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = s?.replace("-", " – ") ?: "–",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (c != null) {
                                    PuntenPil(uitkomst = c)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreVakje(
    waarde: String,
    omschrijving: String,
    modifier: Modifier = Modifier,
    onWaarde: (String) -> Unit,
) {
    var focus by remember { mutableStateOf(false) }
    val randKleur = if (focus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                BorderStroke(if (focus) 2.dp else 1.dp, randKleur),
                MaterialTheme.shapes.small,
            ),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = waarde,
            onValueChange = { tekst ->
                val cijfers = tekst.filter { it.isDigit() }.take(2)
                if (cijfers != waarde) onWaarde(cijfers)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.titleLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = omschrijving }
                .onFocusChanged { focus = it.isFocused },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (waarde.isEmpty()) {
                        Text(
                            text = "–",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun MakerKnopRij(
    club: String,
    gekozen: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = club,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = gekozen.ifBlank { "Kies speler…" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (gekozen.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MakerOptieRij(
    tekst: String,
    gekozen: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (gekozen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tekst, style = MaterialTheme.typography.bodyLarge)
            if (gekozen) Icon(Icons.Rounded.Check, contentDescription = "Gekozen")
        }
    }
}

@Composable
private fun RondepuntenKaart(
    state: PouleState,
    ronde: Int,
) {
    val winnaars = state.rondeWinnaars(ronde)
    val rijen = state.spelers
        .map { p -> p to state.rondePunten(ronde, p, liveMee = true) }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Rondepunten · Ronde $ronde",
                style = MaterialTheme.typography.titleMedium,
            )
            rijen.forEach { (p, pts) ->
                val isIk = p == state.ik
                val won = p in winnaars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SpelerAvatar(
                        naam = state.naam(p),
                        fotoDataUri = state.foto(p),
                        grootte = 28.dp,
                        isIk = isIk,
                    )
                    Text(
                        text = state.naam(p) + if (won) " 🥇" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isIk || won) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$pts pnt",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun OpslagPil(
    status: OpslagStatus,
    compact: Boolean,
    onTik: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sem = LocalPouleKleuren.current
    val (bg, fg, tekst, icoon) = when (status) {
        OpslagStatus.Rust -> return
        OpslagStatus.Bezig -> Quad(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "Opslaan…",
            null,
        )
        is OpslagStatus.Opgeslagen -> Quad(
            sem.goedGroenContainer,
            sem.goedOpGroenContainer,
            "Opgeslagen",
            Icons.Rounded.CheckCircle,
        )
        is OpslagStatus.Half -> Quad(
            sem.waarschuwingContainer,
            sem.waarschuwingOpContainer,
            "${status.aantal} half ingevuld",
            Icons.Rounded.Warning,
        )
        OpslagStatus.Offline -> Quad(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            "Op toestel bewaard",
            Icons.Rounded.CloudOff,
        )
        is OpslagStatus.Fout -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Opnieuw proberen",
            Icons.Rounded.Refresh,
        )
    }

    Surface(
        onClick = onTik,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        shadowElevation = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 14.dp,
                vertical = 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (status is OpslagStatus.Bezig) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = fg)
            } else if (icoon != null) {
                Icon(imageVector = icoon, contentDescription = tekst, modifier = Modifier.size(18.dp))
            }
            if (!compact) {
                Text(text = tekst, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

@Composable
private fun PuntenRegel(label: String, waarde: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(text = waarde, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Knoppen onder een wedstrijd: Wedstrijdverslag (zodra er iets te zien is) of, vlak voor de aftrap,
 * Opstelling; na de aftrap ook Reacties.
 */
@Composable
private fun WedstrijdActies(state: PouleState, ronde: Int, wedstrijd: Wedstrijd) {
    val nav = LocalNavigatie.current
    val opSlot = Tijd.opSlot(wedstrijd, state.tikMs)
    val binnenkort = !opSlot && Tijd.aftrap(wedstrijd) - state.tikMs in 0..(2 * 3_600_000L)
    val v = state.verslag(ronde, wedstrijd)
    val toonVerslag = opSlot && state.heeftVerslag(ronde, wedstrijd)
    val toonOpstelling = binnenkort && v?.opstelling != null
    val reacties = if (opSlot) state.reactieAantal(ronde, wedstrijd.id) else 0
    if (!toonVerslag && !toonOpstelling && !opSlot) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (toonVerslag || toonOpstelling) {
            AssistChip(
                onClick = { nav.toon(Venster.Verslag(ronde, wedstrijd.id, if (toonOpstelling) 1 else 0)) },
                label = { Text(if (toonOpstelling) "Opstelling" else "Wedstrijdverslag") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Article, null, Modifier.size(18.dp)) },
            )
        }
        if (opSlot) {
            AssistChip(
                onClick = { nav.toon(Venster.Reacties(ronde, wedstrijd.id)) },
                label = { Text(if (reacties > 0) "Reacties · $reacties" else "Reacties") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(18.dp)) },
            )
        }
    }
}
