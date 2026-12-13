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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.OpslagStatus
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.heeftConcept
import nl.tweededivisiepoule.app.data.ingevuld
import nl.tweededivisiepoule.app.data.jouwrondeId
import nl.tweededivisiepoule.app.data.magTussenstand
import nl.tweededivisiepoule.app.data.tekst
import nl.tweededivisiepoule.app.data.terugblikId
import nl.tweededivisiepoule.app.data.verslag
import nl.tweededivisiepoule.app.data.volgReacties
import nl.tweededivisiepoule.app.data.volgVerslag
import nl.tweededivisiepoule.app.data.wordtGespeeld
import nl.tweededivisiepoule.app.model.EIGEN_DOELPUNT
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.isEigenDoelpunt
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.zelfdeNaam
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/**
 * Tabblad Ronde: invullen en bekijken in één scherm (`vRonde` in de webapp, RondeScherm.swift in de iPhone-app).
 * Per wedstrijd één kaart die meeverandert: vóór de aftrap de invulvakjes (wedstrijden met dezelfde aftrap
 * samen in één kaart), daarna de stand, jouw punten en de voorspellingen van iedereen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RondeScherm(
    state: PouleState,
    ronde: Int,
    onKiesRonde: (Int) -> Unit,
    binnenRuimte: PaddingValues,
) {
    val scope = rememberCoroutineScope()
    val nav = LocalNavigatie.current
    val focusManager = LocalFocusManager.current
    val lijst = rememberLazyListState()
    val nummers = state.rondeNummers
    val idx = nummers.indexOf(ronde)
    val ms = state.wedstrijden(ronde)
    val open = ms.filter { !Tijd.opSlot(it, state.tikMs) }

    var toonRondeSheet by remember { mutableStateOf(false) }
    var toonPlaatje by remember { mutableStateOf(false) }
    var allesOpen by remember(ronde) { mutableStateOf(false) }
    val uitgeklapt = remember(ronde) { mutableStateMapOf<String, Boolean>() }
    val velden = remember(ronde) { mutableMapOf<String, FocusRequester>() }

    val ietsBegonnen = ms.any { Tijd.aftrap(it) - state.tikMs < 2 * 3_600_000L }
    LaunchedEffect(ronde, ietsBegonnen) {
        if (ietsBegonnen) {
            state.volgVerslag(ronde)
            state.volgSeizoen(terugblikId(ronde))
            state.volgReacties(ronde)
            if (state.rondeHeeftUitslag(ronde)) state.volgSeizoen(jouwrondeId(ronde))
        }
    }

    // Open velden in volgorde (voor snel invullen en "x wedstrijden open ↓")
    val veldVolgorde = open.flatMap { listOf("${it.id}:h", "${it.id}:a") }
    fun volgende(sleutel: String) {
        val i = veldVolgorde.indexOf(sleutel)
        val n = veldVolgorde.getOrNull(i + 1)
        if (n != null) runCatching { velden[n]?.requestFocus() } else focusManager.clearFocus()
    }

    // De regels van het scherm, met een sleutel (zo kunnen we naar een wedstrijd scrollen)
    val regels = mutableListOf<Pair<String, @Composable () -> Unit>>()
    regels += "titel" to {
        RondeTitel(
            ronde = ronde,
            datums = rondeDatums(ms),
            vorigeKan = idx > 0,
            volgendeKan = idx >= 0 && idx < nummers.lastIndex,
            onVorige = { focusManager.clearFocus(); onKiesRonde(nummers[idx - 1]) },
            onVolgende = { focusManager.clearFocus(); onKiesRonde(nummers[idx + 1]) },
            onKies = { toonRondeSheet = true },
        )
    }

    val blokken = blokken(ms, state.tikMs)
    fun naarOntbrekend() {
        for (m in open) {
            val (h, a) = state.vakjes(ronde, m)
            val veld = when {
                h.isEmpty() -> "${m.id}:h"
                a.isEmpty() -> "${m.id}:a"
                else -> null
            } ?: continue
            val blok = blokken.firstOrNull { b -> b is Blok.Open && b.ms.any { it.id == m.id } } ?: return
            val i = regels.indexOfFirst { it.first == blok.sleutel }
            scope.launch {
                if (i >= 0) lijst.animateScrollToItem(i)
                delay(150)
                runCatching { velden[veld]?.requestFocus() }
            }
            return
        }
        // Alle scores ingevuld: controleer ook of er bij een open WvdD nog een doelpuntenmaker ontbreekt
        for (m in open) {
            if (!m.isWvdD) continue
            val (h, a) = state.vakjes(ronde, m)
            val hi = h.toIntOrNull() ?: continue
            val ai = a.toIntOrNull() ?: continue
            val k = state.makerKeuze(ronde, m)
            if ((hi > 0 && k.h.isBlank()) || (ai > 0 && k.a.isBlank())) {
                val blok = blokken.firstOrNull { b -> b is Blok.Open && b.ms.any { it.id == m.id } } ?: return
                val i = regels.indexOfFirst { it.first == blok.sleutel }
                scope.launch { if (i >= 0) lijst.animateScrollToItem(i) }
                return
            }
        }
    }

    when {
        !state.geladen && state.laadFout != null -> regels += "fout" to {
            LegeMelding("Laden lukt niet", state.laadFout.orEmpty())
        }
        !state.geladen -> regels += "laden" to {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        ms.isEmpty() -> regels += "leeg" to {
            LegeMelding("Geen wedstrijden", "In deze ronde staan nog geen wedstrijden.")
        }
        else -> {
            regels += "kop" to {
                RondeKopKaart(state, ronde, open.filter { !Tijd.uitgesteld(it) }, ::naarOntbrekend)
            }
            val o = state.openRonde()
            if (o > ronde && open.isEmpty() && state.wordtGespeeld(ronde)) {
                regels += "nuGespeeld" to {
                    val k = state.wedstrijden(o).filter { !Tijd.opSlot(it, state.tikMs) }.minOfOrNull { Tijd.aftrap(it) }
                    ZachtVlak {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Deze ronde wordt nu gespeeld. Ronde $o staat al open" +
                                    (k?.let { ", eerste wedstrijd " + Tijd.datumKort(Tijd.dag(it)) } ?: "") + ".",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = { onKiesRonde(o) }) { Text("Ronde $o invullen") }
                        }
                    }
                }
            }
            if (ms.size > 1 && ms.all { it.isWvdD }) {
                regels += "superronde" to {
                    ZachtVlak {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Superronde! ") }
                                append(
                                    "Alle wedstrijden zijn deze ronde een Wedstrijd van de Dag: 12 punten voor een exacte uitslag " +
                                        "en bij elke wedstrijd +4 per goede eerste doelpuntenmaker.",
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (open.isNotEmpty()) {
                regels += "pasNaAftrap" to {
                    Text(
                        "Voorspellingen van anderen zie je pas na de aftrap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            val gespeeld = ms.count { Tijd.opSlot(it, state.tikMs) && parseScore(it.result) != null }
            if (gespeeld > 1) {
                regels += "allesOpen" to {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (allesOpen) "$gespeeld gespeelde wedstrijden" else "$gespeeld gespeelde wedstrijden zijn ingeklapt",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            allesOpen = !allesOpen
                            uitgeklapt.clear()
                        }) { Text(if (allesOpen) "Alles inklappen" else "Alles uitklappen") }
                    }
                }
            }
            blokken.forEach { blok ->
                when (blok) {
                    is Blok.Open -> regels += blok.sleutel to {
                        OpenKaart(state, ronde, blok, velden, ::volgende)
                    }
                    is Blok.Dicht -> regels += blok.sleutel to {
                        val m = blok.m
                        val openGezet = uitgeklapt[m.id] ?: allesOpen
                        DichtKaart(
                            state = state,
                            ronde = ronde,
                            m = m,
                            ingeklapt = parseScore(m.result) != null && !openGezet,
                            wissel = { uitgeklapt[m.id] = !openGezet },
                        )
                    }
                }
            }
            // onderaan (`rondeTail`): punten, verloop, jouw ronde, terugblik, rondeoverzicht, head-to-head
            if (ms.any { Tijd.opSlot(it, state.tikMs) }) regels += "punten" to { RondePuntenKaart(state, ronde) }
            if (ms.any { Tijd.begonnen(it, state.tikMs) }) regels += "verloop" to { VerloopKaart(state, ronde) }
            regels += "jouwronde" to { JouwRondeKaart(state, ronde) }
            state.tekst(terugblikId(ronde))?.let { t ->
                regels += "terugblik" to { TekstKaart("Terugblik", ronde, t) { nav.toon(Venster.Terugblik(ronde)) } }
            }
            if (state.rondeHeeftUitslag(ronde)) {
                regels += "plaatje" to { ActieKaart("Rondeoverzicht", "Deel", vol = true) { toonPlaatje = true } }
            }
            if (state.spelers.size > 1 && nummers.any { state.rondeHeeftUitslag(it) }) {
                regels += "h2h" to {
                    ActieKaart("Twee spelers vergelijken", "Head-to-head", vol = false) {
                        nav.open(Pagina.Vergelijk(ronde, state.ik, state.standaardTegenstander(state.ik)))
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lijst,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = binnenRuimte.calculateTopPadding() + 8.dp,
                bottom = binnenRuimte.calculateBottomPadding() + 84.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(regels, key = { it.first }) { it.second() }
        }

        if (open.isNotEmpty() || state.opslag is OpslagStatus.Fout) {
            OpslagBalk(
                status = state.opslag,
                onOpnieuw = { scope.launch { state.slaAllesOp() } },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = binnenRuimte.calculateBottomPadding() + 14.dp),
            )
        }
    }

    if (toonRondeSheet) {
        ModalBottomSheet(onDismissRequest = { toonRondeSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Kies een speelronde", style = MaterialTheme.typography.titleLarge)
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(nummers.reversed(), key = { it }) { r ->
                        val gekozen = r == ronde
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (gekozen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().clickable {
                                focusManager.clearFocus()
                                onKiesRonde(r)
                                toonRondeSheet = false
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Ronde $r", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (state.rondeHeeftLive(r)) {
                                        val sem = LocalPouleKleuren.current
                                        StatusPil("Live", sem.liveContainer, sem.liveOpContainer)
                                    }
                                    if (gekozen) Icon(Icons.Rounded.Check, contentDescription = "Gekozen")
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (toonPlaatje) RondePlaatjeVenster(state, ronde) { toonPlaatje = false }
}

private sealed interface Blok {
    val sleutel: String

    data class Open(val aftrap: Long, val ms: List<Wedstrijd>) : Blok {
        override val sleutel: String get() = "open-$aftrap-${ms.first().id}"
    }

    data class Dicht(val m: Wedstrijd) : Blok {
        override val sleutel: String get() = m.id
    }
}

/** Open wedstrijden met dezelfde aftrap komen samen in één kaart; de rest krijgt elk een eigen kaart. */
private fun blokken(ms: List<Wedstrijd>, nu: Long): List<Blok> {
    val uit = mutableListOf<Blok>()
    var groep = mutableListOf<Wedstrijd>()
    var groepAftrap = 0L
    fun sluit() {
        if (groep.isNotEmpty()) uit += Blok.Open(groepAftrap, groep)
        groep = mutableListOf()
    }
    for (m in ms) {
        if (!Tijd.opSlot(m, nu)) {
            val a = Tijd.aftrap(m)
            if (groep.isNotEmpty() && a != groepAftrap) sluit()
            groepAftrap = a
            groep += m
        } else {
            sluit()
            uit += Blok.Dicht(m)
        }
    }
    sluit()
    return uit
}

