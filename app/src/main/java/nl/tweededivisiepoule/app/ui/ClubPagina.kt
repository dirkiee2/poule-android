package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsSoccer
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.clubWedstrijden
import nl.tweededivisiepoule.app.data.spelerSeizoen
import nl.tweededivisiepoule.app.data.volgAlleVerslagen
import nl.tweededivisiepoule.app.model.StandSoort
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

private enum class ClubDeel(val label: String) {
    OVERZICHT("Overzicht"),
    UITSLAGEN("Uitslagen"),
    PROGRAMMA("Programma"),
    SELECTIE("Selectie"),
}

/** Clubpagina (`clubModal`): plek, vorm, uitslagen, programma, topscorers, nieuws en selectie. */
@Composable
fun ClubPagina(state: PouleState, club: String) {
    val nav = LocalNavigatie.current
    var deel by rememberSaveable(club) { mutableStateOf(ClubDeel.OVERZICHT) }
    LaunchedEffect(club) {
        state.volgAlleVerslagen()
    }
    val rij = state.competitieStand(liveMee = false, soort = StandSoort.TOTAAL).firstOrNull { it.club == club }
    val alle = state.clubWedstrijden(club)
    val gespeeld = alle.filter { parseScore(it.second.result) != null }
    val komend = alle.filter { parseScore(it.second.result) == null }

    PaginaSchil(titel = club) { binnen ->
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (rij != null) Bovenkop("Tweede Divisie · ${rij.pos}e plaats")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ClubEmbleem(club = club, grootte = 44.dp)
                        Text(club, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    if (rij != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Tegel("${rij.pos}e", "positie", Modifier.weight(1f))
                            Tegel("${rij.pts}", "punten", Modifier.weight(1f))
                            Tegel(if (rij.saldo > 0) "+${rij.saldo}" else "${rij.saldo}", "doelsaldo", Modifier.weight(1f))
                        }
                    }
                }
            }
            item(key = "keuze") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ClubDeel.entries.forEachIndexed { i, d ->
                        SegmentedButton(
                            selected = deel == d,
                            onClick = { deel = d },
                            shape = SegmentedButtonDefaults.itemShape(i, ClubDeel.entries.size),
                            icon = {},
                            label = { Text(d.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
            when (deel) {
                ClubDeel.OVERZICHT -> {
                    item(key = "vorm") {
                        Kaart(titel = "Vorm") {
                            val vorm = gespeeld.takeLast(5)
                            if (vorm.isEmpty()) {
                                Uitleg("Nog geen uitslagen.")
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    vorm.forEach { (r, m) ->
                                        val sc = parseScore(m.result) ?: (0 to 0)
                                        val thuis = m.home == club
                                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            UitkomstLetter(
                                                voor = if (thuis) sc.first else sc.second,
                                                tegen = if (thuis) sc.second else sc.first,
                                                groot = true,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            Uitleg("R$r")
                                        }
                                    }
                                }
                            }
                            if (rij != null) {
                                Uitleg(
                                    "${rij.gs} gespeeld · ${rij.w} gewonnen · ${rij.g} gelijk · ${rij.v} verloren · " +
                                        "${rij.dv} voor, ${rij.dt} tegen",
                                )
                            }
                        }
                    }
                    item(key = "laatste") {
                        Kaart(titel = "Laatste uitslagen") {
                            if (gespeeld.isEmpty()) Uitleg("Nog geen uitslagen.")
                            gespeeld.reversed().take(3).forEachIndexed { i, (r, m) ->
                                if (i > 0) HorizontalDivider()
                                UitslagRegel(club, r, m)
                            }
                            if (gespeeld.size > 3) TextButton(onClick = { deel = ClubDeel.UITSLAGEN }) { Text("Alle uitslagen") }
                        }
                    }
                    item(key = "komend") {
                        Kaart(titel = "Komende wedstrijden") {
                            if (komend.isEmpty()) Uitleg("Geen wedstrijden meer.")
                            komend.take(3).forEachIndexed { i, (r, m) ->
                                if (i > 0) HorizontalDivider()
                                ProgrammaRegel(club, r, m)
                            }
                            if (komend.size > 3) TextButton(onClick = { deel = ClubDeel.PROGRAMMA }) { Text("Heel het programma") }
                        }
                    }
                    val tops = state.topscorers.filter { it.club == club }.take(3)
                    if (tops.isNotEmpty()) {
                        item(key = "tops") {
                            Kaart(titel = "Topscorers") {
                                tops.forEachIndexed { i, t ->
                                    if (i > 0) HorizontalDivider()
                                    TikRij(onClick = { nav.open(Pagina.Voetballer(club, t.naam)) }) {
                                        Column(Modifier.weight(1f)) {
                                            Text(t.naam, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                            if (t.assists > 0) Uitleg("${t.assists} ${if (t.assists == 1) "assist" else "assists"}")
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("${t.goals}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            Uitleg(if (t.goals == 1) "doelpunt" else "doelpunten")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item(key = "nieuws") { ClubNieuwsKaart(state, club) }
                }
                ClubDeel.UITSLAGEN -> item(key = "uitslagen") {
                    Kaart {
                        if (gespeeld.isEmpty()) Uitleg("Nog geen uitslagen.")
                        gespeeld.reversed().forEachIndexed { i, (r, m) ->
                            if (i > 0) HorizontalDivider()
                            UitslagRegel(club, r, m)
                        }
                    }
                }
                ClubDeel.PROGRAMMA -> item(key = "programma") {
                    Kaart {
                        if (komend.isEmpty()) Uitleg("Geen wedstrijden meer in het programma.")
                        komend.forEachIndexed { i, (r, m) ->
                            if (i > 0) HorizontalDivider()
                            ProgrammaRegel(club, r, m)
                        }
                    }
                }
                ClubDeel.SELECTIE -> {
                    val groepen = state.selectie(club)
                    if (groepen.isEmpty()) {
                        item(key = "geenSelectie") { Uitleg("Nog geen selectie ingeladen voor deze club.") }
                    } else {
                        groepen.forEach { g ->
                            item(key = "groep-${g.groep}") {
                                Kaart(titel = g.groep) {
                                    g.namen.forEachIndexed { i, n ->
                                        if (i > 0) HorizontalDivider()
                                        val t = state.spelerSeizoen(club, n)
                                        TikRij(onClick = { nav.open(Pagina.Voetballer(club, n)) }) {
                                            Text(
                                                n,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (t.goals > 0) {
                                                MiniChip {
                                                    Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(14.dp))
                                                    Text("${t.goals}")
                                                }
                                            }
                                            if (t.assists > 0) MiniChip { Text("A ${t.assists}") }
                                            if (t.geel > 0) MiniChip { KaartjeVorm(rood = false, klein = true); Text("${t.geel}") }
                                            if (t.rood > 0) MiniChip { KaartjeVorm(rood = true, klein = true); Text("${t.rood}") }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "bron") { Uitleg("Selectie volgens VI.nl.") }
                    }
                }
            }
        }
    }
}

@Composable
private fun UitslagRegel(club: String, r: Int, m: Wedstrijd) {
    val nav = LocalNavigatie.current
    val s = parseScore(m.result) ?: (0 to 0)
    val thuis = m.home == club
    TikRij(onClick = { nav.toon(Venster.Verslag(r, m.id)) }) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Uitleg("Ronde $r · ${Tijd.datumKort(m.date)} · ${if (thuis) "thuis" else "uit"}")
            ClubKnop(m.home, vet = thuis, knop = !thuis)
            ClubKnop(m.away, vet = !thuis, knop = thuis)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${s.first}–${s.second}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            UitkomstLetter(voor = if (thuis) s.first else s.second, tegen = if (thuis) s.second else s.first)
        }
    }
}

@Composable
private fun ProgrammaRegel(club: String, r: Int, m: Wedstrijd) {
    val thuis = m.home == club
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Uitleg("Ronde $r · ${if (thuis) "thuis" else "uit"}")
            ClubKnop(m.home, vet = thuis, knop = !thuis)
            ClubKnop(m.away, vet = !thuis, knop = thuis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Tijd.datumKort(m.date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Uitleg(Tijd.klok(Tijd.aftrap(m)))
        }
    }
}
