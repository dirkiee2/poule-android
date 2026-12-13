package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.ClubRij
import nl.tweededivisiepoule.app.model.StandSoort
import nl.tweededivisiepoule.app.model.Topscorer
import nl.tweededivisiepoule.app.model.eindstandPunten
import nl.tweededivisiepoule.app.model.regelPunten
import nl.tweededivisiepoule.app.model.zelfdeNaam
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Clubs, Topscorers of Extra (`vCompetitieHub` in de webapp, `CompetitieScherm` in de iPhone-app). */
enum class CompDeel(val label: String) {
    CLUBS("Clubs"),
    TOPSCORERS("Topscorers"),
    EXTRA("Extra"),
}

@Composable
fun CompetitieScherm(
    state: PouleState,
    binnenRuimte: PaddingValues,
    startDeel: CompDeel = CompDeel.CLUBS,
) {
    var deel by rememberSaveable { mutableStateOf(startDeel) }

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
        item(key = "deelKeuze") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CompDeel.entries.forEachIndexed { idx, optie ->
                    SegmentedButton(
                        selected = deel == optie,
                        onClick = { deel = optie },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = CompDeel.entries.size),
                        icon = {},
                        label = { Text(optie.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
            CompDeel.CLUBS -> item(key = "clubs") { ClubStand(state) }
            CompDeel.TOPSCORERS -> item(key = "topscorers") { TopscorerLijst(state) }
            CompDeel.EXTRA -> item(key = "extra") { ExtraVoorspellingen(state) }
        }
    }
}

@Composable
private fun Voetregel(tekst: String) {
    Text(
        tekst,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun KolomKop(t: String, breedte: Dp?, align: TextAlign = TextAlign.End, modifier: Modifier = Modifier) {
    Text(
        t,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        textAlign = align,
        modifier = if (breedte != null) modifier.width(breedte) else modifier,
    )
}

// ---------- Clubs ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClubStand(state: PouleState) {
    var soort by rememberSaveable { mutableStateOf(StandSoort.TOTAAL) }
    var live by rememberSaveable { mutableStateOf(true) }
    val ietsLive = state.ietsLive()
    val metLive = ietsLive && live
    val rijen = state.competitieStand(liveMee = metLive, soort = soort)
    val basis = if (metLive) state.competitieStand(liveMee = false, soort = soort).associate { it.club to it.pos } else emptyMap()
    val r = state.laatsteRondeMetUitslag()
    val soortTekst = when (soort) {
        StandSoort.TOTAAL -> "Stand"
        StandSoort.THUIS -> "Thuisstand"
        StandSoort.UIT -> "Uitstand"
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            state.seizoenJaren?.let { Bovenkop("Tweede Divisie $it") }
            Text(
                if (r > 0) "$soortTekst na ronde $r" else soortTekst,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SingleChoiceSegmentedButtonRow {
                StandSoort.entries.forEachIndexed { i, s ->
                    SegmentedButton(
                        selected = soort == s,
                        onClick = { soort = s },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = StandSoort.entries.size),
                        icon = {},
                        label = { Text(s.label, maxLines = 1) },
                    )
                }
            }
            if (ietsLive) LiveKnop(live) { live = !live }
        }
        if (metLive) Voetregel("Inclusief de live standen van de wedstrijden die nu bezig zijn.")
        Kaart {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KolomKop("#", 28.dp, TextAlign.Start)
                    KolomKop("Club", null, TextAlign.Start, Modifier.weight(1f))
                    KolomKop("GS", 24.dp)
                    KolomKop("DS", 34.dp)
                    KolomKop("Ptn", 34.dp)
                    Spacer(Modifier.width(14.dp))
                }
                rijen.forEachIndexed { i, x ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ClubRegel(x, if (metLive) (basis[x.club] ?: x.pos) - x.pos else 0)
                }
            }
        }
        Voetregel(
            "Berekend uit de uitslagen in de poule. Bij gelijke punten gaat de club met minder gespeelde wedstrijden voor, " +
                "daarna telt het doelsaldo en dan het aantal gemaakte doelpunten. Puntenaftrek door de KNVB zit er niet in.",
        )
    }
}

