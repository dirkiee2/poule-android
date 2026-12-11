package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.standVan
import nl.tweededivisiepoule.app.data.zoek
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/**
 * Zoeken (Material 3 `SearchBar`): bij een leeg veld snelle keuzes, deelnemers en topscorers;
 * zodra je typt directe treffers op deelnemers (ook bijnaam), clubs, voetballers en wedstrijden.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoekScherm(
    state: PouleState,
    tekst: String,
    onTekst: (String) -> Unit,
    onSluit: () -> Unit,
) {
    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                query = tekst,
                onQueryChange = onTekst,
                onSearch = {},
                expanded = true,
                onExpandedChange = { open -> if (!open) onSluit() },
                placeholder = { Text("Zoek deelnemer, club, voetballer of ronde") },
                leadingIcon = {
                    IconButton(onClick = onSluit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Terug")
                    }
                },
                trailingIcon = {
                    if (tekst.isNotEmpty()) {
                        IconButton(onClick = { onTekst("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Wissen")
                        }
                    }
                },
            )
        },
        expanded = true,
        onExpandedChange = { open -> if (!open) onSluit() },
        modifier = Modifier.fillMaxWidth(),
    ) {
        val schoon = tekst.trim()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (schoon.isEmpty()) {
                item(key = "chips") { SnelleKeuzes(state) }
                item(key = "deelnemers") {
                    Kaart(titel = "Deelnemers") {
                        val rijen = state.stand(tot = state.laatsteAfgeslotenRonde(), metExtras = true)
                        val namen = if (rijen.isNotEmpty()) rijen.map { it.p } else state.spelers
                        namen.forEach { p -> DeelnemerRij(state, p) }
                    }
                }
                if (state.topscorers.isNotEmpty()) {
                    item(key = "topscorers") {
                        Kaart(titel = "Topscorers") {
                            state.topscorers.take(5).forEach { t ->
                                VoetballerRij(t.club, t.naam, rechts = "${t.goals}")
                            }
                        }
                    }
                }
            } else {
                val uit = state.zoek(schoon)
                if (uit.isLeeg) {
                    item(key = "niets") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.SearchOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Niets gevonden voor “$schoon”", style = MaterialTheme.typography.titleMedium)
                            Uitleg("Probeer een andere spelling, of zoek op een rondenummer zoals “ronde 9”.")
                        }
                    }
                }
                if (uit.deelnemers.isNotEmpty()) {
                    item(key = "d") { Kaart(titel = "Deelnemers") { uit.deelnemers.forEach { DeelnemerRij(state, it) } } }
                }
                if (uit.clubs.isNotEmpty()) {
                    item(key = "c") {
                        val nav = LocalNavigatie.current
                        Kaart(titel = "Clubs") {
                            uit.clubs.forEach { c ->
                                TikRij(onClick = { nav.open(Pagina.Club(c)) }) {
                                    ClubInitiaalRondje(c, grootte = 28.dp)
                                    Text(c, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
                if (uit.voetballers.isNotEmpty()) {
                    item(key = "v") {
                        Kaart(titel = "Voetballers") { uit.voetballers.forEach { (c, n) -> VoetballerRij(c, n) } }
                    }
                }
                if (uit.wedstrijden.isNotEmpty()) {
                    item(key = "w") {
                        val nav = LocalNavigatie.current
                        val sem = LocalPouleKleuren.current
                        Kaart(titel = "Wedstrijden") {
                            uit.wedstrijden.forEach { (r, m) ->
                                TikRij(onClick = { nav.ronde(r) }) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${m.home} – ${m.away}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Uitleg("Ronde $r · ${Tijd.datumKort(m.date)}")
                                    }
                                    val u = parseScore(m.result)
                                    val l = state.live(m)
                                    when {
                                        u != null -> Text("${u.first}–${u.second}", fontWeight = FontWeight.Bold)
                                        l != null -> Text(l.score.replace("-", "–"), fontWeight = FontWeight.Bold, color = sem.liveRood)
                                        else -> Uitleg(m.time.ifEmpty { Tijd.STANDAARD_AFTRAP })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnelleKeuzes(state: PouleState) {
    val nav = LocalNavigatie.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val live = state.liveWedstrijden().firstOrNull()
        if (live != null) item { AssistChip(onClick = { nav.ronde(live.first) }, label = { Text("Nu live") }) }
        if (state.openTeVullenAantal() > 0) {
            val r = state.openRonde()
            item { AssistChip(onClick = { nav.ronde(r) }, label = { Text("Ronde $r invullen") }) }
        }
        val fav = state.mijnProfiel.fav
        if (fav.isNotEmpty()) item { AssistChip(onClick = { nav.open(Pagina.Club(fav)) }, label = { Text(fav) }) }
        item { AssistChip(onClick = { nav.tab(HoofdTab.STAND) }, label = { Text("Klassement") }) }
        item { AssistChip(onClick = { nav.tab(HoofdTab.COMPETITIE) }, label = { Text("Competitie") }) }
    }
}

@Composable
private fun DeelnemerRij(state: PouleState, p: String) {
    val nav = LocalNavigatie.current
    val rij = state.standVan(p)
    TikRij(onClick = { nav.open(Pagina.Deelnemer(p)) }) {
        SpelerAvatar(state.naam(p), state.foto(p), grootte = 32.dp, isIk = p == state.ik)
        Column(Modifier.weight(1f)) {
            Text(
                if (p == state.ik) "${state.naam(p)} (jij)" else state.naam(p),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.naam(p) != p) Uitleg(p)
        }
        if (rij != null) Uitleg("${rij.rank}e · ${rij.pts} pnt")
    }
}

@Composable
private fun VoetballerRij(club: String, naam: String, rechts: String? = null) {
    val nav = LocalNavigatie.current
    TikRij(onClick = { nav.open(Pagina.Voetballer(club, naam)) }) {
        Column(Modifier.weight(1f)) {
            Text(naam, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Uitleg(club)
        }
        if (rechts != null) Text(rechts, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}
