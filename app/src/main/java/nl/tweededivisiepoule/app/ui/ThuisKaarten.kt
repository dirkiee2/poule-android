package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.model.LiveStand
import nl.tweededivisiepoule.app.model.StandRij
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/*
 * De kaarten van Thuis, met dezelfde inhoud en knoppen als `ThuisScherm.swift` in de iPhone-app
 * (en `vThuis` in de webapp). Alleen de vormgeving is Material You.
 */

/** "2 dagen en 3 uur", "40 min", "nu" (`Tijd.totTekst` in de iPhone-app). */
fun totTekst(aftrapMs: Long, nuMs: Long): String {
    val d = aftrapMs - nuMs
    if (d <= 0) return "nu"
    val m = (d / 60_000L).toInt()
    val h = m / 60
    val dg = h / 24
    if (dg >= 1) {
        val rest = h % 24
        return "$dg ${if (dg == 1) "dag" else "dagen"}" + if (rest > 0) " en $rest uur" else ""
    }
    if (h >= 1) {
        val rest = m % 60
        return "$h uur" + if (rest > 0) " en $rest min" else ""
    }
    return "${maxOf(m, 1)} min"
}

private fun tijdVan(m: Wedstrijd) = m.time.ifEmpty { Tijd.STANDAARD_AFTRAP }

/** Klein "Live"-label met rood stipje. */
@Composable
private fun LiveLabel() {
    val sem = LocalPouleKleuren.current
    Surface(shape = CircleShape, color = sem.liveContainer, contentColor = sem.liveOpContainer) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(sem.liveRood))
            Text("Live", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** "Bekijk ronde ›"-knopje onderaan een kaart (`KaartLink`). */
@Composable
fun KaartLink(tekst: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = ButtonDefaults.TextButtonContentPadding) { Text(tekst) }
}

// ---------- Nu bezig ----------

@Composable
fun ThuisLiveKaart(state: PouleState, onOpenRonde: (Int) -> Unit) {
    val rijen = state.liveWedstrijden()
    if (rijen.isEmpty()) return
    Kaart {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveLabel()
            Text("Nu bezig", style = MaterialTheme.typography.titleMedium)
        }
        rijen.forEachIndexed { i, (r, m) ->
            TikRij(onClick = { onOpenRonde(r) }, pijl = false) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClubKnop(m.home)
                    ClubKnop(m.away)
                }
                val l = state.live(m)
                val stand = parseScore(l?.score)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stand?.let { "${it.first}–${it.second}" } ?: "–",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    val status = liveStatusTekst(l)
                    if (status.isNotEmpty()) {
                        Text(status, style = MaterialTheme.typography.labelSmall, color = LocalPouleKleuren.current.liveRood)
                    }
                }
                Spacer(Modifier.width(10.dp))
                val uitkomst = if (l == null) null else state.punten(r, m, state.ik, liveMee = true)
                if (uitkomst != null) PuntenPil(uitkomst) else LegePuntenPil()
            }
            if (i < rijen.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
        Uitleg("Jouw punten zijn voorlopig, op basis van de live stand.")
    }
}

fun liveStatusTekst(l: LiveStand?): String = when {
    l == null -> "stand volgt"
    l.minuut.isNotBlank() -> l.minuut
    l.status == "rust" -> "rust"
    l.status == "klaar" -> "afgelopen"
    else -> ""
}

