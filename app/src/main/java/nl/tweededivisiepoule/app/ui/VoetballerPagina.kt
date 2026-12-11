package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SpelerSeizoenRij
import nl.tweededivisiepoule.app.data.spelerPositie
import nl.tweededivisiepoule.app.data.spelerSeizoen
import nl.tweededivisiepoule.app.data.volgAlleVerslagen
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.zelfdeNaam
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/** Pagina van een voetballer (`squadPlayerModal`): positie, seizoen en per wedstrijd wat hij deed. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun VoetballerPagina(state: PouleState, club: String, naam: String) {
    val nav = LocalNavigatie.current
    LaunchedEffect(club, naam) { state.volgAlleVerslagen() }
    val seizoen = state.spelerSeizoen(club, naam)
    val pos = state.spelerPositie(club, naam)
    val keeper = pos.lowercase().startsWith("keeper")
    val top = state.topscorers.firstOrNull { zelfdeNaam(it.naam, naam) }
    val goals = maxOf(seizoen.goals, top?.goals ?: 0)
    val assists = maxOf(seizoen.assists, top?.assists ?: 0)
    val nr = seizoen.rijen.reversed().firstOrNull { !it.st?.nr.isNullOrEmpty() }?.st?.nr.orEmpty()
    val tips = state.voorspeldDoor(naam)

    PaginaSchil(titel = naam) { binnen ->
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
                    Bovenkop(pos.ifEmpty { "Speler" } + if (nr.isEmpty()) "" else " · rugnummer $nr")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClubKnop(club)
                        if (top != null) Uitleg("· ${top.plek}e in de topscorerslijst")
                    }
                    if (tips.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Uitleg("Als topscorer voorspeld door", Modifier.align(Alignment.CenterVertically))
                            tips.forEach { p ->
                                AssistChip(onClick = { nav.open(Pagina.Deelnemer(p)) }, label = { Text(state.naam(p)) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (keeper) {
                            Tegel("${seizoen.deNul}", "de nul gehouden", Modifier.weight(1f))
                        } else {
                            Tegel("$goals / $assists", "doelpunten / assists", Modifier.weight(1f))
                        }
                        Tegel(
                            "${seizoen.gespeeld}",
                            (if (seizoen.gespeeld == 1) "wedstrijd" else "wedstrijden") +
                                if (seizoen.opstellingen > 0) " · ${seizoen.basis}× basis" else "",
                            Modifier.weight(1f),
                        )
                        Tegel("${seizoen.geel} / ${seizoen.rood}", "geel / rood", Modifier.weight(1f))
                    }
                }
            }
            val rijen = seizoen.rijen.reversed()
            if (rijen.isEmpty()) {
                item(key = "leeg") { Uitleg("Nog geen uitslagen.") }
            } else {
                item(key = "rijen") {
                    Kaart {
                        rijen.forEachIndexed { i, x ->
                            if (i > 0) HorizontalDivider()
                            SpelerWedstrijdRegel(club, x, keeper)
                        }
                    }
                }
            }
            if (top != null && top.goals > seizoen.goals) {
                val n = top.goals - seizoen.goals
                item(key = "onbekend") {
                    Uitleg("Van ${if (n == 1) "1 doelpunt" else "$n doelpunten"} is de wedstrijd niet bekend (geen wedstrijdverslag).")
                }
            }
            item(key = "bron") {
                Uitleg(
                    "Uit de opstellingen en wedstrijdverslagen van VI.nl (of Flashscore als VI.nl er geen heeft)." +
                        if (seizoen.bekend > seizoen.opstellingen) {
                            " Bij wedstrijden zonder opstelling tellen minuten alleen als de speler scoorde, een assist of kaart kreeg of gewisseld werd."
                        } else {
                            ""
                        },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SpelerWedstrijdRegel(club: String, x: SpelerSeizoenRij, keeper: Boolean) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val s = parseScore(x.m.result) ?: (0 to 0)
    val thuis = x.m.home == club
    TikRij(onClick = { nav.toon(Venster.Verslag(x.r, x.m.id)) }) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Uitleg("Ronde ${x.r} · ${Tijd.datumKort(x.m.date)}")
            ClubKnop(x.m.home, vet = thuis, knop = !thuis)
            ClubKnop(x.m.away, vet = !thuis, knop = thuis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val st = x.st
                if (st == null) {
                    MiniChip { Text("geen verslag") }
                } else if (!st.gespeeld) {
                    MiniChip { Text(if (st.opstelling) (if (st.bank) "bank" else "niet gespeeld") else "–") }
                } else {
                    MiniChip { Text("${st.minuten}'") }
                    if (st.erin != null) MiniChip { Text("▲ ${st.erin}'", color = sem.goedOpGroenContainer) }
                    if (st.eruit != null) MiniChip { Text("▼ ${st.eruit}'", color = sem.liveRood) }
                    if (st.goals > 0) {
                        MiniChip {
                            Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(14.dp))
                            if (st.goals > 1) Text("${st.goals}")
                        }
                    }
                    if (st.assists > 0) MiniChip { Text("A" + if (st.assists > 1) "${st.assists}" else "") }
                    if (st.geel > 0) MiniChip { KaartjeVorm(rood = false, klein = true) }
                    if (st.rood > 0) MiniChip { KaartjeVorm(rood = true, klein = true) }
                    if (keeper && st.deNul) MiniChip { Text("de nul") }
                }
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${s.first}–${s.second}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            UitkomstLetter(voor = if (thuis) s.first else s.second, tegen = if (thuis) s.second else s.first)
        }
    }
}
