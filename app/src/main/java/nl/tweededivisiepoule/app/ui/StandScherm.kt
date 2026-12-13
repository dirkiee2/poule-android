package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.WatAls
import nl.tweededivisiepoule.app.data.WatAlsRij
import nl.tweededivisiepoule.app.data.heeftExtraPunten
import nl.tweededivisiepoule.app.data.watAls
import nl.tweededivisiepoule.app.model.StandRij
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/**
 * Tabblad Stand (`vKlassement` in de webapp, `StandScherm` in de iPhone-app).
 * Loopt er een ronde, dan kies je in de kop van de kaart tussen Live/Tussenstand en Officieel.
 */
@Composable
fun StandScherm(
    state: PouleState,
    binnenRuimte: PaddingValues,
    startDeel: Int = 0,
    startOfficieel: Boolean = false,
) {
    var deel by rememberSaveable { mutableStateOf(startDeel) }
    var officieel by rememberSaveable { mutableStateOf(startOfficieel) }
    /** Eerdere stand bekijken ("Zo stond het na ronde 5"); 0 = de huidige. */
    var tot by rememberSaveable { mutableStateOf(0) }

    val laatste = state.laatsteAfgeslotenRonde()
    val bezig = if (tot == 0) state.rondesBezig() else emptyList()
    val toonLive = bezig.isNotEmpty() && !officieel

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = binnenRuimte.calculateTopPadding() + 8.dp,
            bottom = binnenRuimte.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "deel") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Klassement", "Statistieken", "Weetjes").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = deel == i,
                        onClick = { deel = i },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = 3),
                        icon = {},
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }
        }
        if (!state.geladen) {
            item(key = "laden") {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }
        when (deel) {
            1 -> item(key = "statistieken") { StatistiekenDeel(state) }
            2 -> item(key = "weetjes") { WeetjesDeel(state) }
            else -> {
                item(key = "klassement") {
                    if (toonLive) {
                        LiveStandKaart(state, bezig, laatste, onOfficieel = { officieel = it })
                    } else {
                        OfficieleStandKaart(
                            state = state,
                            laatste = laatste,
                            tot = tot,
                            onTot = { tot = it },
                            bezig = bezig,
                            onOfficieel = { officieel = it },
                        )
                    }
                }
                if (state.rondeNummers.any { state.rondeWinnaars(it).isNotEmpty() }) {
                    item(key = "medailleUitleg") { MedailleUitleg() }
                }
                item(key = "perRonde") { PuntenPerRonde(state, if (tot == 0) laatste else tot) }
                if (tot == 0) {
                    state.watAls()?.let { w -> item(key = "watAls") { WatAlsKaart(state, w) } }
                }
            }
        }
    }
}