@Composable
private fun LegePuntenPil() {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(
            "–",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

// ---------- Volgende ronde ----------

@Composable
fun ThuisVolgendeKaart(state: PouleState, onOpenRonde: (Int) -> Unit) {
    val r = state.openRonde()
    val nu = state.tikMs
    val ms = state.wedstrijden(r)
    val open = ms.filter { !Tijd.opSlot(it, nu) }
    val eerste = open.minByOrNull { Tijd.aftrap(it) } ?: return
    val st = state.klaarStatus(r)
    val mijn = st.firstOrNull { it.p == state.ik }
    val nietKlaar = st.filter { !it.klaar }
    val deels = ms.any { Tijd.opSlot(it, nu) }
    val sem = LocalPouleKleuren.current
    Kaart {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Bovenkop(
                    if (deels) {
                        "Ronde $r · bezig · nog ${open.size} ${if (open.size == 1) "wedstrijd" else "wedstrijden"}"
                    } else {
                        "Volgende ronde · ronde $r"
                    },
                )
                Text(
                    totTekst(Tijd.aftrap(eerste), nu),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Uitleg("tot de ${if (deels) "volgende " else ""}aftrap · ${Tijd.datumLang(eerste.date)} om ${tijdVan(eerste)}")
            }
            if (mijn != null && mijn.totaal > 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clearAndSetSemantics { contentDescription = "${mijn.n} van ${mijn.totaal} ingevuld" },
                ) {
                    CircularProgressIndicator(
                        progress = { (mijn.n.toFloat() / mijn.totaal).coerceIn(0f, 1f) },
                        modifier = Modifier.size(56.dp),
                        strokeWidth = 5.dp,
                        color = if (mijn.klaar) sem.goedOpGroenContainer else sem.waarschuwingOpContainer,
                        trackColor = if (mijn.klaar) sem.goedGroenContainer else sem.waarschuwingContainer,
                    )
                    if (mijn.klaar) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(22.dp))
                    } else {
                        Text("${mijn.n}/${mijn.totaal}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (mijn != null) {
            if (mijn.klaar) {
                StatusPil(
                    tekst = "Je hebt alles ingevuld",
                    achtergrond = sem.goedGroenContainer,
                    voorgrond = sem.goedOpGroenContainer,
                    icoon = Icons.Rounded.CheckCircle,
                )
                OutlinedButton(onClick = { onOpenRonde(r) }) { Text("Bekijk je voorspellingen") }
            } else {
                StatusPil(
                    tekst = todoTekst(state, r, mijn.n, mijn.totaal, mijn.makersOntbreken, open, deels),
                    achtergrond = sem.waarschuwingContainer,
                    voorgrond = sem.waarschuwingOpContainer,
                )
                Button(onClick = { onOpenRonde(r) }) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Invullen")
                }
            }
        }
        open.firstOrNull { it.isWvdD }?.let { wv ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            WvddLabel()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClubKnop(wv.home, vet = true, modifier = Modifier.weight(1f, fill = false))
                Text("–")
                ClubKnop(wv.away, vet = true, modifier = Modifier.weight(1f, fill = false))
            }
            Uitleg("${Tijd.datumKort(wv.date)} · ${tijdVan(wv)}")
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.clearAndSetSemantics { }) {
                st.forEach { x ->
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (x.klaar) sem.goedOpGroenContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                }
            }
            Uitleg(
                if (nietKlaar.isEmpty()) {
                    "Iedereen heeft alles ingevuld"
                } else {
                    val namen = nietKlaar.joinToString(", ") { if (it.p == state.ik) "jij" else state.naam(it.p) }
                    "${st.size - nietKlaar.size} van ${st.size} klaar · nog niet: $namen"
                },
            )
        }
    }
}

private fun todoTekst(
    state: PouleState,
    r: Int,
    n: Int,
    totaal: Int,
    makersOntbreken: Boolean,
    open: List<Wedstrijd>,
    deels: Boolean,
): String {
    val mist = open.count { parseScore(state.voorspelling(r, state.ik)?.scores?.get(it.id)) == null }
    val makers = "Vul nog de doelpuntenmakers van de Wedstrijd van de Dag in"
    if (deels) return if (mist > 0) "Nog $mist ${if (mist == 1) "wedstrijd" else "wedstrijden"} in te vullen" else makers
    if (n == 0) return "Je hebt nog niets ingevuld"
    if (n == totaal && makersOntbreken) return makers
    return "Je hebt $n van de $totaal wedstrijden ingevuld"
}

