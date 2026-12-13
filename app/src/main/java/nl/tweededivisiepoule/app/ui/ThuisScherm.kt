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
import nl.tweededivisiepoule.app.data.jouwRonde
import nl.tweededivisiepoule.app.data.nieuws
import nl.tweededivisiepoule.app.data.prijzenVoorThuis
import nl.tweededivisiepoule.app.data.seizoenBeschikbaar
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
        val laatsteAfgesloten = state.laatsteAfgeslotenRonde()
        val bezigeRonde = state.rondesBezig().lastOrNull()
        val terugblikR = state.terugblikRonde()?.takeIf { state.tekst(terugblikId(it)) != null }
        val voorbeschouwingR = state.voorbeschouwingRonde()?.takeIf { state.tekst(voorbeschouwingId(it)) != null }
        val prijzenDoc = state.prijzenVoorThuis()
        val heeftJouwRonde = laatsteAfgesloten > 0 && state.jouwRonde(laatsteAfgesloten, state.ik) != null
        val heeftVerloop = bezigeRonde != null
        val heeftVorige = laatsteAfgesloten > 0
        val heeftNieuws = state.nieuws().isNotEmpty()
        val heeftSeizoen = state.seizoenBeschikbaar() != null
        thuisVolgorde(state, isLive, inhaalLijst.isNotEmpty()).forEach { blok ->
            val tonen = when (blok) {
                ThuisBlok.LIVE -> isLive
                ThuisBlok.VOLGENDE -> true
                ThuisBlok.STAND -> true
                ThuisBlok.VERLOOP -> heeftVerloop
                ThuisBlok.INHAAL -> inhaalLijst.isNotEmpty()
                ThuisBlok.VORIGE -> heeftVorige
                ThuisBlok.JOUWRONDE -> heeftJouwRonde
                ThuisBlok.TERUGBLIK -> terugblikR != null
                ThuisBlok.VOORBESCHOUWING -> voorbeschouwingR != null
                ThuisBlok.PRIJZEN -> prijzenDoc != null
                ThuisBlok.NIEUWS -> heeftNieuws
                ThuisBlok.SEIZOEN -> heeftSeizoen
            }
            if (!tonen) return@forEach
            item(key = blok.name) {
                when (blok) {
                    ThuisBlok.LIVE -> ThuisLiveKaart(state = state, onOpenRonde = onOpenRonde)
                    ThuisBlok.VOLGENDE -> ThuisVolgendeKaart(state = state, onOpenRonde = onOpenRonde)
                    ThuisBlok.STAND -> ThuisStandKaart(state = state, onOpenStand = onOpenStand)
                    ThuisBlok.VERLOOP -> bezigeRonde?.let { VerloopKaart(state, it) }
                    ThuisBlok.INHAAL -> ThuisInhaalKaarten(state = state, onOpenRonde = onOpenRonde)
                    ThuisBlok.VORIGE -> VorigeRondeKaart(state)
                    ThuisBlok.JOUWRONDE -> JouwRondeKaart(state, laatsteAfgesloten)
                    ThuisBlok.TERUGBLIK -> terugblikR?.let { r ->
                        state.tekst(terugblikId(r))?.let { t -> TekstKaart("Terugblik", r, t) { nav.toon(Venster.Terugblik(r)) } }
                    }
                    ThuisBlok.VOORBESCHOUWING -> voorbeschouwingR?.let { r ->
                        state.tekst(voorbeschouwingId(r))?.let { t -> TekstKaart("Voorbeschouwing", r, t) { nav.toon(Venster.Voorbeschouwing(r)) } }
                    }
                    ThuisBlok.PRIJZEN -> prijzenDoc?.let { PrijzenKaart(state, it) }
                    ThuisBlok.NIEUWS -> NieuwsKaart(state)
                    ThuisBlok.SEIZOEN -> SeizoenKaart(state)
                }
            }
        }
    }
}

/** De blokken van Thuis. */
enum class ThuisBlok { LIVE, VOLGENDE, STAND, VERLOOP, INHAAL, VORIGE, JOUWRONDE, TERUGBLIK, VOORBESCHOUWING, PRIJZEN, NIEUWS, SEIZOEN }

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
                mutableListOf(ThuisBlok.VOLGENDE, ThuisBlok.STAND, ThuisBlok.VERLOOP)
            } else {
                mutableListOf(ThuisBlok.STAND, ThuisBlok.VERLOOP, ThuisBlok.VOLGENDE)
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
