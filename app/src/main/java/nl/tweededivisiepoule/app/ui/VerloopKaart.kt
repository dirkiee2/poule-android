package nl.tweededivisiepoule.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.VerloopMoment
import nl.tweededivisiepoule.app.data.rondeVerloop
import nl.tweededivisiepoule.app.data.verloopStandaard
import nl.tweededivisiepoule.app.data.verloopVerschil
import nl.tweededivisiepoule.app.data.verslagId
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren
import nl.tweededivisiepoule.app.ui.theme.spelerKleur

private fun metTeken(d: Int) = if (d > 0) "+$d" else "$d"

/**
 * Kaart "Verloop van de ronde" (`tlCard`): rondepunten of plek per speler door de middag. De x-as telt
 * de momenten (aftrap, doelpunt, einde), zodat een nacht ertussen geen lege ruimte geeft.
 */
@Composable
fun VerloopKaart(state: PouleState, r: Int) {
    LaunchedEffect(r) { state.volgSeizoen(verslagId(r)) }
    // Uitrekenen buiten de hoofdthread; opnieuw bij nieuwe gegevens of elke minuut
    val v by produceState(
        initialValue = emptyList<VerloopMoment>(),
        r, state.rondes, state.voorspellingen, state.liveStanden, state.liveFs, state.seizoen[verslagId(r)], state.tikMs / 60_000L,
    ) {
        value = withContext(Dispatchers.Default) { runCatching { state.rondeVerloop(r) }.getOrDefault(emptyList()) }
    }
    if (v.size < 2) return
    VerloopInhoud(state, r, v)
}