private fun rondeDatums(ms: List<Wedstrijd>): String {
    val a = ms.firstOrNull() ?: return ""
    val b = ms.last()
    return if (a.date == b.date) Tijd.datumKort(a.date) else "${Tijd.datumKort(a.date)} – ${Tijd.datumKort(b.date)}"
}

/** "za 5 dec · 14:30". */
private fun moment(ms: Long): String = "${Tijd.datumKort(Tijd.dag(ms))} · ${Tijd.klok(ms)}"

@Composable
private fun LegeMelding(titel: String, tekst: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(titel, style = MaterialTheme.typography.titleMedium)
        Text(tekst, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ZachtVlak(inhoud: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(14.dp)) { inhoud() }
    }
}

/** Kaart met een titel en één knop: "Rondeoverzicht · Deel", "Twee spelers vergelijken · Head-to-head". */
@Composable
private fun ActieKaart(titel: String, knop: String, vol: Boolean, actie: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (vol) Button(onClick = actie) { Text(knop) } else OutlinedButton(onClick = actie) { Text(knop) }
        }
    }
}

/** "‹ Ronde 9 ▾ ›" met de datums eronder. */
@Composable
private fun RondeTitel(
    ronde: Int,
    datums: String,
    vorigeKan: Boolean,
    volgendeKan: Boolean,
    onVorige: () -> Unit,
    onVolgende: () -> Unit,
    onKies: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onVorige, enabled = vorigeKan) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Vorige ronde")
            }
            FilledTonalButton(
                onClick = onKies,
                modifier = Modifier.semantics { contentDescription = "Ronde $ronde, kies een andere ronde" },
            ) {
                Text("Ronde $ronde", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onVolgende, enabled = volgendeKan) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Volgende ronde")
            }
        }
        if (datums.isNotEmpty()) {
            Text(datums, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------- Kop van de ronde ----------

private data class InvulStand(val tekst: String, val klaar: Boolean)

/** Wat ontbreekt er nog (`fillPill`): open wedstrijden, dan doelpuntenmakers, dan "Alles ingevuld". */
private fun invulStand(state: PouleState, ronde: Int, open: List<Wedstrijd>): InvulStand {
    var leeg = 0
    var makers = 0
    for (m in open) {
        val (h, a) = state.vakjes(ronde, m)
        val hi = h.toIntOrNull()
        val ai = a.toIntOrNull()
        if (hi == null || ai == null) {
            leeg++
            continue
        }
        if (m.isWvdD) {
            val k = state.makerKeuze(ronde, m)
            if (hi > 0 && k.h.isBlank()) makers++
            if (ai > 0 && k.a.isBlank()) makers++
        }
    }
    return when {
        leeg > 0 -> InvulStand(if (leeg == 1) "1 wedstrijd open" else "$leeg wedstrijden open", false)
        makers > 0 -> InvulStand(if (makers == 1) "1 doelpuntenmaker ontbreekt" else "$makers doelpuntenmakers ontbreken", false)
        else -> InvulStand("Alles ingevuld", true)
    }
}

@Composable
private fun RondeKopKaart(state: PouleState, ronde: Int, open: List<Wedstrijd>, naarOpen: () -> Unit) {
    val ms = state.wedstrijden(ronde)
    val opSlot = ms.any { Tijd.opSlot(it, state.tikMs) }
    var toonStatus by remember { mutableStateOf(false) }
    var toonUitleg by remember { mutableStateOf(false) }
    val stand = invulStand(state, ronde, open)
    // pas echt afgerond als alles is ingevuld én opgeslagen op de server
    val echtAfgerond = open.isNotEmpty() && stand.klaar && open.none { state.heeftConcept(ronde, it.id) } &&
        state.opslag !is OpslagStatus.Bezig && state.opslag !is OpslagStatus.Fout &&
        state.opslag !is OpslagStatus.Offline && state.opslag !is OpslagStatus.Half

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            open.minOfOrNull { Tijd.aftrap(it) }?.let { eerste ->
                Aftelling(state, eerste, open.maxOf { Tijd.aftrap(it) }, opSlot, stand, echtAfgerond, naarOpen)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (open.isNotEmpty()) {
                    val st = state.klaarStatus(ronde)
                    val n = st.count { it.klaar }
                    Surface(
                        onClick = { toonStatus = !toonStatus },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f).semantics { contentDescription = "$n van ${st.size} klaar" },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IngevuldStipjes(n, st.size)
                            Text(
                                buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$n van ${st.size}") }
                                    append(" klaar")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                if (toonStatus) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        if (ms.all { parseScore(it.result) != null || Tijd.uitgesteld(it) }) "Deze ronde is gespeeld" else "Alle wedstrijden zijn begonnen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!opSlot) {
                    IconButton(onClick = { toonUitleg = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = "Uitleg punten", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val alleUitslagen = ms.all { parseScore(it.result) != null }
            if (opSlot && !alleUitslagen && ms.any { state.magTussenstand(it) }) {
                Text(
                    "Tussenstand bekend? Tik op Stand invullen bij een wedstrijd.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = toonStatus && open.isNotEmpty()) { KlaarChips(state, ronde) }
            if (opSlot) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                PuntenLegenda(live = state.rondeHeeftLive(ronde))
            }
        }
    }
    if (toonUitleg) PuntenUitlegVenster { toonUitleg = false }
}

/** Aftelling (`deadline`): grijs, oranje binnen een dag, rood binnen drie uur; groen zodra alles echt is opgeslagen. */
@Composable
private fun Aftelling(
    state: PouleState,
    eerste: Long,
    laatste: Long,
    opSlot: Boolean,
    stand: InvulStand,
    klaar: Boolean,
    naarOpen: () -> Unit,
) {
    val sem = LocalPouleKleuren.current
    val over = eerste - state.tikMs
    val (vak, tint) = when {
        klaar -> sem.goedGroenContainer to sem.goedOpGroenContainer
        over < 3 * 3_600_000L -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        over < 24 * 3_600_000L -> sem.waarschuwingContainer to sem.waarschuwingOpContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
    }
    val tekst = Tijd.nogTekst(over).replaceFirstChar { it.uppercase() }
    Surface(shape = MaterialTheme.shapes.medium, color = vak, contentColor = tint, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (klaar) Icons.Rounded.CheckCircle else Icons.Rounded.Timer, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(tekst, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (opSlot) "Volgende wedstrijd sluit" else "Eerste wedstrijd sluit"} ${moment(eerste)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (laatste > eerste) {
                    Text("Laatste wedstrijd sluit ${moment(laatste)}", style = MaterialTheme.typography.bodySmall)
                }
                if (stand.klaar) {
                    val (icoon, regel) = when {
                        klaar -> Icons.Rounded.Check to "Alles ingevuld en opgeslagen"
                        state.opslag is OpslagStatus.Offline -> Icons.Rounded.CloudOff to "Alles ingevuld · bewaard op dit toestel"
                        state.opslag is OpslagStatus.Fout -> Icons.Rounded.Warning to "Opslaan mislukt · probeer het opnieuw"
                        else -> Icons.Rounded.Schedule to "Alles ingevuld · opslaan…"
                    }
                    Row(
                        Modifier.padding(top = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(icoon, null, Modifier.size(16.dp))
                        Text(regel, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Surface(
                        onClick = naarOpen,
                        shape = CircleShape,
                        color = tint.copy(alpha = 0.12f),
                        contentColor = tint,
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            "${stand.tekst} ↓",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------- Open wedstrijden (invullen) ----------

@Composable
private fun OpenKaart(
    state: PouleState,
    ronde: Int,
    blok: Blok.Open,
    velden: MutableMap<String, FocusRequester>,
    volgende: (String) -> Unit,
) {
    val m0 = blok.ms.first()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                if (Tijd.geenNieuweDatum(m0)) {
                    "Uitgesteld, nog geen nieuwe datum"
                } else {
                    "${Tijd.datumLang(m0.date)} · ${m0.time.ifEmpty { Tijd.STANDAARD_AFTRAP }}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (!Tijd.geenNieuweDatum(m0)) {
                Text(Tijd.nogTekst(blok.aftrap - state.tikMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                blok.ms.forEachIndexed { i, m ->
                    if (i > 0 && !m.isWvdD && !blok.ms[i - 1].isWvdD) {
                        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    if (m.isWvdD) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            Box(Modifier.padding(12.dp)) { InvulRij(state, ronde, m, velden, volgende) }
                        }
                    } else {
                        InvulRij(state, ronde, m, velden, volgende)
                    }
                }
            }
        }
    }
}

@Composable
private fun InvulRij(
    state: PouleState,
    ronde: Int,
    m: Wedstrijd,
    velden: MutableMap<String, FocusRequester>,
    volgende: (String) -> Unit,
) {
    val nav = LocalNavigatie.current
    val haptic = LocalHapticFeedback.current
    val sem = LocalPouleKleuren.current
    val (h, a) = state.vakjes(ronde, m)
    val thuisVeld = velden.getOrPut("${m.id}:h") { FocusRequester() }
    val uitVeld = velden.getOrPut("${m.id}:a") { FocusRequester() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (m.isWvdD) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { WvddLabel() }
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InvulPloeg(m.home, Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ScoreVakje(
                    waarde = h,
                    omschrijving = "Doelpunten ${m.home}",
                    modifier = Modifier.focusRequester(thuisVeld),
                    onVerlaat = { state.planOpslaan(direct = true) },
                    onWaarde = { nieuw ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.zetScore(ronde, m, thuis = nieuw)
                        if (state.snelInvullen && nieuw.length == 1 && nieuw.length >= h.length) volgende("${m.id}:h")
                    },
                )
                Text("–", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ScoreVakje(
                    waarde = a,
                    omschrijving = "Doelpunten ${m.away}",
                    modifier = Modifier.focusRequester(uitVeld),
                    onVerlaat = { state.planOpslaan(direct = true) },
                    onWaarde = { nieuw ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        state.zetScore(ronde, m, uit = nieuw)
                        if (state.snelInvullen && nieuw.length == 1 && nieuw.length >= a.length) volgende("${m.id}:a")
                    },
                )
            }
            InvulPloeg(m.away, Modifier.weight(1f))
        }
        if (m.isWvdD) MakerKeuzes(state, ronde, m, h.toIntOrNull(), a.toIntOrNull())
        // binnen 2 uur voor de aftrap: de opstelling (`vsBtn`)
        if (Tijd.aftrap(m) - state.tikMs < 7_200_000L && state.verslag(ronde, m)?.opstelling != null) {
            OutlinedButton(onClick = { nav.toon(Venster.Verslag(ronde, m.id, 1)) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Opstelling", modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
            }
        }
        val opgeslagenScore = parseScore(state.voorspelling(ronde, state.ik)?.scores?.get(m.id)) != null
        val aantal = state.spelers.count { if (it == state.ik) opgeslagenScore else state.ingevuld(ronde, it, m.id) }
        val opgeslagen = h.isNotEmpty() && a.isNotEmpty() && opgeslagenScore && !state.heeftConcept(ronde, m.id)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IngevuldStipjes(aantal, state.spelers.size)
            Text(
                "$aantal van ${state.spelers.size} ingevuld",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (opgeslagen) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Opgeslagen", tint = sem.goedOpGroenContainer, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Club met logo erboven; tik voor de clubpagina. */
@Composable
private fun InvulPloeg(club: String, modifier: Modifier) {
    val nav = LocalNavigatie.current
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .clickable { nav.open(Pagina.Club(club)) }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ClubEmbleem(club = club, grootte = 30.dp)
        Text(
            club,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScoreVakje(
    waarde: String,
    omschrijving: String,
    modifier: Modifier = Modifier,
    onVerlaat: () -> Unit = {},
    onWaarde: (String) -> Unit,
) {
    var focus by remember { mutableStateOf(false) }
    val randKleur = if (focus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(BorderStroke(if (focus) 2.dp else 1.dp, randKleur), MaterialTheme.shapes.small),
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
            modifier = modifier
                .fillMaxWidth()
                .semantics { contentDescription = omschrijving }
                .onFocusChanged {
                    // een vakje verlaten slaat meteen op
                    if (focus && !it.isFocused) onVerlaat()
                    focus = it.isFocused
                },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (waarde.isEmpty()) {
                        Text("–", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    }
                    inner()
                }
            },
        )
    }
}

// ---------- Eerste doelpuntenmaker (Wedstrijd van de Dag) ----------

/**
 * Keuzelijst per ploeg (`pick` in de webapp): de selectie per linie, Eigen doelpunt en "Andere speler…".
 * Bij 0 voorspelde doelpunten hoeft er niets gekozen te worden.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MakerKeuzes(state: PouleState, ronde: Int, m: Wedstrijd, thuisGoals: Int?, uitGoals: Int?) {
    val k = state.makerKeuze(ronde, m)
    var kies by remember { mutableStateOf<Boolean?>(null) } // true = thuis
    var anders by remember { mutableStateOf<Boolean?>(null) }
    var andersNaam by remember { mutableStateOf("") }
    fun zet(thuis: Boolean, n: String) {
        if (thuis) state.zetMaker(ronde, m, thuis = n) else state.zetMaker(ronde, m, uit = n)
    }
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple(m.home, true, k.h to thuisGoals), Triple(m.away, false, k.a to uitGoals)).forEach { (club, thuis, wg) ->
                val (waarde, goals) = wg
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "Eerste doelpuntenmaker $club",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (goals == 0) {
                        Text(
                            "$club scoort niet in jouw uitslag",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    } else {
                        val sem = LocalPouleKleuren.current
                        val ontbreekt = waarde.isBlank() && goals != null
                        Surface(
                            onClick = { kies = thuis },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = if (ontbreekt) BorderStroke(1.5.dp, sem.waarschuwingOpContainer.copy(alpha = 0.6f)) else null,
                            modifier = Modifier.fillMaxWidth().semantics {
                                contentDescription = "Eerste doelpuntenmaker $club: " + waarde.ifBlank { "nog niet gekozen" }
                            },
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    when {
                                        waarde.isBlank() -> "— kies speler —"
                                        isEigenDoelpunt(waarde) -> EIGEN_DOELPUNT
                                        else -> waarde
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = when {
                                        ontbreekt -> sem.waarschuwingOpContainer
                                        waarde.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    kies?.let { thuis ->
        val club = if (thuis) m.home else m.away
        val waarde = if (thuis) k.h else k.a
        val groepen = state.selectie(club)
        val ed = isEigenDoelpunt(waarde)
        ModalBottomSheet(onDismissRequest = { kies = null }) {
            LazyColumn(
                Modifier.fillMaxWidth().height(440.dp).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "titel") { Text("Eerste doelpuntenmaker · $club", style = MaterialTheme.typography.titleLarge) }
                item(key = "leeg") { MakerOptie("— kies speler —", waarde.isBlank()) { zet(thuis, ""); kies = null } }
                groepen.forEach { g ->
                    item(key = "g_${g.groep}") { MakerKopje(g.groep) }
                    items(g.namen, key = { "${g.groep}_$it" }) { n ->
                        MakerOptie(n, zelfdeNaam(n, waarde)) { zet(thuis, n); kies = null }
                    }
                }
                item(key = "edKop") { MakerKopje("Eigen doelpunt") }
                item(key = "ed") { MakerOptie(EIGEN_DOELPUNT, ed) { zet(thuis, EIGEN_DOELPUNT); kies = null } }
                item(key = "andersKop") { MakerKopje("Staat er niet bij?") }
                item(key = "anders") {
                    MakerOptie("Andere speler…", false) {
                        val inLijst = groepen.any { g -> g.namen.any { zelfdeNaam(it, waarde) } }
                        andersNaam = if (inLijst || ed) "" else waarde
                        anders = thuis
                        kies = null
                    }
                }
                item(key = "eind") { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    anders?.let { thuis ->
        val club = if (thuis) m.home else m.away
        AlertDialog(
            onDismissRequest = { anders = null },
            title = { Text("Andere speler") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Staat de speler van $club er niet bij? Typ zijn naam.")
                    OutlinedTextField(
                        value = andersNaam,
                        onValueChange = { andersNaam = it },
                        singleLine = true,
                        label = { Text("Naam van de speler") },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { zet(thuis, andersNaam.trim()); anders = null }) { Text("Bewaar") }
            },
            dismissButton = { TextButton(onClick = { anders = null }) { Text("Annuleren") } },
        )
    }
}

@Composable
private fun MakerKopje(t: String) {
    Text(t, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@Composable
private fun MakerOptie(tekst: String, gekozen: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (gekozen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(tekst, style = MaterialTheme.typography.bodyLarge)
            if (gekozen) Icon(Icons.Rounded.Check, contentDescription = "Gekozen")
        }
    }
}

// ---------- Opslaan ----------

/** Balk onderaan: zegt of alles is opgeslagen. Invullen slaat vanzelf op; alleen bij een fout een knop. */
@Composable
private fun OpslagBalk(status: OpslagStatus, onOpnieuw: () -> Unit, modifier: Modifier = Modifier) {
    val sem = LocalPouleKleuren.current
    val (tekst, icoon, kleur) = when (status) {
        OpslagStatus.Rust -> Triple("Wordt vanzelf opgeslagen", Icons.Rounded.EditNote, MaterialTheme.colorScheme.onSurfaceVariant)
        OpslagStatus.Bezig -> Triple("Opslaan…", null, MaterialTheme.colorScheme.onSurfaceVariant)
        is OpslagStatus.Opgeslagen -> Triple("Opgeslagen om ${Tijd.klok(status.tijdMs)}", Icons.Rounded.CheckCircle, sem.goedOpGroenContainer)
        is OpslagStatus.Half -> Triple(
            if (status.aantal == 1) "Vul bij 1 wedstrijd beide vakjes in" else "Vul bij ${status.aantal} wedstrijden beide vakjes in",
            Icons.Rounded.Warning,
            sem.waarschuwingOpContainer,
        )
        is OpslagStatus.Fout -> Triple(status.melding, Icons.Rounded.Warning, MaterialTheme.colorScheme.error)
        OpslagStatus.Offline -> Triple("Bewaard op dit toestel, gaat mee zodra er internet is", Icons.Rounded.CloudOff, sem.waarschuwingOpContainer)
    }
    val magInklappen = status !is OpslagStatus.Fout && status !is OpslagStatus.Half && status !is OpslagStatus.Bezig
    var ingeklapt by remember { mutableStateOf(false) }
    // elke nieuwe status even groot laten zien, daarna inklappen
    LaunchedEffect(tekst) {
        ingeklapt = false
        if (magInklappen) {
            delay(3_000L)
            ingeklapt = true
        }
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (ingeklapt) Alignment.End else Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = { if (ingeklapt) ingeklapt = false else if (magInklappen) ingeklapt = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 4.dp,
            modifier = Modifier.weight(1f, fill = false).semantics { contentDescription = tekst },
        ) {
            Row(
                Modifier.padding(horizontal = if (ingeklapt) 12.dp else 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icoon == null) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(icoon, null, Modifier.size(20.dp), tint = kleur)
                }
                if (!ingeklapt) {
                    Text(tekst, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (status is OpslagStatus.Fout) {
            Button(onClick = onOpnieuw) { Text("Opnieuw proberen") }
        }
    }
}
