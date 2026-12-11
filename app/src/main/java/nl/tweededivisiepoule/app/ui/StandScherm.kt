package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

@Composable
fun StandScherm(
    state: PouleState,
    binnenRuimte: PaddingValues,
) {
    val ietsLive = state.ietsLive()
    val nav = LocalNavigatie.current
    var deel by rememberSaveable { mutableStateOf(0) }
    var liveStand by rememberSaveable { mutableStateOf(ietsLive) }
    val gespeeldeRondes = state.rondeNummers.filter { state.rondeHeeftUitslag(it) || (liveStand && state.rondeHeeftLive(it)) }
    val maxRonde = gespeeldeRondes.lastOrNull() ?: (state.rondeNummers.lastOrNull() ?: 0)
    var gekozenTot by rememberSaveable(maxRonde) { mutableStateOf(maxRonde) }
    val effectiefTot = gekozenTot.coerceAtMost(maxRonde)
    val effectiefLive = liveStand && ietsLive && effectiefTot == maxRonde

    val rijen = state.stand(tot = effectiefTot, metExtras = effectiefTot == maxRonde, liveMee = effectiefLive)
    val koploperPts = rijen.firstOrNull()?.pts ?: 0
    val watAls = if (!effectiefLive && effectiefTot == maxRonde) state.watAlsStand() else emptyList()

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
        // Klassement, Statistieken of Weetjes (`S.standView`)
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
        if (deel == 1) {
            item(key = "statistieken") { StatistiekenDeel(state) }
            return@LazyColumn
        }
        if (deel == 2) {
            item(key = "weetjes") { WeetjesDeel(state) }
            return@LazyColumn
        }
        if (ietsLive) {
            item(key = "liveKeuze") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(true to "Live", false to "Officieel").forEachIndexed { idx, (waarde, label) ->
                        SegmentedButton(
                            selected = liveStand == waarde,
                            onClick = {
                                liveStand = waarde
                                gekozenTot = maxRonde
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        if (gespeeldeRondes.size > 1) {
            item(key = "terugkijken") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(gespeeldeRondes.reversed(), key = { it }) { r ->
                        FilterChip(
                            selected = effectiefTot == r,
                            onClick = { gekozenTot = r },
                            label = { Text(if (r == maxRonde) "Nu (t/m R$r)" else "Na R$r") },
                        )
                    }
                }
            }
        }

        // 1. Klassementkaart
        item(key = "klassement") {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (effectiefLive) "Live klassement" else "Klassement t/m ronde $effectiefTot",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (effectiefLive) {
                            val sem = LocalPouleKleuren.current
                            StatusPil("Live", sem.liveContainer, sem.liveOpContainer)
                        }
                    }

                    rijen.forEachIndexed { idx, rij ->
                        val isIk = rij.p == state.ik
                        val achterstand = koploperPts - rij.pts
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isIk) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { nav.open(Pagina.Deelnemer(rij.p)) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${rij.rank}.",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(24.dp),
                                )
                                SpelerAvatar(
                                    naam = state.naam(rij.p),
                                    fotoDataUri = state.foto(rij.p),
                                    grootte = 34.dp,
                                    isIk = isIk,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.naam(rij.p),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isIk) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (rij.medals > 0) {
                                        Text(
                                            text = "🥇 ${rij.medals} ${if (rij.medals == 1) "rondezege" else "rondezeges"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${rij.pts}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = if (achterstand == 0) "Koploper" else "-$achterstand",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (idx < rijen.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }

        // 2. Punten per ronde
        if (gespeeldeRondes.isNotEmpty()) {
            item(key = "perRonde") {
                val sem = LocalPouleKleuren.current
                val zichtbaar = gespeeldeRondes.filter { it <= effectiefTot }.takeLast(8)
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
                        Text(
                            text = "Punten per ronde",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Deelnemer",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(104.dp),
                                )
                                zichtbaar.forEach { r ->
                                    Text(
                                        text = "R$r",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(42.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            rijen.forEach { rij ->
                                val isIk = rij.p == state.ik
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = state.naam(rij.p),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isIk) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(104.dp),
                                    )
                                    zichtbaar.forEach { r ->
                                        val pt = state.rondePunten(r, rij.p, liveMee = effectiefLive)
                                        val won = state.rondeWinnaars(r).contains(rij.p)
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = if (won) sem.exactGoudContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                            contentColor = if (won) sem.exactOpGoudContainer else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .width(42.dp)
                                                .padding(horizontal = 2.dp),
                                        ) {
                                            Text(
                                                text = "$pt",
                                                style = MaterialTheme.typography.labelMedium,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp),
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

        // 3. Wat als (als het seizoen nu stopt)
        if (watAls.isNotEmpty()) {
            item(key = "watAls") {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Als het seizoen nu stopt",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Inclusief extra punten op basis van de huidige Tweede Divisie-stand en topscorer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        watAls.forEach { rij ->
                            val isIk = rij.p == state.ik
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${rij.rank}.",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(24.dp),
                                )
                                Text(
                                    text = state.naam(rij.p),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isIk) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "+${rij.ex ?: 0} extra",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${rij.pts} pnt",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