/** Rood met stipje wanneer live aanstaat, zodat live overal dezelfde kleurtaal heeft. */
@Composable
private fun LiveKnop(aan: Boolean, onWissel: () -> Unit) {
    val sem = LocalPouleKleuren.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (aan) sem.liveContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (aan) Modifier.border(1.dp, sem.liveRood.copy(alpha = 0.35f), CircleShape) else Modifier)
            .clickable(onClick = onWissel)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .background(if (aan) sem.liveRood else MaterialTheme.colorScheme.outline, CircleShape),
        )
        Text(
            "Live",
            style = MaterialTheme.typography.labelLarge,
            color = if (aan) sem.liveOpContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ClubRegel(rij: ClubRij, verschil: Int) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val eerste = rij.pos == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (eerste) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { nav.open(Pagina.Club(rij.club)) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(40.dp)
                .padding(vertical = 2.dp)
                .background(if (rij.live) sem.liveRood.copy(alpha = 0.75f) else Color.Transparent, RoundedCornerShape(2.dp)),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 3.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "${rij.pos}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (eerste) sem.exactOpGoudContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(28.dp),
            )
            ClubEmbleem(club = rij.club, grootte = 24.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        rij.club,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (eerste) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (rij.live) LivePil()
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VormBolletjes(vorm = rij.vorm)
                    if (verschil != 0) VerschilLabel(verschil, true, Modifier)
                }
            }
            Text("${rij.gs}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
            Text(
                if (rij.saldo > 0) "+${rij.saldo}" else "${rij.saldo}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
            Text(
                "${rij.pts}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** Klein rood "LIVE"-label achter een club die nu speelt. */
@Composable
private fun LivePil() {
    val sem = LocalPouleKleuren.current
    Text(
        "LIVE",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = sem.liveOpContainer,
        modifier = Modifier
            .background(sem.liveContainer, CircleShape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

// ---------- Topscorers ----------

private fun norm(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim()

@Composable
private fun TopscorerLijst(state: PouleState) {
    val lijst = state.topscorers
    if (lijst.isEmpty()) {
        Kaart(titel = "Topscorers") {
            Text(
                "De lijst is er nog niet. Hij wordt elke ochtend bijgewerkt vanaf VI.nl.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    var zoek by rememberSaveable { mutableStateOf("") }
    var club by rememberSaveable { mutableStateOf("") }
    var alles by rememberSaveable { mutableStateOf(false) }
    val q = norm(zoek)
    val gefilterd = lijst.filter { (club.isEmpty() || it.club == club) && (q.isEmpty() || norm(it.naam).contains(q)) }
    val beperkt = !alles && club.isEmpty() && zoek.isEmpty() && gefilterd.size > 10
    val rijen = if (beperkt) gefilterd.take(10) else gefilterd
    val collator = remember { Collator.getInstance(Locale.forLanguageTag("nl-NL")) }
    val clubs = remember(lijst) { lijst.map { it.club }.distinct().sortedWith(collator) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var open by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(club.ifEmpty { "Alle clubs" }, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.sizeIn(maxWidth = 120.dp))
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(text = { Text("Alle clubs") }, onClick = { club = ""; open = false })
                    clubs.forEach { c ->
                        DropdownMenuItem(text = { Text(c) }, onClick = { club = c; open = false })
                    }
                }
            }
            OutlinedTextField(
                value = zoek,
                onValueChange = { zoek = it },
                placeholder = { Text("Zoek speler") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (zoek.isNotEmpty()) {
                    { IconButton(onClick = { zoek = "" }) { Icon(Icons.Rounded.Clear, contentDescription = "Wis") } }
                } else {
                    null
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f),
            )
        }
        Kaart {
            Column {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KolomKop("#", 30.dp, TextAlign.Start)
                    KolomKop("Speler", null, TextAlign.Start, Modifier.weight(1f))
                    KolomKop("Goals", 44.dp)
                    KolomKop("Assists", 50.dp)
                    Spacer(Modifier.width(14.dp))
                }
                if (rijen.isEmpty()) {
                    Text(
                        "Geen spelers gevonden.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(6.dp),
                    )
                }
                rijen.forEachIndexed { i, x ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    TopRegel(state, x, state.voorspeldDoor(x.naam))
                }
            }
            if (beperkt) {
                OutlinedButton(onClick = { alles = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Toon meer (${gefilterd.size - 10})")
                }
            } else if (alles && club.isEmpty() && zoek.isEmpty() && gefilterd.size > 10) {
                OutlinedButton(onClick = { alles = false }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Toon alleen top 10")
                }
            }
        }
        Voetregel(
            buildString {
                append("${lijst.size} spelers met minstens één goal of assist. Gesorteerd op goals, bij gelijk aantal op assists.")
                if (state.topscorersBijgewerkt.isNotBlank()) append(" Bijgewerkt ${state.topscorersBijgewerkt}.")
                append(" Bron: VI.nl.")
            },
        )
    }
}

@Composable
private fun TopRegel(state: PouleState, rij: Topscorer, door: List<String>) {
    val nav = LocalNavigatie.current
    val mijn = state.ik in door
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (mijn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { nav.open(Pagina.Voetballer(rij.club, rij.naam)) }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PlekGetal(rij.plek, Modifier.width(30.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rij.naam, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ClubEmbleem(club = rij.club, grootte = 16.dp)
                Text(rij.club, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (door.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                    Text(
                        door.joinToString(", ") { if (it == state.ik) "jou" else state.naam(it) },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        Text("${rij.goals}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
        Text(
            "${rij.assists}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(50.dp),
        )
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(14.dp),
        )
    }
}

// ---------- Extra voorspellingen ----------

private fun PouleState.heeftExtraIngevuld(p: String): Boolean {
    val e = extras[p] ?: return false
    return e.standing.any { it.isNotBlank() } || e.topscorer.isNotBlank()
}

@Composable
private fun ExtraVoorspellingen(state: PouleState) {
    var gekozen by rememberSaveable { mutableStateOf<String?>(null) }
    val sel = gekozen ?: if (state.ik in state.spelers) state.ik else state.spelers.firstOrNull().orEmpty()
    val definitief = state.heeftEindstand
    val volgorde = state.extraVergelijkVolgorde()
    val uitleg = if (definitief) {
        "De werkelijke eindstand en topscorer zijn ingevoerd. Dit zijn de definitieve extra punten."
    } else {
        val basis = "Topscorer en eindstand, ingevuld voor de start van het seizoen."
        if (volgorde.isNotEmpty()) {
            "$basis Hieronder zie je wat het zou opleveren als het seizoen nu was afgelopen (stand na ronde ${state.laatsteRondeMetUitslag()})."
        } else {
            "$basis Zodra er uitslagen zijn, zie je hier wat het zou opleveren."
        }
    }
    val spelerVolgorde = if (state.ik in state.spelers) listOf(state.ik) + state.spelers.filter { it != state.ik } else state.spelers

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Extra voorspellingen", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(spelerVolgorde, key = { it }) { p ->
                FilterChip(
                    selected = p == sel,
                    onClick = { gekozen = p },
                    label = { Text(if (p == state.ik) "Jij" else state.naam(p)) },
                    leadingIcon = {
                        SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 20.dp, isIk = p == state.ik)
                    },
                )
            }
        }
        ExtraTopscorer(state, sel, definitief)
        ExtraEindstand(state, sel, volgorde, definitief)
        if (volgorde.isNotEmpty() || state.topscorers.isNotEmpty()) {
            ExtraOverzicht(state, sel, definitief) { gekozen = it }
        }
    }
}

/** Gekleurd blokje met de punten (`ex-pts` in de webapp). */
@Composable
private fun ExtraPunten(punten: Int, onder: String, goud: Boolean) {
    val sem = LocalPouleKleuren.current
    val (achter, voor) = when {
        punten <= 0 -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        goud -> sem.exactGoudContainer to sem.exactOpGoudContainer
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
    Column(
        modifier = Modifier
            .sizeIn(minWidth = 58.dp, minHeight = 58.dp)
            .background(achter, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("$punten", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = voor)
        Text(onder.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = voor)
    }
}

@Composable
private fun ExtraTopscorer(state: PouleState, p: String, definitief: Boolean) {
    val t = state.extras[p]?.topscorer.orEmpty()
    val lijst = state.topscorers
    val gevonden = lijst.firstOrNull { (t.isNotBlank() && zelfdeNaam(it.naam, t)) || p in state.voorspeldDoor(it.naam) }
    val echt = state.finale?.topscorer.orEmpty()
    val raak = if (definitief) {
        echt.isNotBlank() && zelfdeNaam(t, echt)
    } else {
        val maxG = lijst.maxOfOrNull { it.goals } ?: 0
        gevonden != null && maxG > 0 && gevonden.goals == maxG
    }
    val sub = when {
        definitief -> if (echt.isBlank()) "" else "Werkelijk: $echt"
        gevonden != null -> (if (gevonden.goals == 1) "1 goal" else "${gevonden.goals} goals") + " · ${gevonden.plek}e in de topscorerslijst"
        t.isNotBlank() && lijst.isNotEmpty() -> "Staat nog niet in de topscorerslijst"
        else -> ""
    }
    Kaart {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Bovenkop("Topscorer")
                Text(
                    t.ifBlank { "Nog niet ingevuld" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (t.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (definitief || lijst.isNotEmpty()) {
                ExtraPunten(if (raak) 30 else 0, if (definitief) "punten" else "nu", goud = raak)
            }
        }
    }
}

@Composable
private fun ExtraEindstand(state: PouleState, p: String, volgorde: List<String>, definitief: Boolean) {
    val voorspeld = state.extras[p]?.standing.orEmpty()
    val vergelijk = volgorde.isNotEmpty()
    val totaal = eindstandPunten(voorspeld, volgorde)
    val ik = p == state.ik
    val regels = buildString {
        if (vergelijk) append(if (definitief) "Vergeleken met de werkelijke eindstand. " else "Vergeleken met de stand van nu. ")
        append("Kampioen 30, juiste plek 10, één ernaast 6, twee ernaast 2")
    }
    Kaart {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    if (ik) "Eindstand van jou" else "Eindstand van ${state.naam(p)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(regels, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (vergelijk) ExtraPunten(totaal, if (definitief) "punten" else "nu", goud = false)
        }
        if (voorspeld.any { it.isNotBlank() }) {
            Column {
                Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KolomKop("#", 32.dp, TextAlign.Start)
                    KolomKop("Voorspelling", null, TextAlign.Start, Modifier.weight(1f))
                    if (vergelijk) {
                        KolomKop(if (definitief) "Werkelijk" else "Nu", 62.dp)
                        KolomKop("Pnt", 34.dp)
                    }
                }
                repeat(maxOf(18, voorspeld.size)) { i ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    EindstandRegel(i, voorspeld, volgorde)
                }
            }
        } else {
            Text(
                if (ik) "Je hebt nog geen eindstand ingevuld." else "${state.naam(p)} heeft nog geen eindstand ingevuld.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EindstandRegel(i: Int, voorspeld: List<String>, volgorde: List<String>) {
    val sem = LocalPouleKleuren.current
    val club = voorspeld.getOrNull(i).orEmpty()
    val q = if (club.isBlank()) -1 else volgorde.indexOf(club)
    val pts = regelPunten(voorspeld, volgorde, i)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("${i + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp))
        Box(Modifier.weight(1f)) {
            if (club.isBlank()) {
                Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                ClubKnop(club)
            }
        }
        if (volgorde.isNotEmpty()) {
            Row(
                modifier = Modifier.width(62.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (q >= 0) {
                    val d = q - i
                    Text("${q + 1}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    when {
                        d == 0 -> Text("✓", style = MaterialTheme.typography.bodyMedium, color = sem.goedOpGroenContainer)
                        d < 0 -> Text("▲${-d}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> Text("▼$d", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(Modifier.width(34.dp), contentAlignment = Alignment.CenterEnd) {
                if (pts != null) PuntenChip(pts)
            }
        }
    }
}

@Composable
private fun PuntenChip(pts: Int) {
    val sem = LocalPouleKleuren.current
    val (achter, voor) = when {
        pts >= 10 -> sem.exactGoudContainer to sem.exactOpGoudContainer
        pts >= 6 -> sem.goedGroenContainer to sem.goedOpGroenContainer
        pts >= 2 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        "$pts",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = voor,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .sizeIn(minWidth = 26.dp)
            .background(achter, CircleShape)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun ExtraOverzicht(state: PouleState, gekozen: String, definitief: Boolean, kies: (String) -> Unit) {
    val ruw = state.spelers.map { it to state.extraProjectie(it) }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { state.spelers.indexOf(it.first) })
    var rang = 0
    val rijen = ruw.mapIndexed { i, x ->
        if (i == 0 || x.second != ruw[i - 1].second) rang = i + 1
        Triple(x.first, x.second, rang)
    }
    Kaart(titel = if (definitief) "Extra punten" else "Als het seizoen nu was afgelopen", onderTitel = "Eindstand en topscorer samen.") {
        Column {
            rijen.forEach { (p, pts, rank) ->
                val ingevuld = state.heeftExtraIngevuld(p)
                val ik = p == state.ik
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(if (p == gekozen) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { kies(p) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        if (ingevuld) "$rank" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(26.dp),
                    )
                    SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 26.dp, isIk = ik)
                    Text(
                        if (ik) "Jij" else state.naam(p),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (ik) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (ingevuld) {
                        Text("$pts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    } else {
                        Text("niet ingevuld", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .size(14.dp)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}
