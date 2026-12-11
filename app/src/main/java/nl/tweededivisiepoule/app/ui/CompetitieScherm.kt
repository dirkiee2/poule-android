package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.StandSoort
import nl.tweededivisiepoule.app.model.regelPunten
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

private enum class CompDeel(val label: String) {
    STAND("Stand"),
    TOPSCORERS("Topscorers"),
    EXTRA("Extra"),
}

@Composable
fun CompetitieScherm(
    state: PouleState,
    binnenRuimte: PaddingValues,
) {
    var deel by rememberSaveable { mutableStateOf(CompDeel.STAND) }
    var soort by rememberSaveable { mutableStateOf(StandSoort.TOTAAL) }
    var liveStand by rememberSaveable { mutableStateOf(false) }
    var extraSpeler by rememberSaveable(state.ik) { mutableStateOf(state.ik) }
    val nav = LocalNavigatie.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = binnenRuimte.calculateTopPadding() + 8.dp,
            bottom = binnenRuimte.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "deelKeuze") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CompDeel.entries.forEachIndexed { idx, optie ->
                    SegmentedButton(
                        selected = deel == optie,
                        onClick = { deel = optie },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = CompDeel.entries.size),
                        label = { Text(optie.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }

        when (deel) {
            CompDeel.STAND -> {
                item(key = "filters") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StandSoort.entries.forEach { s ->
                            FilterChip(
                                selected = soort == s,
                                onClick = { soort = s },
                                label = { Text(s.label) },
                            )
                        }
                        if (state.ietsLive()) {
                            Spacer(modifier = Modifier.weight(1f))
                            FilterChip(
                                selected = liveStand,
                                onClick = { liveStand = !liveStand },
                                label = { Text("Live") },
                            )
                        }
                    }
                }

                item(key = "tabel") {
                    val rijen = state.competitieStand(liveMee = liveStand && state.ietsLive(), soort = soort)
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("#", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                                Text("Club", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Text("GS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                                Text("DS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                                Text("Pnt", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.width(36.dp))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            rijen.forEachIndexed { idx, rij ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { nav.open(Pagina.Club(rij.club)) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${rij.pos}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(20.dp),
                                    )
                                    ClubInitiaalRondje(club = rij.club, grootte = 26.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = rij.club,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        VormBolletjes(vorm = rij.vorm)
                                    }
                                    Text(
                                        text = "${rij.gs}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(26.dp),
                                    )
                                    Text(
                                        text = if (rij.saldo > 0) "+${rij.saldo}" else "${rij.saldo}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(34.dp),
                                    )
                                    Text(
                                        text = "${rij.pts}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (rij.live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(32.dp),
                                    )
                                }
                                if (idx < rijen.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
                                }
                            }
                        }
                    }
                }
            }

            CompDeel.TOPSCORERS -> {
                item(key = "topscorers") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Topscorers Tweede Divisie", style = MaterialTheme.typography.titleMedium)
                                if (state.topscorersBijgewerkt.isNotBlank()) {
                                    Text(
                                        text = state.topscorersBijgewerkt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (state.topscorers.isEmpty()) {
                                Text(
                                    text = "Nog geen topscorers beschikbaar.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                state.topscorers.forEachIndexed { idx, t ->
                                    val getipt = state.voorspeldDoor(t.naam)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable { nav.open(Pagina.Voetballer(t.club, t.naam)) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "${t.plek}.",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(24.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(text = t.naam, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = t.club + if (t.assists > 0) " · ${t.assists} assists" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (getipt.isNotEmpty()) {
                                                Text(
                                                    text = "Voorspeld door: ${getipt.joinToString(", ") { state.naam(it) }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${t.goals}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (idx < state.topscorers.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CompDeel.EXTRA -> {
                item(key = "extraSpelers") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.spelers, key = { it }) { p ->
                            FilterChip(
                                selected = extraSpeler == p,
                                onClick = { extraSpeler = p },
                                label = { Text(state.naam(p)) },
                            )
                        }
                    }
                }

                item(key = "extraKaart") {
                    val ex = state.extras[extraSpeler]
                    val vergelijk = state.extraVergelijkVolgorde()
                    val proj = state.extraProjectie(extraSpeler)
                    val sem = LocalPouleKleuren.current

                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "Extra voorspellingen · ${state.naam(extraSpeler)}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = if (state.heeftEindstand) "Definitieve extra punten" else "Stand als het seizoen nu stopt",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPil(
                                    tekst = "+$proj pnt",
                                    achtergrond = MaterialTheme.colorScheme.primaryContainer,
                                    voorgrond = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }

                            if (ex == null || (ex.standing.isEmpty() && ex.topscorer.isBlank())) {
                                Text(
                                    text = "Nog geen extra voorspellingen ingevuld.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                if (ex.topscorer.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Topscorer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(ex.topscorer, style = MaterialTheme.typography.titleSmall)
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                }

                                Spacer(modifier = Modifier.height(2.dp))
                                ex.standing.forEachIndexed { i, club ->
                                    val pt = regelPunten(ex.standing, vergelijk, i)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "${i + 1}.",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(24.dp),
                                        )
                                        Text(
                                            text = club,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (pt != null && pt > 0) {
                                            StatusPil(
                                                tekst = "+$pt",
                                                achtergrond = if (pt >= 10) sem.exactGoudContainer else sem.goedGroenContainer,
                                                voorgrond = if (pt >= 10) sem.exactOpGoudContainer else sem.goedOpGroenContainer,
                                            )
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
}