@Composable
private fun VerloopInhoud(state: PouleState, r: Int, v: List<VerloopMoment>) {
    var plekModus by rememberSaveable(r) { mutableStateOf(false) }
    var aan by remember(r) { mutableStateOf<Set<String>?>(null) }
    var gekozen by remember(r) { mutableStateOf<Int?>(null) }
    var uitleg by remember { mutableStateOf(false) }
    val hl = aan ?: state.verloopStandaard(v)
    val si = (gekozen ?: v.lastIndex).coerceIn(0, v.lastIndex)
    val eind = v.last()
    val volgorde = state.spelers.withIndex()
        .sortedWith(compareByDescending<IndexedValue<String>> { eind.punten[it.value] ?: 0 }.thenBy { it.index })
        .map { it.value }
    val chips = if (state.ik in state.spelers) listOf(state.ik) + volgorde.filter { it != state.ik } else volgorde
    val wie = if (state.ik in hl) state.ik else volgorde.firstOrNull { it in hl }
    val sem = LocalPouleKleuren.current

    Kaart(modifier = Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ronde $r", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Verloop van de ronde", style = MaterialTheme.typography.titleMedium)
            }
            SingleChoiceSegmentedButtonRow {
                listOf("Punten", "Plek").forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = plekModus == (i == 1),
                        onClick = { plekModus = i == 1 },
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
                    selected = p in hl,
                    onClick = { if (p !in hl || hl.size > 1) aan = if (p in hl) hl - p else hl + p },
                    label = { Text(state.wie(p)) },
                    leadingIcon = { Canvas(Modifier.size(10.dp)) { drawCircle(kleur) } },
                )
            }
        }
        val kleuren = state.spelers.associateWith { spelerKleur(it, state.spelers) }
        Grafiek(state, v, hl, si, plekModus, kleuren) { gekozen = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            asLabels(v.size).forEach { i ->
                Text(Tijd.klok(v[i].t), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Wat er op het gekozen moment gebeurde
        val q = v[si]
        val d = if (wie != null && q.soort == "goal") verloopVerschil(v, si, wie) else 0
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics(mergeDescendants = true) {}) {
            if (d != 0) {
                Text(
                    metTeken(d),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (d > 0) sem.goedOpGroenContainer else MaterialTheme.colorScheme.error,
                )
            }
            Column {
                Text(q.label, style = MaterialTheme.typography.bodyMedium)
                if (wie != null) {
                    val pts = q.punten[wie] ?: 0
                    Text(
                        "${state.wie(wie)}: $pts ${if (pts == 1) "punt" else "punten"}, ${q.plek[wie] ?: 0}e",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        if (wie != null) GrootsteMomenten(state, v, wie, gekozen) { gekozen = it }
        TextButton(onClick = { uitleg = !uitleg }) { Text("Hoe werkt dit?") }
        if (uitleg) {
            Uitleg(
                "De app speelt de ronde na met de doelpunten uit het wedstrijdverslag. De tijden zijn geschat " +
                    "(aftrap + minuut, plus een kwartier rust), dus een doelpunt kan een paar minuten verschoven staan. " +
                    "Het laatste punt is altijd de echte stand.",
            )
        }
    }
}

/** Hooguit vier tijden onder de as, gelijk verdeeld. */
private fun asLabels(n: Int): List<Int> {
    if (n <= 1) return listOf(0)
    val stuks = minOf(4, n)
    return (0 until stuks).map { Math.round(it.toDouble() * (n - 1) / (stuks - 1)).toInt() }.distinct()
}

@Composable
private fun Grafiek(
    state: PouleState,
    v: List<VerloopMoment>,
    hl: Set<String>,
    si: Int,
    plekModus: Boolean,
    kleuren: Map<String, Color>,
    kies: (Int) -> Unit,
) {
    val raster = MaterialTheme.colorScheme.outlineVariant
    val gekozenKleur = MaterialTheme.colorScheme.primary
    val balKleur = MaterialTheme.colorScheme.onSurfaceVariant
    val labelKleur = MaterialTheme.colorScheme.onSurfaceVariant
    val lijnen = state.spelers.filter { it in hl }
    val n = state.spelers.size.coerceAtLeast(2)
    val maxPunten = (v.flatMap { it.punten.values }.maxOrNull() ?: 0).coerceAtLeast(1)
    val wie = if (state.ik in hl) state.ik else lijnen.firstOrNull()
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.height(200.dp).padding(end = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(if (plekModus) "1" else "$maxPunten", style = MaterialTheme.typography.labelSmall, color = labelKleur)
            Text(if (plekModus) "$n" else "0", style = MaterialTheme.typography.labelSmall, color = labelKleur)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(200.dp)
                .semantics {
                    contentDescription = "Grafiek van de ${if (plekModus) "plek" else "punten"} per speler door de ronde" +
                        (wie?.let { ", ${state.wie(it)} nu ${v.last().punten[it] ?: 0} punten" } ?: "")
                }
                .pointerInput(v.size) {
                    detectTapGestures { o -> kies(((o.x / size.width) * (v.size - 1)).let { Math.round(it) }.coerceIn(0, v.size - 1)) }
                }
                .pointerInput(v.size) {
                    detectHorizontalDragGestures { c, _ -> kies(((c.position.x / size.width) * (v.size - 1)).let { Math.round(it) }.coerceIn(0, v.size - 1)) }
                },
        ) {
            val onder = size.height - 14.dp.toPx() // ruimte voor de doelpuntballetjes
            fun x(i: Int) = if (v.size <= 1) 0f else i.toFloat() / (v.size - 1) * (size.width - 8f) + 4f
            fun y(m: VerloopMoment, p: String): Float =
                if (plekModus) {
                    ((m.plek[p] ?: n) - 1).toFloat() / (n - 1) * (onder - 8f) + 4f
                } else {
                    onder - 4f - (m.punten[p] ?: 0).toFloat() / maxPunten * (onder - 8f)
                }
            // raster
            for (k in 0..3) {
                val yy = 4f + k * (onder - 8f) / 3f
                drawLine(raster, Offset(0f, yy), Offset(size.width, yy), strokeWidth = 1f)
            }
            // gekozen moment
            drawLine(
                gekozenKleur.copy(alpha = 0.5f),
                Offset(x(si), 0f),
                Offset(x(si), size.height),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
            )
            // lijnen (trapjes)
            lijnen.forEach { p ->
                val kleur = kleuren[p] ?: gekozenKleur
                val pad = Path()
                v.forEachIndexed { i, m ->
                    if (i == 0) {
                        pad.moveTo(x(i), y(m, p))
                    } else {
                        pad.lineTo(x(i), y(v[i - 1], p))
                        pad.lineTo(x(i), y(m, p))
                    }
                }
                drawPath(pad, kleur, style = Stroke(width = (if (p == state.ik) 3 else 2).dp.toPx()))
                drawCircle(kleur, radius = (if (p == state.ik) 5 else 4).dp.toPx(), center = Offset(x(si), y(v[si], p)))
            }
            // doelpunten als balletjes onder de grafiek
            v.forEach { m ->
                if (m.soort == "goal") {
                    drawCircle(
                        if (m.nr == si) gekozenKleur else balKleur.copy(alpha = 0.6f),
                        radius = (if (m.nr == si) 5 else 3).dp.toPx(),
                        center = Offset(x(m.nr), size.height - 6.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
private fun GrootsteMomenten(state: PouleState, v: List<VerloopMoment>, wie: String, gekozen: Int?, kies: (Int) -> Unit) {
    val sem = LocalPouleKleuren.current
    val groot = v.indices
        .mapNotNull { i -> val d = if (v[i].soort == "goal") verloopVerschil(v, i, wie) else 0; if (d == 0) null else i to d }
        .sortedWith(compareByDescending<Pair<Int, Int>> { kotlin.math.abs(it.second) }.thenBy { it.first })
        .take(3)
        .sortedBy { it.first }
    if (groot.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            if (wie == state.ik) "Grootste momenten" else "Grootste momenten van ${state.naam(wie)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        groot.forEach { (i, d) ->
            Surface(
                onClick = { kies(i) },
                shape = MaterialTheme.shapes.small,
                color = if (gekozen == i) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        metTeken(d),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (d > 0) sem.goedOpGroenContainer else MaterialTheme.colorScheme.error,
                        modifier = Modifier.width(32.dp),
                    )
                    Text(v[i].label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
