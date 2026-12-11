package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.heeftVerslag
import nl.tweededivisiepoule.app.data.prijzenVoorThuis
import nl.tweededivisiepoule.app.data.tekst
import nl.tweededivisiepoule.app.data.terugblikId
import nl.tweededivisiepoule.app.data.terugblikRonde
import nl.tweededivisiepoule.app.data.volgTeksten
import nl.tweededivisiepoule.app.data.voorbeschouwingId
import nl.tweededivisiepoule.app.data.voorbeschouwingRonde
import nl.tweededivisiepoule.app.data.volgVerslag
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

@Composable
fun ThuisScherm(
    state: PouleState,
    binnenRuimte: PaddingValues,
    onOpenRonde: (Int) -> Unit,
    onOpenStand: () -> Unit,
    onStopProef: (() -> Unit)? = null,
) {
    val liveLijst = state.liveWedstrijden()
    val inhaalLijst = state.inhaalWedstrijden()
    val openR = state.openRonde()
    val isLive = liveLijst.isNotEmpty()
    val bezig = !isLive && state.rondesBezig().isNotEmpty()
    val liveRondes = (liveLijst.map { it.first } + state.rondesBezig()).distinct()
    LaunchedEffect(liveRondes) { liveRondes.forEach { state.volgVerslag(it) } }
    LaunchedEffect(state.rondeNummers, state.laatsteAfgeslotenRonde(), openR) { state.volgTeksten() }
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
        if (state.proef && onStopProef != null) {
            item(key = "proefBalk") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voorbeeldmodus", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Je bekijkt de app met verzonnen gegevens.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TextButton(onClick = onStopProef) {
                            Text("Stoppen")
                        }
                    }
                }
            }
        }

        if (!state.geladen) {
            item(key = "laden") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Text(
                            text = state.laadFout ?: "Gegevens ophalen…",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Slimme kaartvolgorde op basis van het moment (zelfde volgorde als `vThuis` en de iPhone-app)
        thuisVolgorde(state, isLive, inhaalLijst.isNotEmpty()).forEach { blok ->
            item(key = blok.name) {
                when (blok) {
                    ThuisBlok.LIVE -> LiveWedstrijdenKaart(state = state, lijst = liveLijst, onOpenRonde = onOpenRonde)
                    ThuisBlok.LOPEND -> VolgendeRondeKaart(state = state, ronde = state.rondesBezig().last(), onOpenRonde = onOpenRonde, isLopende = true)
                    ThuisBlok.VOLGENDE -> VolgendeRondeKaart(state = state, ronde = openR, onOpenRonde = onOpenRonde)
                    ThuisBlok.STAND -> KorteStandKaart(state = state, liveMee = isLive, onOpenStand = onOpenStand)
                    ThuisBlok.VERLOOP -> VerloopKaart(state, state.rondesBezig().lastOrNull() ?: liveLijst.firstOrNull()?.first ?: openR)
                    ThuisBlok.INHAAL -> InhaalKaart(lijst = inhaalLijst, onOpenRonde = onOpenRonde)
                    ThuisBlok.VORIGE -> VorigeRondeKaart(state)
                    ThuisBlok.JOUWRONDE -> state.laatsteAfgeslotenRonde().takeIf { it > 0 }?.let { JouwRondeKaart(state, it) }
                    ThuisBlok.TERUGBLIK -> state.terugblikRonde()?.let { r ->
                        state.tekst(terugblikId(r))?.let { t -> TekstKaart("Terugblik", r, t) { nav.toon(Venster.Terugblik(r)) } }
                    }
                    ThuisBlok.VOORBESCHOUWING -> state.voorbeschouwingRonde()?.let { r ->
                        state.tekst(voorbeschouwingId(r))?.let { t -> TekstKaart("Voorbeschouwing", r, t) { nav.toon(Venster.Voorbeschouwing(r)) } }
                    }
                    ThuisBlok.PRIJZEN -> state.prijzenVoorThuis()?.let { PrijzenKaart(state, it) }
                    ThuisBlok.NIEUWS -> NieuwsKaart(state)
                    ThuisBlok.SEIZOEN -> SeizoenKaart(state)
                }
            }
        }
    }
}

/** De blokken van Thuis. */
enum class ThuisBlok { LIVE, LOPEND, VOLGENDE, STAND, VERLOOP, INHAAL, VORIGE, JOUWRONDE, TERUGBLIK, VOORBESCHOUWING, PRIJZEN, NIEUWS, SEIZOEN }

