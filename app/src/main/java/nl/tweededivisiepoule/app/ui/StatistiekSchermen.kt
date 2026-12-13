package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.GELUK_NAAM
import nl.tweededivisiepoule.app.data.Geluk
import nl.tweededivisiepoule.app.data.GelukDoelpunt
import nl.tweededivisiepoule.app.data.GelukItem
import nl.tweededivisiepoule.app.data.GelukSpeler
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SpelerStat
import nl.tweededivisiepoule.app.data.StandPunt
import nl.tweededivisiepoule.app.data.Statistieken
import nl.tweededivisiepoule.app.data.Weetje
import nl.tweededivisiepoule.app.data.WedstrijdGemiddelde
import nl.tweededivisiepoule.app.data.extraWeetjes
import nl.tweededivisiepoule.app.data.feiten
import nl.tweededivisiepoule.app.data.geluk
import nl.tweededivisiepoule.app.data.komma
import nl.tweededivisiepoule.app.data.prijzen
import nl.tweededivisiepoule.app.data.prijzenId
import nl.tweededivisiepoule.app.data.standVerloop
import nl.tweededivisiepoule.app.data.statistieken
import nl.tweededivisiepoule.app.data.verslagId
import nl.tweededivisiepoule.app.data.volgVerslagenMetUitslag
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren
import nl.tweededivisiepoule.app.ui.theme.spelerKleur

/** Statistieken, uitgerekend buiten de hoofdthread (opnieuw bij nieuwe gegevens). */
@Composable
private fun berekend(state: PouleState): Triple<Statistieken, List<StandPunt>, List<Weetje>>? {
    val v by produceState<Triple<Statistieken, List<StandPunt>, List<Weetje>>?>(null, state.rondes, state.voorspellingen, state.extras) {
        value = withContext(Dispatchers.Default) {
            runCatching { Triple(state.statistieken(), state.standVerloop(), state.extraWeetjes()) }.getOrNull()
        }
    }
    return v
}