/** Label "Wedstrijd van de Dag" (`WvddTag`). */
@Composable
fun WvddLabel() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Text(
            "Wedstrijd van de Dag",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

// ---------- Jouw stand ----------

@Composable
fun ThuisStandKaart(state: PouleState, onOpenStand: () -> Unit) {
    val laatste = state.laatsteAfgeslotenRonde()
    val bezig = state.rondesBezig()
    val live = bezig.isNotEmpty()
    if (laatste <= 0 && !live) return
    val nav = LocalNavigatie.current
    val nu = if (live) state.stand(tot = 99, metExtras = true, liveMee = true) else state.stand(tot = laatste, metExtras = true)
    val was = if (live) state.stand(tot = laatste, metExtras = true) else state.stand(tot = laatste - 1, metExtras = false)
    val plekWas = was.associate { it.p to it.rank }
    val tonen = live || laatste > 1
    Kaart {
        Bovenkop(
            when {
                state.ietsLive() -> "Klassement · voorlopig"
                live -> "Tussenstand · ronde " + bezig.joinToString(", ")
                else -> "Klassement · na ronde $laatste"
            },
        )
        nu.firstOrNull { it.p == state.ik }?.let { mijn ->
            MijnStandRegel(state, mijn, nu, was, live, bezig, if (tonen) plekWas[mijn.p] else null)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
        nu.filter { it.rank <= 3 }.take(4).forEach { x ->
            TikRij(onClick = { nav.open(Pagina.Deelnemer(x.p)) }) {
                Text(
                    "${x.rank}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(20.dp),
                )
                SpelerAvatar(naam = state.naam(x.p), fotoDataUri = state.foto(x.p), grootte = 28.dp, isIk = x.p == state.ik)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (x.p == state.ik) "Jij" else state.naam(x.p),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (x.p == state.ik) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Beweging(plek = x.rank, was = if (tonen) plekWas[x.p] else null)
                Text("${x.pts}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
        if (live) {
            val metLive = if (state.ietsLive()) " en de live standen" else ""
            Uitleg("Voorlopig: inclusief de ingevulde uitslagen$metLive van ronde ${bezig.joinToString(", ")}.")
        }
        KaartLink("Hele klassement", onOpenStand)
    }
}

@Composable
private fun MijnStandRegel(
    state: PouleState,
    mijn: StandRij,
    nu: List<StandRij>,
    was: List<StandRij>,
    live: Boolean,
    bezig: List<Int>,
    plekWas: Int?,
) {
    val gedeeld = nu.count { it.rank == mijn.rank } > 1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = 60.dp, minHeight = 64.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .semantics { contentDescription = "Plek ${mijn.rank}${if (gedeeld) ", gedeeld" else ""}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("${mijn.rank}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(if (gedeeld) "gedeeld" else "plek", style = MaterialTheme.typography.labelSmall)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${mijn.pts} punten", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Uitleg(afstandTekst(state, mijn, nu, was, live, bezig))
        }
        Beweging(plek = mijn.rank, was = plekWas)
    }
}

private fun afstandTekst(
    state: PouleState,
    mijn: StandRij,
    nu: List<StandRij>,
    was: List<StandRij>,
    live: Boolean,
    bezig: List<Int>,
): String {
    fun punt(d: Int) = if (d == 1) "punt" else "punten"
    var t = ""
    if (mijn.rank == 1) {
        val tweede = nu.firstOrNull { it.p != mijn.p && it.rank >= mijn.rank } ?: nu.firstOrNull { it.p != mijn.p }
        if (tweede != null) {
            val d = mijn.pts - tweede.pts
            t = "$d ${punt(d)} voor ${state.naam(tweede.p)}"
        }
    } else {
        nu.firstOrNull()?.let { leider ->
            val d = leider.pts - mijn.pts
            t = "$d ${punt(d)} achter ${state.naam(leider.p)}"
        }
    }
    if (live) {
        val erbij = mijn.pts - (was.firstOrNull { it.p == mijn.p }?.pts ?: 0)
        t += " · +$erbij in ronde " + bezig.joinToString(", ")
    }
    return t
}

// ---------- Inhaalwedstrijd ----------

@Composable
fun ThuisInhaalKaarten(state: PouleState, onOpenRonde: (Int) -> Unit) {
    val sem = LocalPouleKleuren.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.inhaalWedstrijden().forEach { (r, m) ->
            val s = state.voorspelling(r, state.ik)?.scores?.get(m.id)?.takeIf { parseScore(it) != null }
            Kaart {
                Bovenkop("Inhaalwedstrijd · ronde $r")
                Text("${m.home} – ${m.away}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(totTekst(Tijd.aftrap(m), state.tikMs), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Uitleg(
                    "tot de aftrap · ${Tijd.datumLang(m.date)} om ${tijdVan(m)}" +
                        if (m.status == "gestaakt") " · eerder gestaakt" else "",
                )
                when {
                    Tijd.opSlot(m, state.tikMs) -> Text("Jouw voorspelling: ${s ?: "niet ingevuld"}", style = MaterialTheme.typography.bodyMedium)
                    s != null -> {
                        StatusPil(
                            tekst = "Jouw voorspelling: $s",
                            achtergrond = sem.goedGroenContainer,
                            voorgrond = sem.goedOpGroenContainer,
                            icoon = Icons.Rounded.CheckCircle,
                        )
                        OutlinedButton(onClick = { onOpenRonde(r) }) { Text("Aanpassen") }
                    }
                    else -> {
                        StatusPil(
                            tekst = "Nog niet ingevuld",
                            achtergrond = sem.waarschuwingContainer,
                            voorgrond = sem.waarschuwingOpContainer,
                        )
                        Button(onClick = { onOpenRonde(r) }) { Text("Invullen") }
                    }
                }
            }
        }
    }
}
