package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/** +3, −2 of 0 (`signed` in de webapp). */
fun metTekenMin(n: Int): String = if (n > 0) "+$n" else if (n < 0) "−${-n}" else "0"

@Composable
private fun verschilKleur(d: Int): Color = when {
    d > 0 -> LocalPouleKleuren.current.goedOpGroenContainer
    d < 0 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Standaard tegenstander: de speler één plek boven A in de stand (of de nummer 2 als A bovenaan staat). */
fun PouleState.standaardTegenstander(a: String): String {
    val rk = stand(metExtras = false).map { it.p }
    val rest = rk.filter { it != a }
    if (rest.isEmpty()) return spelers.firstOrNull { it != a } ?: a
    val ai = rk.indexOf(a).coerceAtLeast(0)
    return rest[(ai - 1).coerceIn(0, rest.lastIndex)]
}

data class VergelijkSeizoen(
    val winA: Int,
    val winB: Int,
    val gelijk: Int,
    val totA: Int,
    val totB: Int,
    val perRonde: List<Pair<Int, Int>>,
)

fun PouleState.vergelijkSeizoen(a: String, b: String): VergelijkSeizoen {
    var winA = 0
    var winB = 0
    var gelijk = 0
    var totA = 0
    var totB = 0
    val per = mutableListOf<Pair<Int, Int>>()
    for (r in rondeNummers) {
        val ms = wedstrijden(r)
        if (ms.none { Tijd.opSlot(it, tikMs) }) continue
        val pa = rondePunten(r, a)
        val pb = rondePunten(r, b)
        totA += pa
        totB += pb
        if (ms.isNotEmpty() && ms.all { parseScore(it.result) != null }) {
            when {
                pa > pb -> winA++
                pb > pa -> winB++
                else -> gelijk++
            }
        }
        per += r to (pa - pb)
    }
    return VergelijkSeizoen(winA, winB, gelijk, totA, totB, per)
}

/** Head-to-head: twee spelers naast elkaar, per wedstrijd van de ronde en over het seizoen (`vH2H`). */
@Composable
fun VergelijkPagina(state: PouleState, r0: Int, a0: String, b0: String) {
    var r by rememberSaveable(r0, a0, b0) { mutableStateOf(r0) }
    var a by rememberSaveable(r0, a0, b0) { mutableStateOf(a0) }
    var b by rememberSaveable(r0, a0, b0) { mutableStateOf(b0) }
    val tegen = b.takeIf { it.isNotEmpty() && it != a && it in state.spelers } ?: state.standaardTegenstander(a)
    val rs = state.rondeNummers
    PaginaSchil(
        titel = "Ronde $r",
        acties = {
            IconButton(onClick = { rs.getOrNull(rs.indexOf(r) - 1)?.let { r = it } }, enabled = rs.firstOrNull()?.let { r > it } == true) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Vorige ronde")
            }
            IconButton(onClick = { rs.getOrNull(rs.indexOf(r) + 1)?.let { r = it } }, enabled = rs.lastOrNull()?.let { r < it } == true) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Volgende ronde")
            }
        },
    ) { binnen ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = binnen.calculateTopPadding() + 8.dp,
                bottom = binnen.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "keuze") {
                Kaart {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpelerKeuze(state, a, uitgezonderd = tegen, label = "Eerste speler", modifier = Modifier.weight(1f)) { a = it }
                        Text("tegen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SpelerKeuze(state, tegen, uitgezonderd = a, label = "Tweede speler", modifier = Modifier.weight(1f)) { b = it }
                    }
                }
            }
            item(key = "ronde") { RondeVergelijk(state, r, a, tegen) }
            item(key = "seizoen") { SeizoenVergelijk(state, a, tegen, state.vergelijkSeizoen(a, tegen), r) { r = it } }
        }
    }
}

@Composable
private fun SpelerKeuze(state: PouleState, p: String, uitgezonderd: String, label: String, modifier: Modifier, kies: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "$label: ${state.wie(p)}" },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 24.dp, isIk = p == state.ik)
            Text(
                state.wie(p),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 6.dp),
            )
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            state.spelers.filter { it != uitgezonderd }.forEach { q ->
                DropdownMenuItem(text = { Text(state.wie(q)) }, onClick = { kies(q); open = false })
            }
        }
    }
}