@Composable
private fun Laden() {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

// MARK: - Statistieken

@Composable
fun StatistiekenDeel(state: PouleState) {
    LaunchedEffect(Unit) {
        state.volgSeizoen(prijzenId("half"))
        state.volgSeizoen(prijzenId("eind"))
    }
    val b = berekend(state)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf("eind", "half").forEach { k -> state.prijzen(k)?.let { PrijzenKaart(state, it) } }
        when {
            b == null -> Laden()
            b.first.aantal == 0 -> Kaart { Uitleg("Nog geen uitslagen, dus nog geen statistieken.") }
            else -> {
                val volgorde = state.stand(metExtras = false).map { it.p }
                val chips = if (state.ik in state.spelers) listOf(state.ik) + volgorde.filter { it != state.ik } else volgorde
                StandVerloopKaart(state, b.second, chips)
                Kaart(
                    titel = "Per speler",
                    onderTitel = "Alleen bevestigde uitslagen.",
                    rechtsBoven = { Text("Veeg →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline) },
                ) { SpelerTabel(state, b.first, volgorde) }
            }
        }
    }
}

@Composable
private fun StandVerloopKaart(state: PouleState, punten: List<StandPunt>, chips: List<String>) {
    var plekModus by rememberSaveable { mutableStateOf(true) }
    var aan by remember { mutableStateOf<Set<String>>(emptySet()) }
    var gekozenRonde by remember { mutableStateOf<Int?>(null) }
    val gekozen = aan.ifEmpty { setOf(if (state.ik in state.spelers) state.ik else chips.firstOrNull().orEmpty()) }
    val rondes = punten.map { it.r }.distinct().sorted()
    Kaart {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Bovenkop("Verloop")
                Text(if (plekModus) "Positie per ronde" else "Punten per ronde", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            SingleChoiceSegmentedButtonRow {
                listOf("Positie", "Punten").forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = plekModus == (i == 0),
                        onClick = { plekModus = i == 0 },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        icon = {},
                        label = { Text(t, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips.forEach { p ->
                val kleur = spelerKleur(p, state.spelers)
                FilterChip(
                    selected = p in gekozen,
                    onClick = { aan = if (p in gekozen) (if (gekozen.size > 1) gekozen - p else gekozen) else gekozen + p },
                    label = { Text(state.wie(p)) },
                    leadingIcon = { Canvas(Modifier.size(10.dp)) { drawCircle(kleur) } },
                )
            }
        }
        if (rondes.size < 2) {
            Uitleg("De grafiek verschijnt zodra er twee rondes gespeeld zijn.")
        } else {
            val actief = gekozenRonde?.takeIf { it in rondes } ?: rondes.last()
            // leesregel: waarden van de gekozen spelers in de gekozen ronde
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (gekozenRonde == null) "Na ronde $actief" else "Ronde $actief",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (gekozenRonde != null) {
                    TextButton(onClick = { gekozenRonde = null }) { Text("Laatste") }
                } else {
                    Text("Sleep voor details", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                chips.filter { it in gekozen }.forEach { p ->
                    punten.firstOrNull { it.p == p && it.r == actief }?.let { x ->
                        Text(
                            "${state.wie(p)}: ${if (plekModus) "${x.plek}e" else "${x.pts}"}",
                            style = MaterialTheme.typography.labelLarge,
                            color = spelerKleur(p, state.spelers),
                        )
                    }
                }
            }
            val kleuren = state.spelers.associateWith { spelerKleur(it, state.spelers) }
            StandGrafiek(state, punten, rondes, gekozen, plekModus, actief, kleuren) { gekozenRonde = it }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val stuks = minOf(6, rondes.size)
                (0 until stuks).map { rondes[Math.round(it.toDouble() * (rondes.size - 1) / (stuks - 1)).toInt()] }.distinct().forEach {
                    Text("R$it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StandGrafiek(
    state: PouleState,
    punten: List<StandPunt>,
    rondes: List<Int>,
    gekozen: Set<String>,
    plekModus: Boolean,
    actief: Int,
    kleuren: Map<String, Color>,
    kies: (Int) -> Unit,
) {
    val achtergrond = MaterialTheme.colorScheme.outlineVariant
    val lijnKleur = MaterialTheme.colorScheme.primary
    val n = state.spelers.size.coerceAtLeast(2)
    val maxPts = (punten.filter { it.p in gekozen }.maxOfOrNull { it.pts } ?: 1).coerceAtLeast(1)
    val minPts = if (plekModus) 0 else (punten.filter { it.p in gekozen }.minOfOrNull { it.pts } ?: 0)
    val perSpeler = punten.groupBy { it.p }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(240.dp)
            .semantics { contentDescription = if (plekModus) "Grafiek van de positie per ronde" else "Grafiek van de punten per ronde" }
            .pointerInput(rondes) {
                detectTapGestures { o -> kies(rondes[(o.x / size.width * (rondes.size - 1)).let { Math.round(it) }.coerceIn(0, rondes.lastIndex)]) }
            }
            .pointerInput(rondes) {
                detectHorizontalDragGestures { c, _ -> kies(rondes[(c.position.x / size.width * (rondes.size - 1)).let { Math.round(it) }.coerceIn(0, rondes.lastIndex)]) }
            },
    ) {
        val pad = 10f
        fun x(r: Int) = pad + rondes.indexOf(r).toFloat() / (rondes.size - 1) * (size.width - 2 * pad)
        fun y(p: StandPunt): Float = if (plekModus) {
            pad + (p.plek - 1).toFloat() / (n - 1) * (size.height - 2 * pad)
        } else {
            size.height - pad - (p.pts - minPts).toFloat() / (maxPts - minPts).coerceAtLeast(1) * (size.height - 2 * pad)
        }
        for (k in 0..3) {
            val yy = pad + k * (size.height - 2 * pad) / 3f
            drawLine(achtergrond.copy(alpha = 0.6f), Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1f)
        }
        drawLine(
            lijnKleur.copy(alpha = 0.5f),
            Offset(x(actief), 0f),
            Offset(x(actief), size.height),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
        )
        // eerst de anderen (lichtgrijs, alleen bij positie), dan de gekozen spelers
        val volgorde = state.spelers.sortedBy { if (it in gekozen) 1 else 0 }
        volgorde.forEach { p ->
            val l = perSpeler[p].orEmpty().sortedBy { it.r }
            if (l.isEmpty() || (p !in gekozen && !plekModus)) return@forEach
            val kleur = if (p in gekozen) kleuren[p] ?: lijnKleur else achtergrond
            val lijn = Path()
            l.forEachIndexed { i, q -> if (i == 0) lijn.moveTo(x(q.r), y(q)) else lijn.lineTo(x(q.r), y(q)) }
            drawPath(lijn, kleur, style = Stroke(width = (if (p in gekozen) 3f else 1.5f).dp.toPx()))
            if (p in gekozen) l.firstOrNull { it.r == actief }?.let { drawCircle(kleur, 5.dp.toPx(), Offset(x(it.r), y(it))) }
        }
    }
}

@Composable
private fun SpelerTabel(state: PouleState, st: Statistieken, volgorde: List<String>) {
    val kolommen = listOf("Exact" to 52.dp, "Toto" to 52.dp, "WvdD" to 52.dp, "Solo" to 44.dp, "Beste" to 68.dp, "Slechtste" to 76.dp, "Gelijk" to 52.dp, "Goals/vsp" to 80.dp)
    val rijHoogte = 36.dp
    Row {
        Column(Modifier.width(96.dp)) {
            Text(
                "Speler",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.height(28.dp).padding(horizontal = 6.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            volgorde.forEach { p ->
                val ik = p == state.ik
                Surface(color = if (ik) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, shape = MaterialTheme.shapes.extraSmall) {
                    Box(Modifier.fillMaxWidth().height(rijHoogte).padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                        Text(state.wie(p), style = MaterialTheme.typography.bodyMedium, fontWeight = if (ik) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row(Modifier.height(28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kolommen.forEach { (t, w) ->
                    Text(t, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(w))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            volgorde.forEach { p ->
                val q = st.spelers[p] ?: SpelerStat()
                val ik = p == state.ik
                val cellen = listOf(
                    "${q.exact}",
                    "${q.totoProcent}%",
                    "${q.wvdd}",
                    "${q.solo}",
                    q.beste?.let { "${it.second} · R${it.first}" } ?: "–",
                    q.slechtste?.let { "${it.second} · R${it.first}" } ?: "–",
                    "${q.gelijk}",
                    if (q.n > 0) komma(q.goals.toDouble() / q.n) else "–",
                )
                Surface(color = if (ik) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, shape = MaterialTheme.shapes.extraSmall) {
                    Row(Modifier.height(rijHoogte), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        cellen.forEachIndexed { i, c ->
                            Text(c, style = MaterialTheme.typography.bodyMedium, fontWeight = if (ik) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(kolommen[i].second))
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Weetjes

@Composable
fun WeetjesDeel(state: PouleState) {
    LaunchedEffect(state.rondeNummers) { state.volgVerslagenMetUitslag() }
    val b = berekend(state)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when {
            b == null -> Laden()
            b.first.aantal == 0 -> Kaart { Uitleg("Nog geen uitslagen, dus nog geen weetjes.") }
            else -> {
                val st = b.first
                val volgorde = state.stand(metExtras = false).map { it.p }
                Raster(state, state.feiten(st))
                GroepKaart(st)
                WedstrijdenKaart(st)
                Raster(state, b.third)
                GelukKaart(state, volgorde)
                ClubKaart(state, st, volgorde)
            }
        }
    }
}

@Composable
private fun Raster(state: PouleState, lijst: List<Weetje>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        lijst.chunked(2).forEach { paar ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                paar.forEach { WeetjeKaart(state, it, Modifier.weight(1f)) }
                if (paar.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WeetjeKaart(state: PouleState, w: Weetje, modifier: Modifier) {
    val nav = LocalNavigatie.current
    val (icoon, kleur) = symbool(w.titel)
    Surface(
        onClick = { nav.open(Pagina.Deelnemer(w.p)) },
        modifier = modifier.heightIn(min = 120.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(icoon, contentDescription = null, tint = kleur, modifier = Modifier.size(16.dp))
                Text(w.titel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                SpelerAvatar(naam = state.naam(w.p), fotoDataUri = state.foto(w.p), grootte = 24.dp, isIk = w.p == state.ik)
                Text(state.wie(w.p), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(w.tekst, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun symbool(titel: String): Pair<ImageVector, Color> = when (titel) {
    "Het Orakel" -> Icons.Rounded.AutoAwesome to LocalPouleKleuren.current.exactOpGoudContainer
    "Toto-koning" -> Icons.Rounded.EmojiEvents to MaterialTheme.colorScheme.tertiary
    "Eigen koers" -> Icons.Rounded.Explore to MaterialTheme.colorScheme.secondary
    "WvdD-expert" -> Icons.Rounded.Star to MaterialTheme.colorScheme.primary
    else -> Icons.Rounded.WorkspacePremium to MaterialTheme.colorScheme.primary
}

@Composable
private fun GroepKaart(st: Statistieken) {
    Kaart(titel = "Groep tegen werkelijkheid") {
        Row {
            UitslagLijst("Meest voorspeld", st.meestVoorspeld, Modifier.weight(1f))
            UitslagLijst("Meest uitgekomen", st.meestUitgekomen, Modifier.weight(1f))
        }
        Uitleg(
            "De groep voorspelt in ${Math.round(st.voorspeldThuis * 100)}% van de gevallen thuiswinst; " +
                "in werkelijkheid won de thuisploeg ${Math.round(st.echtThuis * 100)}% van de wedstrijden.",
        )
    }
}

@Composable
private fun UitslagLijst(titel: String, l: List<Pair<String, Int>>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(titel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        l.forEach { (u, n) ->
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(u, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("$n×", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WedstrijdenKaart(st: Statistieken) {
    Kaart(titel = "Moeilijkste en makkelijkste wedstrijd") {
        WedstrijdRegel("Moeilijkst", st.moeilijkst)
        WedstrijdRegel("Makkelijkst", st.makkelijkst)
    }
}

@Composable
private fun WedstrijdRegel(titel: String, x: WedstrijdGemiddelde?) {
    if (x == null) return
    val nav = LocalNavigatie.current
    TikRij(onClick = { nav.toon(Venster.Verslag(x.r, x.m.id)) }) {
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${x.m.home} – ${x.m.away}", style = MaterialTheme.typography.bodyMedium)
            val eenheid = if (komma(x.gem) == "1,0") "punt" else "punten"
            Uitleg("Ronde ${x.r}, ${x.m.result} · gemiddeld ${komma(x.gem)} $eenheid per speler")
        }
    }
}

@Composable
private fun ClubKaart(state: PouleState, st: Statistieken, volgorde: List<String>) {
    val sem = LocalPouleKleuren.current
    Kaart(titel = "Lievelingsclub en hekelclub", onderTitel = "Gemiddelde punten per wedstrijd van die club (minimaal 3 wedstrijden).") {
        volgorde.forEachIndexed { i, p ->
            val q = st.spelers[p] ?: SpelerStat()
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(state.wie(p), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                listOf(Triple("Lieveling", q.lieveling, sem.goedOpGroenContainer), Triple("Hekel", q.hekel, MaterialTheme.colorScheme.error)).forEach { (label, c, kleur) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = kleur, modifier = Modifier.width(62.dp))
                        Box(Modifier.weight(1f)) { if (c != null) ClubKnop(c.club, grootte = 18.dp) else Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (c != null) {
                            Text(komma(c.gem), style = MaterialTheme.typography.bodyMedium)
                            Text("gem.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (i < volgorde.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

// MARK: - Luck-index

@Composable
private fun berekendGeluk(state: PouleState): Geluk? {
    val geladen = state.rondeNummers.count { state.seizoen[verslagId(it)] != null }
    val v by produceState<Geluk?>(null, state.rondes, state.voorspellingen, geladen, state.rondeNummers.map { state.seizoen[verslagId(it)] }) {
        value = withContext(Dispatchers.Default) { runCatching { state.geluk() }.getOrNull() }
    }
    return v
}

@Composable
private fun GelukGetal(n: Int, vet: Boolean = false, groot: Boolean = false) {
    val sem = LocalPouleKleuren.current
    Text(
        if (n == 0) "0" else metTekenMin(n),
        style = if (groot) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
        fontWeight = if (vet) FontWeight.Bold else FontWeight.Normal,
        color = when {
            n > 0 -> sem.goedOpGroenContainer
            n < 0 -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        textAlign = TextAlign.End,
    )
}

@Composable
private fun GelukKaart(state: PouleState, volgorde: List<String>) {
    val nav = LocalNavigatie.current
    var uitleg by remember { mutableStateOf(false) }
    val g = berekendGeluk(state)
    Kaart(titel = "Luck-index") {
        Uitleg("Punten die je kreeg (+) of misliep (−) door gelukstreffers: eigen doelpunten, late gelijkmakers, late goals en strafschoppen.")
        TextButton(onClick = { uitleg = !uitleg }) { Text("Hoe werkt dit?") }
        if (uitleg) {
            Uitleg(
                "Late goals zijn de laatste vijf minuten (vanaf de 86e minuut). Per wedstrijd rekenen we de uitslag terug zonder " +
                    "die doelpunten. Het gaat alleen om de punten voor de uitslag: de bonus voor de doelpuntenmaker telt niet mee.",
            )
        }
        when {
            g == null -> Laden()
            g.gebruikt == 0 -> Uitleg("Nog geen wedstrijdverslagen met doelpunten.")
            else -> {
                val rijen = volgorde.withIndex()
                    .sortedWith(compareByDescending<IndexedValue<String>> { g.spelers[it.value]?.netto ?: 0 }.thenBy { it.index })
                    .map { it.value }
                Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Speler", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    listOf("Eigen" to 40.dp, "Gelijk" to 42.dp, "Laat" to 34.dp, "Str." to 32.dp, "Netto" to 42.dp).forEach { (t, w) ->
                        Text(t, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(w))
                    }
                    Box(Modifier.width(20.dp))
                }
                rijen.forEach { p ->
                    val q = g.spelers[p] ?: GelukSpeler()
                    val ik = p == state.ik
                    Surface(
                        onClick = { nav.toon(Venster.Geluk(p)) },
                        shape = MaterialTheme.shapes.small,
                        color = if (ik) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${state.wie(p)}: netto ${metTekenMin(q.netto)}" },
                    ) {
                        Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.wie(p), style = MaterialTheme.typography.bodyMedium, fontWeight = if (ik) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            listOf(q.eigen to 40.dp, q.gelijk to 42.dp, q.laat to 34.dp, q.pen to 32.dp).forEach { (n, w) ->
                                Box(Modifier.width(w), contentAlignment = Alignment.CenterEnd) { GelukGetal(n) }
                            }
                            Box(Modifier.width(42.dp), contentAlignment = Alignment.CenterEnd) { GelukGetal(q.netto, vet = true) }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                val hoog = rijen.firstOrNull()?.takeIf { (g.spelers[it]?.netto ?: 0) > 0 }
                val laag = rijen.lastOrNull()?.takeIf { (g.spelers[it]?.netto ?: 0) < 0 }
                if (hoog != null || laag != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hoog != null) GelukFeit(state, "Gelukzak", hoog, g.spelers[hoog]?.netto ?: 0, true, Modifier.weight(1f))
                        if (laag != null) GelukFeit(state, "Pechvogel", laag, g.spelers[laag]?.netto ?: 0, false, Modifier.weight(1f))
                    }
                }
                Uitleg("Gebaseerd op ${g.gebruikt} van de ${g.totaal} gespeelde wedstrijden met een volledig verslag.")
            }
        }
    }
}

@Composable
private fun GelukFeit(state: PouleState, titel: String, p: String, n: Int, geluk: Boolean, modifier: Modifier) {
    val nav = LocalNavigatie.current
    val kleur = if (geluk) LocalPouleKleuren.current.goedOpGroenContainer else MaterialTheme.colorScheme.error
    Surface(onClick = { nav.toon(Venster.Geluk(p)) }, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(if (geluk) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown, contentDescription = null, tint = kleur, modifier = Modifier.size(16.dp))
                Text(titel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = kleur)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 22.dp, isIk = p == state.ik)
                Text(state.wie(p), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Uitleg("${metTekenMin(n)} punten door gelukstreffers")
        }
    }
}

/** Per deelnemer: bij welke wedstrijden een gelukstreffer punten opleverde of kostte (`luckModal`). */
@Composable
fun GelukInhoud(state: PouleState, p: String) {
    val g = berekendGeluk(state)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            if (p == state.ik) "Jouw gelukstreffers" else "Gelukstreffers van ${state.naam(p)}",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        if (g == null) {
            Laden()
            return@Column
        }
        val q = g.spelers[p] ?: GelukSpeler()
        val raak = q.items.filter { it.netto != 0 }.sortedWith(compareByDescending<GelukItem> { it.r }.thenByDescending { it.m.nr })
        val nul = q.items.size - raak.size
        Kaart {
            Row {
                listOf(raak.filter { it.netto > 0 }.sumOf { it.netto } to "geluk", raak.filter { it.netto < 0 }.sumOf { it.netto } to "pech", q.netto to "netto")
                    .forEach { (n, onder) ->
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                            GelukGetal(n, vet = true, groot = true)
                            Uitleg(onder)
                        }
                    }
            }
        }
        if (raak.isEmpty()) Uitleg("Geen enkele gelukstreffer heeft de punten van ${if (p == state.ik) "jou" else state.naam(p)} veranderd.")
        raak.forEach { i ->
            Text("Ronde ${i.r} · ${Tijd.datumKort(i.m.date)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Kaart { GelukWedstrijd(i) }
        }
        var t = "Alleen punten voor de uitslag, zonder bonus voor de doelpuntenmaker."
        if (nul == 1) t += " Bij 1 andere wedstrijd viel een gelukstreffer zonder dat het punten scheelde."
        if (nul > 1) t += " Bij $nul andere wedstrijden viel een gelukstreffer zonder dat het punten scheelde."
        Uitleg(t)
    }
}

@Composable
private fun GelukWedstrijd(i: GelukItem) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${i.m.home} ${i.uitslag.first}-${i.uitslag.second} ${i.m.away}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        GelukGetal(i.netto, vet = true)
    }
    val was = if (i.was == 1) "1 punt" else "${i.was} punten"
    val zonder = if (i.zonder == 1) "1 punt" else "${i.zonder} punten"
    Uitleg("Voorspeld ${i.voorspeld.first}-${i.voorspeld.second}: $was. Zonder de gelukstreffers was het ${i.anders.first}-${i.anders.second} geworden ($zonder).")
    i.momenten.forEach { g ->
        Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${g.doelpunt.minTekst.ifEmpty { "?" }}'", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(38.dp))
            Text(momentTekst(i, g.doelpunt), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            if (g.d == 0) Text("±0", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) else GelukGetal(g.d, vet = true)
        }
    }
}

private fun momentTekst(i: GelukItem, g: GelukDoelpunt): String {
    val ploeg = if (g.voor == "h") i.m.home else i.m.away
    val soort = GELUK_NAAM[g.soort ?: "pen"].orEmpty()
    if (g.soort == "eigen") return "$soort van ${g.wie.ifEmpty { "een speler" }}, goed voor $ploeg"
    return "$soort voor $ploeg" + if (g.wie.isEmpty()) "" else " (${g.wie})"
}