/** Compacte wissel tussen Live/Tussenstand en Officieel in de kop van de klassementskaart. */
@Composable
private fun StandModusWissel(officieel: Boolean, liveLabel: String, onOfficieel: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        listOf(false to liveLabel, true to "Officieel").forEachIndexed { i, (waarde, label) ->
            SegmentedButton(
                selected = officieel == waarde,
                onClick = { onOfficieel(waarde) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = 2),
                icon = {},
                label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaartKop(titel: @Composable () -> Unit, rechts: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Box { titel() }
        rechts()
    }
}

// ---------- Live / tussenstand ----------

@Composable
private fun LiveStandKaart(state: PouleState, bezig: List<Int>, laatste: Int, onOfficieel: (Boolean) -> Unit) {
    val live = state.ietsLive()
    val plekNu = state.stand(tot = laatste, metExtras = true).associate { it.p to it.rank }
    val rijen = state.stand(tot = state.rondeNummers.lastOrNull() ?: 0, metExtras = true, liveMee = true)
    val rondes = bezig.joinToString(", ")
    val kopTitel = if (live) "Als het zo blijft" else "Tussenstand ronde $rondes"
    val met = if (live) "de live standen en " else ""
    Kaart {
        KaartKop(
            titel = { Text(kopTitel, style = MaterialTheme.typography.titleMedium, maxLines = 2) },
            rechts = { StandModusWissel(false, if (live) "Live" else "Tussenstand", onOfficieel) },
        )
        Text(
            if (laatste > 0) {
                "Met ${met}de uitslagen van ronde $rondes die er al zijn. Pijltjes: verschil met de officiële stand na ronde $laatste."
            } else {
                "Met ${met}de uitslagen van ronde $rondes die er al zijn."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StandTabel(
            state = state,
            rijen = rijen,
            kolomKoppen = listOf(bezig.joinToString("+") { "R$it" }),
            verschil = { x -> (plekNu[x.p] ?: x.rank) - x.rank },
            toonVerschil = laatste > 0,
            cellen = { x -> listOf("+" + bezig.sumOf { r -> state.rondePunten(r, x.p, liveMee = true) }) },
        )
    }
}

// ---------- Officiële stand ----------

@Composable
private fun OfficieleStandKaart(
    state: PouleState,
    laatste: Int,
    tot: Int,
    onTot: (Int) -> Unit,
    bezig: List<Int>,
    onOfficieel: (Boolean) -> Unit,
) {
    val eerder = tot.takeIf { it in 1 until laatste }
    val na = eerder ?: laatste
    val metExtras = eerder == null && state.heeftExtraPunten
    val rijen = state.stand(tot = na, metExtras = eerder == null)
    val vorige = state.stand(tot = na - 1, metExtras = false).associate { it.p to it.rank }
    val liveLabel = if (state.ietsLive()) "Live" else "Tussenstand"
    val uitleg = when {
        eerder != null -> "Zo stond het na ronde $eerder."
        na > 0 && state.wedstrijden(na).any { parseScore(it.result) == null } ->
            "Nog niet alle uitslagen van ronde $na zijn bekend."
        bezig.isNotEmpty() -> "Ronde ${bezig.joinToString(", ")} telt mee zodra alle uitslagen zijn ingevuld."
        else -> null
    }
    Kaart {
        KaartKop(
            titel = {
                if (na > 0) {
                    RondeMenu(na, state.rondeNummers.filter { it <= laatste }.reversed()) { r ->
                        onTot(if (r == laatste) 0 else r)
                    }
                } else {
                    Text("Nog geen uitslagen", style = MaterialTheme.typography.titleMedium)
                }
            },
            rechts = {
                if (eerder != null) {
                    TextButton(onClick = { onTot(0) }) { Text("Huidige stand") }
                } else if (bezig.isNotEmpty()) {
                    StandModusWissel(true, liveLabel, onOfficieel)
                }
            },
        )
        if (uitleg != null) {
            Text(uitleg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StandTabel(
            state = state,
            rijen = rijen,
            kolomKoppen = buildList {
                if (na > 0) add("R$na")
                if (metExtras) add("Extra")
            },
            verschil = { x -> (vorige[x.p] ?: x.rank) - x.rank },
            toonVerschil = na > 1,
            cellen = { x ->
                buildList {
                    if (na > 0) add("+${state.rondePunten(na, x.p, liveMee = false)}")
                    if (metExtras) add(x.ex?.toString() ?: "–")
                }
            },
        )
    }
}

/** "Na ronde 8 ▾": kies een eerdere stand. */
@Composable
private fun RondeMenu(na: Int, keuzes: List<Int>, onKies: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable { open = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Na ronde $na", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Andere ronde kiezen")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            keuzes.forEach { r ->
                DropdownMenuItem(
                    text = { Text("Na ronde $r") },
                    onClick = {
                        open = false
                        onKies(r)
                    },
                )
            }
        }
    }
}

// ---------- Regels van de tabel ----------

private object Maat {
    val plek = 30.dp
    val verschil = 30.dp
    val kolom = 40.dp
    val totaal = 42.dp
    val pijl = 16.dp
}

@Composable
private fun StandTabel(
    state: PouleState,
    rijen: List<StandRij>,
    kolomKoppen: List<String>,
    verschil: (StandRij) -> Int,
    toonVerschil: Boolean,
    cellen: (StandRij) -> List<String>,
) {
    Column {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            KopTekst("#", Modifier.width(Maat.plek))
            Spacer(Modifier.width(Maat.verschil))
            KopTekst("Speler", Modifier.weight(1f))
            kolomKoppen.forEach { KopTekst(it, Modifier.width(Maat.kolom), TextAlign.End) }
            KopTekst("Totaal", Modifier.width(Maat.totaal), TextAlign.End)
            Spacer(Modifier.width(Maat.pijl))
        }
        rijen.forEachIndexed { i, x ->
            if (i > 0 && x.p != state.ik && rijen[i - 1].p != state.ik) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 36.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
            }
            StandRegel(state, x, verschil(x), toonVerschil, cellen(x))
        }
    }
}

@Composable
private fun KopTekst(t: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        t,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        textAlign = align,
        modifier = modifier,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StandRegel(state: PouleState, rij: StandRij, verschil: Int, toonVerschil: Boolean, kolommen: List<String>) {
    val nav = LocalNavigatie.current
    val ik = rij.p == state.ik
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(if (ik) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
                .combinedClickable(onClick = { nav.open(Pagina.Deelnemer(rij.p)) }, onLongClick = { menu = true })
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PlekGetal(rij.rank, Modifier.width(Maat.plek))
            VerschilLabel(verschil, toonVerschil, Modifier.width(Maat.verschil))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SpelerAvatar(naam = state.naam(rij.p), fotoDataUri = state.foto(rij.p), grootte = 26.dp, isIk = ik)
                Text(
                    state.naam(rij.p),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (rij.medals > 0) Medaille(rij.medals)
            }
            kolommen.forEach { k ->
                Text(
                    k,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(Maat.kolom),
                )
            }
            Text(
                "${rij.pts}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.End,
                modifier = Modifier.width(Maat.totaal),
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(Maat.pijl),
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Bekijk ${if (ik) "jezelf" else state.naam(rij.p)}") },
                onClick = { menu = false; nav.open(Pagina.Deelnemer(rij.p)) },
            )
            if (!ik) {
                DropdownMenuItem(
                    text = { Text("Vergelijk met mij") },
                    onClick = { menu = false; nav.open(Pagina.Vergelijk(state.startRonde(), state.ik, rij.p)) },
                )
            }
        }
    }
}

/** Plek in het klassement; de eerste drie in een gekleurd rondje (goud, zilver, brons). */
@Composable
internal fun PlekGetal(rank: Int, modifier: Modifier) {
    val sem = LocalPouleKleuren.current
    val kleur = when (rank) {
        1 -> sem.exactGoudContainer to sem.exactOpGoudContainer
        2 -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
        3 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> null
    }
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (kleur != null) {
            Box(
                Modifier
                    .size(26.dp)
                    .background(kleur.first, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = kleur.second)
            }
        } else {
            Text(
                "$rank",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
internal fun VerschilLabel(verschil: Int, tonen: Boolean, modifier: Modifier) {
    val sem = LocalPouleKleuren.current
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (!tonen || verschil == 0) {
            Text(
                if (tonen) "=" else "–",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline,
            )
        } else {
            val omhoog = verschil > 0
            Text(
                if (omhoog) "▲$verschil" else "▼${-verschil}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (omhoog) sem.goedOpGroenContainer else sem.liveOpContainer,
                maxLines = 1,
                modifier = Modifier
                    .background(if (omhoog) sem.goedGroenContainer else sem.liveContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
    }
}

/** Gouden bolletje met het aantal gewonnen rondes. */
@Composable
fun Medaille(aantal: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        GoudStip(9.dp)
        Text(
            "$aantal",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GoudStip(maat: Dp) {
    val sem = LocalPouleKleuren.current
    Box(
        Modifier
            .size(maat)
            .background(sem.goud, CircleShape)
            .border(1.dp, sem.exactOpGoudContainer.copy(alpha = 0.35f), CircleShape),
    )
}

@Composable
private fun MedailleUitleg() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Medaille(3)
        Text(
            "= aantal rondes gewonnen (de meeste punten van die ronde).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- Punten per ronde ----------

@Composable
private fun PuntenPerRonde(state: PouleState, tot: Int) {
    val rondes = state.rondeNummers.filter { it <= tot && state.rondeHeeftUitslag(it) }
    if (rondes.isEmpty()) return
    val volgorde = state.stand(tot = tot, metExtras = false).map { it.p }
    val rijHoogte = 34.dp
    val kopHoogte = 24.dp
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    val zacht = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    Kaart(
        titel = "Punten per ronde",
        rechtsBoven = if (rondes.size > 4) {
            { Text("Veeg ←", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline) }
        } else {
            null
        },
    ) {
        Row {
            Column(Modifier.width(96.dp)) {
                Spacer(Modifier.height(kopHoogte))
                volgorde.forEach { p ->
                    val ik = p == state.ik
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(rijHoogte)
                            .background(
                                if (ik) zacht else MaterialTheme.colorScheme.surfaceContainerLow,
                                RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp),
                            )
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            if (ik) "Jij" else state.naam(p),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (ik) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                Modifier
                    .width(1.dp)
                    .height(kopHoogte + rijHoogte * volgorde.size)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Row(
                Modifier
                    .weight(1f)
                    .horizontalScroll(scroll),
            ) {
                rondes.forEachIndexed { i, r ->
                    val winnaars = state.rondeWinnaars(r)
                    val vorm = if (i == rondes.lastIndex) RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(0.dp)
                    Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(kopHoogte), contentAlignment = Alignment.Center) {
                            KopTekst("R$r", Modifier, TextAlign.Center)
                        }
                        volgorde.forEach { p ->
                            val ik = p == state.ik
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rijHoogte)
                                    .background(if (ik) zacht else MaterialTheme.colorScheme.surfaceContainerLow, vorm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (p in winnaars) {
                                    GoudStip(7.dp)
                                    Spacer(Modifier.width(3.dp))
                                }
                                Text(
                                    "${state.rondePunten(r, p, liveMee = false)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (ik) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Wat als ----------

/** "Als het seizoen nu stopt" onder het klassement (`watAlsCard` in de webapp, `WatAlsKaart` in de iPhone-app). */
@Composable
private fun WatAlsKaart(state: PouleState, w: WatAls) {
    val nav = LocalNavigatie.current
    val uitleg = buildString {
        append("Inclusief de extra punten voor eindstand en topscorer")
        if (w.leiders.isNotEmpty()) append(" (topscorer nu: ${w.leiders.joinToString(", ")}, ${w.topGoals} doelpunten)")
        append(".")
    }
    val slot = if (w.rondesOver == 0) {
        "Alle rondes zijn gespeeld; wachten op de eindstand van de beheerder."
    } else {
        val rondes = if (w.rondesOver == 1) "ronde" else "rondes"
        "Nog ${w.rondesOver} $rondes te spelen: per deelnemer nog maximaal ${w.maxOver} punten te verdienen, " +
            "plus de extra punten. Er kan dus nog van alles gebeuren."
    }
    Kaart {
        Column {
            Text(
                "WAT ALS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Als het seizoen nu stopt", style = MaterialTheme.typography.titleMedium)
        }
        Text(uitleg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KopTekst("#", Modifier.width(26.dp))
                Spacer(Modifier.width(Maat.verschil))
                KopTekst("Speler", Modifier.weight(1f))
                KopTekst("Nu", Modifier.width(38.dp), TextAlign.End)
                KopTekst("Extra", Modifier.width(40.dp), TextAlign.End)
                KopTekst("Totaal", Modifier.width(44.dp), TextAlign.End)
            }
            w.rijen.forEach { x -> WatAlsRegel(state, x) { nav.open(Pagina.Deelnemer(x.p)) } }
        }
        Text(slot, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WatAlsRegel(state: PouleState, x: WatAlsRij, onKlik: () -> Unit) {
    val ik = x.p == state.ik
    val zacht = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (ik) zacht else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onKlik)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("${x.rank}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(26.dp))
        VerschilLabel(x.verschil, true, Modifier.width(Maat.verschil))
        Text(
            if (ik) "${state.naam(x.p)} (jij)" else state.naam(x.p),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Getal("${x.nu}", 38.dp)
        Getal("+${x.extra}", 40.dp)
        Text("${x.pts}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
    }
}

@Composable
private fun Getal(t: String, breedte: Dp) {
    Text(
        t,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(breedte),
    )
}