@Composable
private fun RondeVergelijk(state: PouleState, r: Int, a: String, b: String) {
    val ms = state.wedstrijden(r)
    val getoond = ms.filter { Tijd.opSlot(it, state.tikMs) }
    val pa = state.rondePunten(r, a)
    val pb = state.rondePunten(r, b)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Kaart {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Kant(state, a, pa, voor = pa > pb, rechts = false, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (state.rondeHeeftLive(r)) "Ronde $r · live" else "Ronde $r",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(metTekenMin(pa - pb), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = verschilKleur(pa - pb))
                }
                Kant(state, b, pb, voor = pb > pa, rechts = true, modifier = Modifier.weight(1f))
            }
        }
        if (getoond.isEmpty()) {
            Kaart { Uitleg("Deze ronde is nog niet begonnen. De voorspellingen zijn pas zichtbaar na de aftrap.") }
        } else {
            Kaart {
                getoond.forEachIndexed { i, m ->
                    VergelijkRegel(state, r, m, a, b)
                    if (i < getoond.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val nog = ms.size - getoond.size
                if (nog > 0) {
                    Uitleg(
                        if (nog == 1) "1 wedstrijd nog niet begonnen" else "$nog wedstrijden nog niet begonnen",
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Kant(state: PouleState, p: String, pts: Int, voor: Boolean, rechts: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = if (rechts) Alignment.End else Alignment.Start) {
        Text(state.wie(p), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text("$pts", style = MaterialTheme.typography.headlineMedium, fontWeight = if (voor) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun VergelijkRegel(state: PouleState, r: Int, m: Wedstrijd, a: String, b: String) {
    val (mm, isLive) = state.metLive(m)
    val stand = parseScore(mm.result)
    val ua = state.punten(r, m, a)
    val ub = state.punten(r, m, b)
    val d = (ua?.pts ?: 0) - (ub?.pts ?: 0)
    Column(Modifier.semantics(mergeDescendants = true) {}.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (m.isWvdD) Icon(Icons.Rounded.Star, contentDescription = "Wedstrijd van de Dag", tint = MaterialTheme.colorScheme.tertiary)
            Text(
                "${m.home} – ${m.away}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stand?.let { "${it.first}-${it.second}" } ?: "bezig",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isLive) LocalPouleKleuren.current.liveRood else MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Voorspelling(state, r, m, a, ua, isLive, rechts = false, modifier = Modifier.weight(1f))
            Text(
                if (stand == null) "" else metTekenMin(d),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = verschilKleur(d),
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 40.dp),
            )
            Voorspelling(state, r, m, b, ub, isLive, rechts = true, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun Voorspelling(
    state: PouleState,
    r: Int,
    m: Wedstrijd,
    p: String,
    u: nl.tweededivisiepoule.app.kern.PouleKern.Uitkomst?,
    live: Boolean,
    rechts: Boolean,
    modifier: Modifier,
) {
    val s = parseScore(state.voorspelling(r, p)?.scores?.get(m.id))
    val tekst = s?.let { "${it.first}-${it.second}" } ?: "–"
    Row(modifier, horizontalArrangement = if (rechts) Arrangement.spacedBy(6.dp, Alignment.End) else Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rechts) PuntenBol(u, live = live)
        Text(tekst, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        if (!rechts) PuntenBol(u, live = live)
    }
}

@Composable
private fun SeizoenVergelijk(state: PouleState, a: String, b: String, s: VergelijkSeizoen, huidig: Int, kies: (Int) -> Unit) {
    val na = state.wie(a)
    val nb = state.wie(b)
    Kaart(titel = "Seizoen", onderTitel = "Rondes gewonnen") {
        Row {
            Cijfer(s.winA, na, Modifier.weight(1f))
            Cijfer(s.gelijk, "gelijk", Modifier.weight(1f))
            Cijfer(s.winB, nb, Modifier.weight(1f))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Punten dit seizoen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("${s.totA} – ${s.totB}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(metTekenMin(s.totA - s.totB), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = verschilKleur(s.totA - s.totB))
        }
        if (s.perRonde.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                s.perRonde.forEach { (r, d) ->
                    Surface(
                        onClick = { kies(r) },
                        shape = MaterialTheme.shapes.small,
                        color = if (r == huidig) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.semantics { contentDescription = "Ronde $r: ${metTekenMin(d)}" },
                    ) {
                        Column(Modifier.widthIn(min = 44.dp).padding(vertical = 6.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(metTekenMin(d), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = verschilKleur(d))
                            Text("R$r", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Uitleg("Verschil per ronde vanuit $na.")
        }
    }
}

@Composable
private fun Cijfer(n: Int, onder: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$n", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(onder, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
