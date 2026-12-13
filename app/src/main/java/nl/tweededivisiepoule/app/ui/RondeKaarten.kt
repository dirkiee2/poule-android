package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import nl.tweededivisiepoule.app.data.reactiesOp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.heeftVerslag
import nl.tweededivisiepoule.app.data.ingevuld
import nl.tweededivisiepoule.app.data.magTussenstand
import nl.tweededivisiepoule.app.data.reactieAantal
import nl.tweededivisiepoule.app.data.slaTussenstandOp
import nl.tweededivisiepoule.app.data.tussenstandConcept
import nl.tweededivisiepoule.app.data.videos
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.EIGEN_DOELPUNT
import nl.tweededivisiepoule.app.model.LiveStand
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.isEigenDoelpunt
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

// Kaarten van het tabblad Ronde voor wedstrijden die op slot zitten (zoals WedstrijdKaart.swift in de iPhone-app).

/** Rijtje stipjes: één per deelnemer, gekleurd wie al heeft ingevuld (`.dots`). */
@Composable
fun IngevuldStipjes(aantal: Int, totaal: Int, modifier: Modifier = Modifier) {
    val sem = LocalPouleKleuren.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(maxOf(totaal, 0)) { i ->
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (i < aantal) sem.goedOpGroenContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/**
 * Puntenbolletje met alleen het getal: goud = exact, groen = goed, blauw = deels, grijs = niets.
 * Gestippelde rand = voorlopig (live).
 */
@Composable
fun PuntenBol(uitkomst: PouleKern.Uitkomst?, live: Boolean = false, klein: Boolean = false) {
    if (uitkomst == null) {
        Spacer(Modifier.width(if (klein) 24.dp else 34.dp))
        return
    }
    VasteBol("${uitkomst.pts}", uitkomst.niveau, live, klein)
}

@Composable
fun VasteBol(tekst: String, niveau: PouleKern.Uitkomst.Niveau, live: Boolean = false, klein: Boolean = true) {
    val sem = LocalPouleKleuren.current
    val (bg, fg) = when (niveau) {
        PouleKern.Uitkomst.Niveau.EXACT -> sem.exactGoudContainer to sem.exactOpGoudContainer
        PouleKern.Uitkomst.Niveau.GOED -> sem.goedGroenContainer to sem.goedOpGroenContainer
        PouleKern.Uitkomst.Niveau.IETS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PouleKern.Uitkomst.Niveau.NIETS -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rand = fg.copy(alpha = 0.6f)
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = if (klein) 24.dp else 34.dp, minHeight = if (klein) 22.dp else 28.dp)
            .clip(CircleShape)
            .background(if (live) bg.copy(alpha = 0.55f) else bg)
            .then(
                if (live) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = rand,
                            cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                            style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 6.dp)
            .semantics { contentDescription = "$tekst punten" + if (live) ", voorlopig" else "" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tekst,
            style = if (klein) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
    }
}

/** LIVE 34', RUST, Afgelopen, uitslag volgt, Uitgesteld, Bezig · nog geen stand, of de aftrap. */
@Composable
private fun StatusLabel(state: PouleState, m: Wedstrijd, live: LiveStand?) {
    val sem = LocalPouleKleuren.current
    when {
        live != null && live.status != "klaar" -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(sem.liveRood))
            Text(
                when {
                    live.status == "rust" -> "RUST"
                    live.minuut.isBlank() -> "LIVE"
                    else -> "LIVE ${live.minuut}"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = sem.liveRood,
            )
        }
        parseScore(m.result) != null -> Unit
        Tijd.uitgesteld(m) -> StatusPil(
            if (m.status == "gestaakt") "Gestaakt" else "Uitgesteld",
            sem.waarschuwingContainer,
            sem.waarschuwingOpContainer,
        )
        live?.status == "klaar" -> KleinGrijs("Afgelopen, uitslag volgt")
        Tijd.begonnen(m, state.tikMs) -> KleinGrijs("Bezig · nog geen stand")
        else -> KleinGrijs("${Tijd.datumKort(m.date)} · ${m.time.ifEmpty { Tijd.STANDAARD_AFTRAP }}")
    }
}

@Composable
private fun KleinGrijs(tekst: String) {
    Text(tekst, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun makerNaam(n: String): String = when {
    n.isBlank() -> "–"
    isEigenDoelpunt(n) -> EIGEN_DOELPUNT
    else -> n
}

/**
 * Kaart van een wedstrijd die op slot zit: stand (live of uitslag), jouw punten en de voorspellingen van iedereen.
 * Na de uitslag ingeklapt tot jouw voorspelling + punten.
 */
@Composable
fun DichtKaart(
    state: PouleState,
    ronde: Int,
    m: Wedstrijd,
    ingeklapt: Boolean,
    wissel: () -> Unit,
) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val live = state.live(m)
    val (metLive, isLive) = state.metLive(m)
    val stand = parseScore(metLive.result)
    var invullen by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (m.isWvdD) WvddLabel()
                    ClubKnop(m.home, grootte = 24.dp)
                    ClubKnop(m.away, grootte = 24.dp)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    StatusLabel(state, m, live)
                    if (stand != null) {
                        Text(
                            "${stand.first}–${stand.second}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isLive) sem.liveRood else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            if (m.isWvdD && stand != null && !(metLive.scorerHome.isBlank() && metLive.scorerAway.isBlank())) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Eerste doelpunt: ${makerNaam(metLive.scorerHome)} / ${makerNaam(metLive.scorerAway)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.magTussenstand(m)) {
                OutlinedButton(onClick = { invullen = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (live == null) "Stand invullen" else "Stand bijwerken")
                }
            }
            if (state.heeftVerslag(ronde, m) && !ingeklapt) {
                Surface(
                    onClick = { nav.toon(Venster.Verslag(ronde, m.id)) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ListAlt, null, Modifier.size(18.dp))
                        Text("Wedstrijdverslag", style = MaterialTheme.typography.titleSmall)
                        if (isLive) Text("bezig", style = MaterialTheme.typography.labelMedium, color = sem.liveRood)
                        if (state.videos(ronde, m).isNotEmpty()) {
                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(14.dp))
                            Text("Video", style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (ingeklapt) {
                // alleen jouw voorspelling en punten, tik voor de rest
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClick = wissel)
                        .semantics { contentDescription = "Alle voorspellingen tonen" }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JijPil(state, ronde, m)
                    Spacer(Modifier.weight(1f))
                    Text("Alle voorspellingen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Icon(Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                val rest = andereSpelers(state, ronde, m)
                (listOf(state.ik) + rest).chunked(2).forEach { paar ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        paar.forEach { p ->
                            SpelerVak(state, ronde, m, p, isLive, Modifier.weight(1f).fillMaxHeight())
                        }
                        if (paar.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (parseScore(m.result) != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = wissel).padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Inklappen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Rounded.ExpandLess, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (Tijd.begonnen(m, state.tikMs) && !ingeklapt) {
                val n = state.reactieAantal(ronde, m.id)
                OutlinedButton(onClick = { nav.toon(Venster.Reacties(ronde, m.id)) }) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (n > 0) "Reacties · $n" else "Reageer")
                }
            }
        }
    }
    if (invullen) TussenstandVenster(state, ronde, m) { invullen = false }
}

/** Anderen, na een (live) stand gesorteerd op punten. */
private fun andereSpelers(state: PouleState, ronde: Int, m: Wedstrijd): List<String> {
    val rest = state.spelers.filter { it != state.ik }
    if (parseScore(state.metLive(m).first.result) == null) return rest
    val pts = rest.associateWith { state.punten(ronde, m, it)?.pts ?: -1 }
    return rest.sortedWith(compareByDescending<String> { pts[it] ?: 0 }.thenBy { it })
}

/** "Jij 1-0 (7)" (`pc me` in een ingeklapte kaart). */
@Composable
private fun JijPil(state: PouleState, ronde: Int, m: Wedstrijd) {
    val s = parseScore(state.voorspelling(ronde, state.ik)?.scores?.get(m.id))
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.shapes.small),
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Jij", style = MaterialTheme.typography.bodyMedium)
            Text(
                s?.let { "${it.first}-${it.second}" } ?: "–",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (s == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            PuntenBol(state.punten(ronde, m, state.ik), klein = true)
        }
    }
}

/** Vakje in het raster van voorspellingen: naam, voorspelling en punten; lang drukken voor meer. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpelerVak(state: PouleState, ronde: Int, m: Wedstrijd, p: String, live: Boolean, modifier: Modifier) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val ik = p == state.ik
    val v = state.voorspelling(ronde, p)
    val score = parseScore(v?.scores?.get(m.id))
    val u = state.punten(ronde, m, p)
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = if (ik) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .then(if (ik) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.shapes.small) else Modifier)
                .clip(MaterialTheme.shapes.small)
                .combinedClickable(onClick = { nav.open(Pagina.Deelnemer(p)) }, onLongClick = { menu = true }),
        ) {
            Column(Modifier.padding(horizontal = 9.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (ik) "Jij" else state.naam(p),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        ReactieMini(state, ronde, m.id, p)
                    }
                    Text(
                        score?.let { "${it.first}-${it.second}" }
                            ?: if (v == null && state.ingevuld(ronde, p, m.id)) "…" else "–",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (score == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    PuntenBol(u, live = live, klein = true)
                }
                if (m.isWvdD && v != null && score != null) {
                    val k = v.makers(m)
                    if (!(k.h.isBlank() && k.a.isBlank())) {
                        val goed = sem.goedOpGroenContainer
                        val normaal = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = if (u?.hitH == true) goed else normaal,
                                        fontWeight = if (u?.hitH == true) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                ) {
                                    append(makerNaam(k.h))
                                }
                                withStyle(SpanStyle(color = normaal)) { append(" / ") }
                                withStyle(
                                    SpanStyle(
                                        color = if (u?.hitA == true) goed else normaal,
                                        fontWeight = if (u?.hitA == true) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                ) {
                                    append(makerNaam(k.a))
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Bekijk ${if (ik) "jezelf" else state.naam(p)}") },
                onClick = { menu = false; nav.open(Pagina.Deelnemer(p)) },
            )
            if (!ik) {
                DropdownMenuItem(
                    text = { Text("Vergelijk met mij") },
                    onClick = { menu = false; nav.open(Pagina.Vergelijk(ronde, state.ik, p)) },
                )
            }
        }
    }
}

/** Punten van iedereen in deze ronde (`rondeTail`), met live standen als die er zijn. */
@Composable
fun RondePuntenKaart(state: PouleState, ronde: Int) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val ms = state.wedstrijden(ronde)
    if (ms.none { state.metLive(it).first.result.isNotEmpty() }) return
    val live = ms.any { state.metLive(it).second }
    val rij = state.spelers.map { it to state.rondePunten(ronde, it, liveMee = true) }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    val winnaars = state.rondeWinnaars(ronde)
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Punten deze ronde", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (live) {
                Text("Inclusief live standen (voorlopig)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            rij.forEachIndexed { i, (p, pts) ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                var plek = i
                while (plek > 0 && rij[plek - 1].second == pts) plek--
                val ik = p == state.ik
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(if (ik) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                        .clickable { nav.open(Pagina.DeelnemerRonde(p, ronde)) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "${plek + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (plek == 0) sem.goud else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(30.dp),
                    )
                    SpelerAvatar(state.naam(p), state.foto(p), 24.dp, ik)
                    Row(
                        Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            if (ik) "Jij" else state.naam(p),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (ik) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (p in winnaars) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(sem.goud)
                                    .semantics { contentDescription = "rondewinst" },
                            )
                        }
                    }
                    Text("$pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Korte puntenuitleg onderin de rondekop: één knop naar alle regels, plus een melding bij live punten. */
@Composable
fun PuntenLegenda(live: Boolean) {
    var toon by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (live) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VasteBol("5", PouleKern.Uitkomst.Niveau.GOED, live = true)
                Text(
                    "Gestippelde punten zijn voorlopig (live) en tellen pas als de uitslag bevestigd is.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        TextButton(onClick = { toon = true }) {
            Icon(Icons.Rounded.Info, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Uitleg punten")
        }
    }
    if (toon) PuntenUitlegVenster { toon = false }
}

/** De hele puntentelling (`rulesBlock`), als venster. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PuntenUitlegVenster(onSluit: () -> Unit) {
    val wedstrijd = listOf(
        Triple("Exacte uitslag", "10", "12"),
        Triple("Gelijkspel goed (andere stand)", "7", "8"),
        Triple("Winnaar + goals van één ploeg", "7", "8"),
        Triple("Alleen winnaar goed", "5", "6"),
        Triple("Alleen goals thuis- of uitploeg goed", "2", "2"),
        Triple("Eerste doelpuntenmaker goed (per ploeg)", "–", "+4"),
        Triple("Ploeg scoort niet en geen doelpuntenmaker voorspeld (per ploeg)", "–", "+4"),
    )
    val extra = listOf(
        "Kampioen goed" to "30",
        "Eindpositie goed (plek 2–18)" to "10",
        "Eén plek ernaast" to "6",
        "Twee plekken ernaast" to "2",
        "Topscorer Tweede Divisie goed" to "30",
    )
    ModalBottomSheet(onDismissRequest = onSluit, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Puntentelling", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth()) {
                Text("Wedstrijd", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Text("Normaal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                Text("WvdD", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            }
            wedstrijd.forEach { (t, n, w) ->
                Row(
                    Modifier.fillMaxWidth().semantics { contentDescription = "$t: normaal $n, Wedstrijd van de Dag $w" },
                ) {
                    Text(t, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(n, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                    Text(w, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Extra (einde seizoen)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            extra.forEach { (t, n) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(t, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(n, style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VasteBol("10", PouleKern.Uitkomst.Niveau.EXACT)
                UitlegTekst("Goud betekent exact: de juiste uitslag, en bij de Wedstrijd van de Dag ook beide eerste doelpuntenmakers goed.")
            }
            UitlegTekst(
                "Is het eerste doelpunt van een ploeg een eigen doelpunt van de tegenstander, dan is Eigen doelpunt " +
                    "(onderaan de keuzelijst) de goede eerste doelpuntenmaker voor die ploeg, wie het ook maakte.",
            )
            UitlegTekst(
                "Een wedstrijd gaat op slot bij de aftrap (standaard ${Tijd.STANDAARD_AFTRAP} als er geen tijd bekend is). " +
                    "Voorspellingen van anderen zie je pas na de aftrap.",
            )
            UitlegTekst("In de superronde (laatste speelronde) is elke wedstrijd een Wedstrijd van de Dag.")
            UitlegTekst(
                "Wie in een ronde de meeste punten haalt, krijgt een medaille (zodra alle uitslagen van die ronde zijn ingevuld). " +
                    "Bij gelijke punten in het klassement gaat wie meer medailles heeft voor.",
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UitlegTekst(t: String) {
    Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Tussenstand invullen (`liveCell`/`saveLive`), alleen als de beheerder live standen op handmatig heeft gezet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TussenstandVenster(state: PouleState, ronde: Int, m: Wedstrijd, onSluit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val c = remember { state.tussenstandConcept(ronde, m) }
    var h by remember { mutableStateOf(c.h) }
    var a by remember { mutableStateOf(c.a) }
    var sh by remember { mutableStateOf(c.sh) }
    var sa by remember { mutableStateOf(c.sa) }
    var bezig by remember { mutableStateOf(false) }
    var fout by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onSluit, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Tussenstand invullen", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(m.home, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = h,
                    onValueChange = { h = it.filter(Char::isDigit).take(2) },
                    singleLine = true,
                    placeholder = { Text("–") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(64.dp).semantics { contentDescription = "Tussenstand ${m.home}" },
                )
                Text("–")
                OutlinedTextField(
                    value = a,
                    onValueChange = { a = it.filter(Char::isDigit).take(2) },
                    singleLine = true,
                    placeholder = { Text("–") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(64.dp).semantics { contentDescription = "Tussenstand ${m.away}" },
                )
                Text(m.away, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            }
            UitlegTekst("Laat beide vakjes leeg om de tussenstand te wissen.")
            if (m.isWvdD) {
                Text("Eerste doelpuntenmaker", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                TussenMaker(state, m.home, sh, actief = (h.toIntOrNull() ?: 0) > 0) { sh = it }
                TussenMaker(state, m.away, sa, actief = (a.toIntOrNull() ?: 0) > 0) { sa = it }
            }
            fout?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onSluit) { Text("Annuleren") }
                Button(
                    enabled = !bezig,
                    onClick = {
                        bezig = true
                        scope.launch {
                            runCatching { state.slaTussenstandOp(ronde, m, h, a, sh, sa) }
                                .onSuccess { onSluit() }
                                .onFailure { fout = "Bijwerken lukte niet: ${it.message}" }
                            bezig = false
                        }
                    },
                ) { Text(if (bezig) "Opslaan…" else "Stand opslaan") }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TussenMaker(state: PouleState, club: String, waarde: String, actief: Boolean, onKies: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val namen = state.selectie(club).flatMap { it.namen }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = actief, modifier = Modifier.fillMaxWidth()) {
            Text(club, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(waarde.ifBlank { "–" }, maxLines = 1)
            Icon(Icons.Rounded.ExpandMore, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            val opties = buildList {
                add("")
                addAll(namen)
                add(EIGEN_DOELPUNT)
                if (waarde.isNotBlank() && waarde !in namen && waarde != EIGEN_DOELPUNT) add(waarde)
            }
            opties.forEach { n ->
                DropdownMenuItem(text = { Text(n.ifBlank { "–" }) }, onClick = { open = false; onKies(n) })
            }
        }
    }
}

/** Gekleurde regels per deelnemer: "✓ Piet" of "Klaas 3/9 · makers" (wie is al klaar). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KlaarChips(state: PouleState, ronde: Int) {
    val sem = LocalPouleKleuren.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.klaarStatus(ronde).forEach { x ->
            val (bg, fg) = when {
                x.klaar -> sem.goedGroenContainer to sem.goedOpGroenContainer
                x.n > 0 -> sem.waarschuwingContainer to sem.waarschuwingOpContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
            }
            val tekst = (if (x.klaar) "✓ " else "") + state.naam(x.p) +
                if (x.klaar) "" else " ${x.n}/${x.totaal}" + if (x.makersOntbreken) " · makers" else ""
            Surface(shape = CircleShape, color = bg, contentColor = fg) {
                Text(
                    tekst,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** Kleine emoji's achter een naam (`rxMini` in de webapp, `ReactieMini` in de iPhone-app): 😂2🔥 */
@Composable
fun ReactieMini(state: PouleState, ronde: Int, mid: String, naar: String) {
    val l = state.reactiesOp(ronde, mid, naar)
    if (l.isEmpty()) return
    Text(
        l.joinToString("") { (e, van) -> e + if (van.size > 1) "${van.size}" else "" },
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        modifier = Modifier.semantics {
            contentDescription = "Reacties: " + l.joinToString(", ") { (e, van) -> "$e ${van.size}" }
        },
    )
}