/** Eerst het belangrijkste blok voor dit moment, dan de rest (`vThuis`, `volgorde()` in de iPhone-app). */
fun thuisVolgorde(state: PouleState, isLive: Boolean, inhaal: Boolean): List<ThuisBlok> {
    val r = state.openRonde()
    val nu = state.tikMs
    val binnenkort = state.wedstrijden(r).any { !Tijd.opSlot(it, nu) && Tijd.aftrap(it) - nu <= 48 * 3_600_000L }
    val bezig = state.rondesBezig()
    val lijst = when {
        isLive -> mutableListOf(
            ThuisBlok.LIVE, ThuisBlok.STAND, ThuisBlok.VERLOOP, ThuisBlok.INHAAL, ThuisBlok.VOLGENDE,
            ThuisBlok.VOORBESCHOUWING, ThuisBlok.TERUGBLIK, ThuisBlok.PRIJZEN, ThuisBlok.NIEUWS, ThuisBlok.VORIGE,
        )
        bezig.isNotEmpty() -> {
            val l = if (r in bezig) {
                mutableListOf(ThuisBlok.LOPEND, ThuisBlok.STAND, ThuisBlok.VERLOOP)
            } else {
                mutableListOf(ThuisBlok.LOPEND, ThuisBlok.STAND, ThuisBlok.VERLOOP, ThuisBlok.VOLGENDE)
            }
            l += listOf(ThuisBlok.INHAAL, ThuisBlok.VOORBESCHOUWING, ThuisBlok.TERUGBLIK, ThuisBlok.PRIJZEN, ThuisBlok.NIEUWS, ThuisBlok.VORIGE)
            l
        }
        state.laatsteAfgeslotenRonde() > 0 && !binnenkort -> mutableListOf(
            ThuisBlok.VORIGE, ThuisBlok.TERUGBLIK, ThuisBlok.STAND, ThuisBlok.INHAAL, ThuisBlok.VOLGENDE,
            ThuisBlok.VOORBESCHOUWING, ThuisBlok.PRIJZEN, ThuisBlok.NIEUWS,
        )
        else -> mutableListOf(
            ThuisBlok.VOLGENDE, ThuisBlok.INHAAL, ThuisBlok.VOORBESCHOUWING, ThuisBlok.TERUGBLIK,
            ThuisBlok.PRIJZEN, ThuisBlok.STAND, ThuisBlok.NIEUWS, ThuisBlok.VORIGE,
        )
    }
    if (!inhaal) lijst.remove(ThuisBlok.INHAAL)
    // "Jouw seizoen" direct onder het belangrijkste blok (`homeWrapped`)
    lijst.add(1, ThuisBlok.SEIZOEN)
    // "Jouw ronde" (Claude) direct na de vorige ronde
    val i = lijst.indexOf(ThuisBlok.VORIGE)
    if (i >= 0) lijst.add(i + 1, ThuisBlok.JOUWRONDE)
    return lijst
}

@Composable
private fun LiveWedstrijdenKaart(
    state: PouleState,
    lijst: List<Pair<Int, Wedstrijd>>,
    onOpenRonde: (Int) -> Unit,
) {
    val hoofdR = lijst.first().first
    val mijnLivePunten = state.rondePunten(hoofdR, state.ik, liveMee = true)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Nu bezig · Ronde $hoofdR",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Voorlopig $mijnLivePunten punten deze ronde",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
                TextButton(onClick = { onOpenRonde(hoofdR) }) {
                    Text("Naar ronde")
                }
            }

            val nav = LocalNavigatie.current
            lijst.forEachIndexed { idx, (r, m) ->
                val l = state.live(m)
                val mijnScore = state.voorspelling(r, state.ik)?.scores?.get(m.id)
                val uitkomst = state.punten(r, m, state.ik, liveMee = true)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (state.heeftVerslag(r, m)) nav.toon(Venster.Verslag(r, m.id)) else onOpenRonde(r)
                        },
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (m.isWvdD) "Wedstrijd van de Dag" else "Ronde $r",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (l != null) {
                                LivePil(live = l)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = m.home,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = l?.score?.replace("-", " – ") ?: "–",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = m.away,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (mijnScore != null) {
                                    "Jouw voorspelling: ${mijnScore.replace("-", " – ")}"
                                } else {
                                    "Niet ingevuld"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (uitkomst != null) {
                                PuntenPil(uitkomst = uitkomst)
                            }
                        }
                    }
                }
                if (idx < lijst.lastIndex) Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Composable
