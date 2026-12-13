package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import nl.tweededivisiepoule.app.data.DeelnemerRonde
import nl.tweededivisiepoule.app.data.DeelnemerStats
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.seizoenBeschikbaar
import nl.tweededivisiepoule.app.data.Soort
import nl.tweededivisiepoule.app.data.deelnemerStats
import nl.tweededivisiepoule.app.data.standVan
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/** Pagina van één deelnemer (`playerModal`): plek, vorm, beste/slechtste ronde, verdeling, typisch en alle rondes. */
@Composable
fun DeelnemerPagina(state: PouleState, p: String) {
    val nav = LocalNavigatie.current
    val st = state.deelnemerStats(p)
    val rij = state.standVan(p)
    val seizoen = state.seizoenBeschikbaar()

    PaginaSchil(
        titel = state.naam(p),
        acties = { DeelnemerMenu(state, p) },
    ) { binnen ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = binnen.calculateTopPadding() + 4.dp,
                bottom = binnen.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "kop") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (rij != null) Bovenkop("Stand · ${rij.rank}e plaats")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val foto = state.foto(p)
                        SpelerAvatar(
                            naam = state.naam(p),
                            fotoDataUri = foto,
                            grootte = 64.dp,
                            isIk = p == state.ik,
                            modifier = if (foto.isNotEmpty()) {
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { nav.toon(Venster.Foto(p)) }
                            } else {
                                Modifier
                            },
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(state.naam(p), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            val fav = state.profielen[p]?.fav.orEmpty()
                            val bijnaam = state.naam(p) != p
                            if (bijnaam || fav.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (bijnaam) Uitleg(p)
                                    if (bijnaam && fav.isNotEmpty()) Uitleg("·")
                                    if (fav.isNotEmpty()) ClubKnop(fav, grootte = 18.dp)
                                }
                            } else if (p == state.ik) {
                                Uitleg("Dat ben jij")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tegel("${rij?.pts ?: 0}", "punten", Modifier.weight(1f))
                        Tegel("${st.exact}", if (st.exact == 1) "exacte uitslag" else "exacte uitslagen", Modifier.weight(1f))
                        val med = rij?.medals ?: 0
                        Tegel("$med", if (med == 1) "medaille" else "medailles", Modifier.weight(1f))
                    }
                }
            }
            if (p != state.ik || seizoen != null) {
                item(key = "knoppen") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (p != state.ik) {
                            Button(
                                onClick = { nav.open(Pagina.Vergelijk(state.startRonde(), state.ik, p)) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.CompareArrows, null, Modifier.size(18.dp))
                                Text("  Vergelijk met mij")
                            }
                        }
                        if (seizoen != null) {
                            OutlinedButton(
                                onClick = { nav.open(Pagina.Seizoen(p, seizoen.first, seizoen.second)) },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.AutoStories, null, Modifier.size(18.dp))
                                Text(if (p == state.ik) "  Jouw seizoen" else "  Seizoen")
                            }
                        }
                    }
                }
            }
            item(key = "vorm") {
                val vorm = st.rondes.filter { it.iets }.takeLast(5)
                Kaart(titel = "Vorm · laatste ${if (vorm.isEmpty()) 5 else vorm.size} rondes") {
                    if (vorm.isEmpty()) {
                        Uitleg("Nog geen uitslagen.")
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            vorm.forEach { x -> VormTegel(x, Modifier.weight(1f)) { nav.open(Pagina.DeelnemerRonde(p, x.r)) } }
                        }
                    }
                }
            }
            item(key = "besteSlechtste") {
                Kaart(titel = "Beste en slechtste ronde") {
                    val beste = st.beste
                    if (beste == null) {
                        Uitleg("Zodra een ronde helemaal gespeeld is, zie je hier de beste en slechtste ronde.")
                    } else {
                        val sem = LocalPouleKleuren.current
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RondeBlok("Beste ronde", beste, sem.goedOpGroenContainer, Modifier.weight(1f)) {
                                nav.open(Pagina.DeelnemerRonde(p, beste.r))
                            }
                            val sl = st.slechtste
                            if (sl != null && sl.r != beste.r) {
                                RondeBlok("Slechtste ronde", sl, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f)) {
                                    nav.open(Pagina.DeelnemerRonde(p, sl.r))
                                }
                            }
                        }
                    }
                }
            }
            item(key = "verdeling") { Kaart(titel = "Verdeling van de voorspellingen") { Verdeling(st.soorten) } }
            item(key = "typisch") { Kaart(titel = "Typische voorspelling") { Typisch(st) } }
            item(key = "voltreffer") {
                Kaart(titel = "Mooiste voltreffer") {
                    val v = st.voltreffer
                    if (v == null) {
                        Uitleg("Nog geen exacte uitslag goed. Komt vast nog!")
                    } else {
                        val s = parseScore(v.m.result) ?: (0 to 0)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Uitleg("Ronde ${v.r} · ${Tijd.datumKort(v.m.date)}")
                                ClubKnop(v.m.home)
                                ClubKnop(v.m.away)
                                Uitleg(if (v.goals >= 4) "Precies goed voorspeld · ${v.goals} doelpunten!" else "Precies goed voorspeld")
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${s.first}–${s.second}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                PuntenPil(v.uitkomst)
                            }
                        }
                    }
                }
            }
            item(key = "alle") {
                Kaart(titel = "Alle rondes") {
                    val rondes = st.rondes.reversed()
                    if (rondes.isEmpty()) Uitleg("Nog geen uitslagen.")
                    rondes.forEachIndexed { i, x ->
                        if (i > 0) HorizontalDivider()
                        TikRij(onClick = { nav.open(Pagina.DeelnemerRonde(p, x.r)) }) {
                            Column {
                                Text("Ronde ${x.r}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                when {
                                    !x.iets -> Uitleg("Nog geen uitslagen")
                                    !x.klaar -> Uitleg("Nog bezig")
                                }
                            }
                            if (x.medaille) Medaille(1)
                            Spacer(Modifier.weight(1f))
                            if (x.iets) {
                                Text("${x.pts}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Uitleg(if (x.pts == 1) "punt" else "punten")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VormTegel(x: DeelnemerRonde, modifier: Modifier, onClick: () -> Unit) {
    val sem = LocalPouleKleuren.current
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = "Ronde ${x.r}: ${x.pts} punten" + if (x.medaille) ", rondewinst" else "" },
        shape = MaterialTheme.shapes.small,
        color = if (x.medaille) sem.exactGoudContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (x.medaille) sem.exactOpGoudContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${x.pts}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("R${x.r}", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun RondeBlok(titel: String, x: DeelnemerRonde, kleur: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(12.dp)) {
            Uitleg(titel)
            Text("${x.pts}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = kleur)
            Uitleg("ronde ${x.r}")
        }
    }
}

@Composable
fun soortKleur(k: Soort): Color {
    val sem = LocalPouleKleuren.current
    return when (k) {
        Soort.EXACT -> sem.exactGoudContainer
        Soort.PLUS -> sem.goedGroenContainer
        Soort.WINNAAR -> sem.goedGroenContainer.copy(alpha = 0.55f)
        Soort.HALF -> MaterialTheme.colorScheme.tertiaryContainer
        Soort.NIETS -> MaterialTheme.colorScheme.surfaceContainerHighest
        Soort.LEEG -> MaterialTheme.colorScheme.outlineVariant
    }
}

/** Ringgrafiek van de soorten voorspellingen; tik op een soort om hem uit te lichten. */
@Composable
private fun Verdeling(soorten: Map<Soort, Int>) {
    val lijst = Soort.entries.filter { (soorten[it] ?: 0) > 0 }
    val totaal = lijst.sumOf { soorten[it] ?: 0 }
    if (totaal == 0) {
        Uitleg("Nog geen uitslagen.")
        return
    }
    var gekozen by remember { mutableStateOf<Soort?>(null) }
    val kleuren = lijst.associateWith { soortKleur(it) }
    val actief = gekozen?.let { soorten[it] ?: 0 } ?: totaal
    val label = gekozen?.let { "${((soorten[it] ?: 0) * 100.0 / totaal).roundToInt()}% · ${it.titel}" } ?: "voorspellingen"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(170.dp)
                .semantics { contentDescription = "Ringgrafiek van $totaal voorspellingen" },
        ) {
            val dik = size.minDimension * 0.18f
            var start = -90f
            for (k in lijst) {
                val n = soorten[k] ?: 0
                val hoek = 360f * n / totaal
                val uit = gekozen == null || gekozen == k
                val inzet = if (uit) 0f else dik * 0.25f
                drawArc(
                    color = kleuren.getValue(k).copy(alpha = if (uit) 1f else 0.4f),
                    startAngle = start + 1f,
                    sweepAngle = (hoek - 2f).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = Offset(dik / 2 + inzet, dik / 2 + inzet),
                    size = Size(size.width - dik - 2 * inzet, size.height - dik - 2 * inzet),
                    style = Stroke(width = dik - inzet),
                )
                start += hoek
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(100.dp)) {
            Text("$actief", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        lijst.forEach { k ->
            val n = soorten[k] ?: 0
            val pct = (n * 100.0 / totaal).roundToInt()
            val isGekozen = gekozen == k
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isGekozen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable(role = Role.Button) { gekozen = if (isGekozen) null else k }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(kleuren.getValue(k)),
                )
                Text(k.titel, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("$n", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text("$pct%", Modifier.width(40.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun Typisch(st: DeelnemerStats) {
    val v = st.vaakst
    if (v == null) {
        Uitleg("Nog geen voorspellingen van begonnen wedstrijden.")
        return
    }
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(v.first.replace("-", "–"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Uitleg("vaakst voorspeld (${v.second}× van ${st.aantal})", Modifier.padding(bottom = 8.dp))
    }
    Row {
        listOf(st.thuis to "thuiswinst", st.gelijk to "gelijkspel", st.uit to "uitwinst").forEach { (n, t) ->
            val pct = if (st.aantal > 0) (n * 100.0 / st.aantal).roundToInt() else 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$pct%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Uitleg(t)
            }
        }
    }
}
