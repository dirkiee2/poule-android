package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Voorspelling
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

/**
 * De voorspellingen van één deelnemer in één ronde naast de uitslagen (`predRoundModal`,
 * `DeelnemerRondeScherm` in de iPhone-app). Alleen begonnen wedstrijden; de rest blijft geheim tot de aftrap.
 */
@Composable
fun DeelnemerRondePagina(state: PouleState, p: String, r: Int) {
    val nav = LocalNavigatie.current
    val ms = state.wedstrijden(r)
    val getoond = ms.filter { Tijd.opSlot(it, state.tikMs) }
    val verborgen = ms.size - getoond.size
    val pts = state.rondePunten(r, p, liveMee = false)
    PaginaSchil(titel = "${state.naam(p)} · ronde $r") { binnen ->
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "$pts ${if (pts == 1) "punt" else "punten"}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (p in state.rondeWinnaars(r)) {
                        Medaille(1)
                        Uitleg("rondewinst")
                    }
                }
            }
            item(key = "lijst") {
                Kaart {
                    if (getoond.isEmpty()) Uitleg("Nog geen begonnen wedstrijden.")
                    val v = state.voorspelling(r, p)
                    getoond.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider()
                        TikRij(onClick = { nav.toon(Venster.Verslag(r, m.id)) }) {
                            VoorspellingRegel(state, r, p, m, v)
                        }
                    }
                }
            }
            if (verborgen > 0) {
                item(key = "geheim") {
                    Uitleg(
                        if (verborgen == 1) {
                            "1 wedstrijd is nog niet begonnen; die voorspelling blijft geheim tot de aftrap."
                        } else {
                            "$verborgen wedstrijden zijn nog niet begonnen; die voorspellingen blijven geheim tot de aftrap."
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.VoorspellingRegel(state: PouleState, r: Int, p: String, m: Wedstrijd, v: Voorspelling?) {
    val c = state.punten(r, m, p, liveMee = false)
    val res = parseScore(m.result)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val kop = Tijd.datumKort(m.date) + " · " + Tijd.klok(Tijd.aftrap(m))
        Uitleg(if (m.isWvdD) "$kop · Wedstrijd van de Dag" else kop)
        ClubKnop(m.home, grootte = 18.dp)
        ClubKnop(m.away, grootte = 18.dp)
        Uitleg(onderTekst(m, v, c))
    }
    Text(
        res?.let { "${it.first}–${it.second}" } ?: "–",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
    PuntenBol(c)
}

private fun onderTekst(m: Wedstrijd, v: Voorspelling?, c: PouleKern.Uitkomst?): String = buildString {
    val ps = parseScore(v?.scores?.get(m.id))
    append("Voorspeld ")
    append(ps?.let { "${it.first}-${it.second}" } ?: "–")
    if (m.isWvdD && v != null) {
        val k = v.makers(m)
        if (k.h.isNotEmpty() || k.a.isNotEmpty()) append(" · ${k.h.ifEmpty { "–" }} / ${k.a.ifEmpty { "–" }}")
    }
    if (c != null) {
        append(" · ${c.cat}")
        val bonus = c.pts - c.base
        if (bonus > 0) append(" +$bonus")
    } else if (parseScore(m.result) == null) {
        append(" · nog geen uitslag")
    }
}
