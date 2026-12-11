package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.parseScore

/** Voorspellingen van één deelnemer in één ronde (`predRoundModal`), alleen van begonnen wedstrijden. */
@Composable
fun DeelnemerRondePagina(state: PouleState, p: String, r: Int) {
    val nav = LocalNavigatie.current
    val ms = state.wedstrijden(r)
    val zichtbaar = ms.filter { p == state.ik || Tijd.opSlot(it, state.tikMs) }
    val v = state.voorspelling(r, p)
    val totaal = state.rondePunten(r, p, liveMee = true)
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
            item(key = "tegels") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tegel("$totaal", "punten deze ronde", Modifier.weight(1f))
                    val won = state.rondeWinnaars(r).contains(p)
                    Tegel(if (won) "🥇" else "–", if (won) "rondewinnaar" else "geen rondezege", Modifier.weight(1f))
                }
            }
            item(key = "lijst") {
                Kaart {
                    if (zichtbaar.isEmpty()) Uitleg("Nog geen wedstrijden begonnen. Voorspellingen van anderen zie je pas na de aftrap.")
                    zichtbaar.forEachIndexed { i, m ->
                        if (i > 0) HorizontalDivider()
                        val res = parseScore(state.metLive(m).first.result)
                        val pred = parseScore(v?.scores?.get(m.id))
                        val uit = state.punten(r, m, p)
                        TikRij(onClick = { nav.toon(Venster.Verslag(r, m.id)) }) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${m.home} – ${m.away}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Uitleg(
                                    (if (res != null) "Uitslag ${res.first}–${res.second}" else "Nog geen uitslag") +
                                        if (m.isWvdD) " · Wedstrijd van de Dag" else "",
                                )
                                if (m.isWvdD) {
                                    val mk = v?.makers(m)
                                    val namen = listOf(mk?.h.orEmpty(), mk?.a.orEmpty()).filter { it.isNotEmpty() }
                                    if (namen.isNotEmpty()) Uitleg("Doelpuntenmakers: ${namen.joinToString(", ")}")
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    pred?.let { "${it.first}–${it.second}" } ?: "–",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (uit != null) PuntenPil(uit)
                            }
                        }
                    }
                }
            }
        }
    }
}