private fun VolgendeRondeKaart(
    state: PouleState,
    ronde: Int,
    onOpenRonde: (Int) -> Unit,
    isLopende: Boolean = false,
) {
    val ms = state.wedstrijden(ronde)
    val klaarLijst = state.klaarStatus(ronde)
    val mijnStatus = klaarLijst.firstOrNull { it.p == state.ik }
    val aantalKlaar = klaarLijst.count { it.klaar }
    val eerstvolgende = ms.filter { !Tijd.opSlot(it, state.tikMs) && !Tijd.uitgesteld(it) }
        .minOfOrNull { Tijd.aftrap(it) }
    val voortgang = if ((mijnStatus?.totaal ?: 0) > 0) {
        (mijnStatus!!.n.toFloat() / mijnStatus.totaal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val ikKlaar = mijnStatus?.klaar == true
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(64.dp),
                ) {
                    CircularProgressIndicator(
                        progress = { voortgang },
                        modifier = Modifier.size(64.dp),
                        strokeWidth = 6.dp,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Text(
                        text = "${mijnStatus?.n ?: 0}/${mijnStatus?.totaal ?: ms.size}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isLopende) "Lopende ronde · Ronde $ronde" else "Volgende ronde · Ronde $ronde",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (eerstvolgende != null && eerstvolgende > state.tikMs) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Eerste aftrap ${Tijd.nogTekst(eerstvolgende - state.tikMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "$aantalKlaar van ${state.spelers.size} deelnemers klaar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (ikKlaar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPil(
                        tekst = "Jij bent helemaal klaar",
                        achtergrond = sem.goedGroenContainer,
                        voorgrond = sem.goedOpGroenContainer,
                        icoon = Icons.Rounded.CheckCircle,
                    )
                    FilledTonalButton(onClick = { onOpenRonde(ronde) }) {
                        Text("Bekijken")
                    }
                }
            } else {
                val ontbrekend = (mijnStatus?.totaal ?: 0) - (mijnStatus?.n ?: 0)
                Button(
                    onClick = { onOpenRonde(ronde) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        when {
                            mijnStatus?.makersOntbreken == true && ontbrekend <= 0 ->
                                "Doelpuntenmakers nog kiezen"
                            ontbrekend > 0 -> "Ronde $ronde invullen ($ontbrekend open)"
                            else -> "Naar ronde $ronde"
                        },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KorteStandKaart(
    state: PouleState,
    liveMee: Boolean,
    onOpenStand: () -> Unit,
) {
    val tot = if (liveMee) (state.rondeNummers.lastOrNull() ?: 0) else maxOf(state.laatsteAfgeslotenRonde(), state.laatsteRondeMetUitslag())
    val rijen = state.stand(tot = tot, metExtras = true, liveMee = liveMee)
    if (rijen.isEmpty()) return
    val top = rijen.take(4).toMutableList()
    val ikRij = rijen.firstOrNull { it.p == state.ik }
    if (ikRij != null && top.none { it.p == state.ik }) top += ikRij
    val nav = LocalNavigatie.current

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (liveMee) "Tussenstand (live)" else "Stand in het kort",
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onOpenStand) {
                    Text("Hele stand")
                }
            }

            top.forEachIndexed { idx, rij ->
                val isIk = rij.p == state.ik
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isIk) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { nav.open(Pagina.Deelnemer(rij.p)) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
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
                            grootte = 30.dp,
                            isIk = isIk,
                        )
                        Text(
                            text = state.naam(rij.p),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isIk) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (rij.medals > 0) {
                            Text(
                                text = "🥇${if (rij.medals > 1) "×${rij.medals}" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Text(
                            text = "${rij.pts} pnt",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (idx < top.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun InhaalKaart(
    lijst: List<Pair<Int, Wedstrijd>>,
    onOpenRonde: (Int) -> Unit,
) {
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventRepeat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (lijst.size == 1) "Inhaalwedstrijd deze week" else "Inhaalwedstrijden deze week",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            lijst.forEach { (r, m) ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenRonde(r) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${m.home} – ${m.away}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Ronde $r · ${Tijd.datumKort(m.date)} ${m.time.ifEmpty { Tijd.STANDAARD_AFTRAP }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPil(
                            tekst = if (m.status == "gestaakt") "Gestaakt" else "Inhaal",
                            achtergrond = sem.waarschuwingContainer,
                            voorgrond = sem.waarschuwingOpContainer,
                        )
                    }
                }
            }
        }
    }
}
