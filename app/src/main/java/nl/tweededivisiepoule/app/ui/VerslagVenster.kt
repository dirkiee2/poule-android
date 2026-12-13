package nl.tweededivisiepoule.app.ui

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import nl.tweededivisiepoule.app.data.Gebeurtenis
import nl.tweededivisiepoule.app.data.Opstelling
import nl.tweededivisiepoule.app.data.OpstellingSpeler
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.StatsStaat
import nl.tweededivisiepoule.app.data.Verslag
import nl.tweededivisiepoule.app.data.Video
import nl.tweededivisiepoule.app.data.verslag
import nl.tweededivisiepoule.app.data.videos
import nl.tweededivisiepoule.app.data.volgVerslag
import nl.tweededivisiepoule.app.data.wedstrijdStats
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.zelfdeNaam
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

private enum class VerslagTab(val label: String) { VERLOOP("Verslag"), OPSTELLING("Opstelling"), STATISTIEKEN("Statistieken") }

/** Inhoud van het venster Wedstrijdverslag: kop, tabbladen Verslag / Opstelling / Statistieken en video's. */
@Composable
fun VerslagInhoud(state: PouleState, r: Int, mid: String, starttab: Int = 0) {
    LaunchedEffect(r) { state.volgVerslag(r) }
    val m = state.wedstrijden(r).firstOrNull { it.id == mid }
    if (m == null) {
        Uitleg("Wedstrijd niet gevonden.", Modifier.padding(24.dp))
        return
    }
    val v = state.verslag(r, m)
    val vids = state.videos(r, m)
    val opSlot = Tijd.opSlot(m, state.tikMs)
    var tab by rememberSaveable(mid) { mutableStateOf<VerslagTab?>(VerslagTab.entries.getOrNull(starttab)?.takeIf { starttab > 0 }) }
    val nu = when {
        tab == VerslagTab.OPSTELLING && v?.opstelling != null -> VerslagTab.OPSTELLING
        tab == VerslagTab.STATISTIEKEN && opSlot -> VerslagTab.STATISTIEKEN
        tab == VerslagTab.VERLOOP -> VerslagTab.VERLOOP
        v?.opstelling != null && !opSlot -> VerslagTab.OPSTELLING
        else -> VerslagTab.VERLOOP
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        VerslagKop(r, m, v)
        val tabs = buildList {
            add(VerslagTab.VERLOOP)
            if (v?.opstelling != null) add(VerslagTab.OPSTELLING)
            if (opSlot) add(VerslagTab.STATISTIEKEN)
        }
        if (tabs.size > 1) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = nu == t,
                        onClick = { tab = t },
                        shape = SegmentedButtonDefaults.itemShape(i, tabs.size),
                        icon = {},
                        label = { Text(t.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        }
        when (nu) {
            VerslagTab.OPSTELLING -> {
                val o = v?.opstelling
                if (v != null && o != null) {
                    VeldKaart(m, o, v.gebeurtenissen)
                    BankKaart(m.home, o.first, v.gebeurtenissen, "h")
                    BankKaart(m.away, o.second, v.gebeurtenissen, "a")
                }
            }
            VerslagTab.STATISTIEKEN -> StatistiekenTab(state.wedstrijdStats(r, m), m)
            VerslagTab.VERLOOP -> {
                if (vids.isNotEmpty()) VideoKaart(vids)
                Verloop(m, v, opSlot)
            }
        }
        if (nu != VerslagTab.STATISTIEKEN) Uitleg(bronTekst(v))
    }
}

private fun bronTekst(v: Verslag?): String = when {
    v == null -> "Bron: VI.nl."
    v.live -> "Live: wordt elke minuut bijgewerkt. Na de wedstrijd komt het verslag van VI.nl. Bron: Flashscore."
    v.bron == "Flashscore" -> "VI.nl heeft geen verslag van deze wedstrijd, daarom komt dit van Flashscore."
    else -> (if (v.staat == "bezig") "Wordt elk uur bijgewerkt. " else "") + "Bron: VI.nl."
}

@Composable
private fun VerslagKop(r: Int, m: Wedstrijd, v: Verslag?) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val s = v?.score ?: parseScore(m.result)
    val bezig = v?.live == true || v?.staat == "bezig"
    val status = when (v?.staat) {
        "klaar" -> "Afgelopen"
        "rust" -> "Rust"
        "bezig" -> if (v.live && v.minuut.isNotEmpty()) "Bezig · ${v.minuut}" else "Bezig"
        "uitgesteld" -> "Uitgesteld"
        "gestaakt" -> "Gestaakt"
        else -> ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (m.isWvdD) StatusPil("Wedstrijd van de Dag", sem.exactGoudContainer, sem.exactOpGoudContainer)
            Uitleg("Ronde $r · ${Tijd.datumKort(m.date)} · ${Tijd.klok(Tijd.aftrap(m))}")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf(m.home, null, m.away).forEach { club ->
                if (club == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 96.dp)) {
                        Text(
                            "${s?.first ?: "–"} – ${s?.second ?: "–"}",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (status.isNotEmpty()) {
                            Text(
                                status,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (bezig) FontWeight.Bold else FontWeight.Normal,
                                color = if (bezig) sem.liveRood else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(role = Role.Button) { nav.open(Pagina.Club(club)) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ClubEmbleem(club, grootte = 40.dp)
                        Text(
                            club,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface Regel {
    data class Scheiding(val tekst: String) : Regel
    data class Gebeurt(val e: Gebeurtenis, val stand: String?, val eerste: Boolean) : Regel
}

@Composable
private fun Verloop(m: Wedstrijd, v: Verslag?, opSlot: Boolean) {
    val ev = v?.gebeurtenissen.orEmpty()
    if (ev.isEmpty()) {
        val leeg = when {
            v == null -> "Nog geen verslag. Vanaf de aftrap wordt dit elk uur bijgewerkt met de gegevens van VI.nl."
            v.live -> "Nog geen doelpunten of kaarten."
            v.staat == "bezig" -> "Nog geen doelpunten, kaarten of wissels."
            !opSlot -> "De wedstrijd is nog niet begonnen."
            v.staat == "gepland" -> "Nog geen verslag. Dit wordt elk uur bijgewerkt met de gegevens van VI.nl."
            else -> "VI.nl heeft geen gebeurtenissen bij deze wedstrijd."
        }
        Uitleg(leeg, Modifier.fillMaxWidth().padding(vertical = 24.dp))
        return
    }
    val regels = buildList {
        var h = 0
        var a = 0
        var rust = false
        val eerste = mutableSetOf<String>()
        for (e in ev) {
            if (!rust && e.minuut >= 46) {
                rust = true
                val rustTekst = v?.rust.orEmpty()
                add(Regel.Scheiding(if (rustTekst.isEmpty()) "Rust" else "Rust · $rustTekst"))
            }
            var stand: String? = null
            var isEerste = false
            if (e.isDoelpunt) {
                if (e.voor == "h") h++ else a++
                stand = "$h-$a"
                if (m.isWvdD && eerste.add(e.voor)) isEerste = true
            }
            add(Regel.Gebeurt(e, stand, isEerste))
        }
        if (v?.staat == "klaar") {
            val s = v.score
            add(Regel.Scheiding(if (s != null) "Einde · ${s.first}-${s.second}" else "Einde"))
        }
    }
    Kaart {
        regels.forEach { x ->
            when (x) {
                is Regel.Scheiding -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MiniChip { Text(x.tekst, fontWeight = FontWeight.Bold) }
                }
                is Regel.Gebeurt -> GebeurtenisRegel(x.e, m, x.stand, x.eerste)
            }
        }
    }
}

@Composable
private fun GebeurtenisRegel(e: Gebeurtenis, m: Wedstrijd, stand: String?, eerste: Boolean) {
    val nav = LocalNavigatie.current
    val thuis = e.s != "a"
    val club = if (thuis) m.home else m.away
    val onder = when (e.k) {
        "goal" -> if (e.x.isEmpty()) "" else "assist ${e.x}"
        "pen" -> "strafschop"
        "eigen" -> "eigen doelpunt"
        "mis" -> "strafschop gemist"
        "geelrood" -> "tweede gele kaart"
        "rood" -> "rode kaart"
        "wissel" -> e.x
        else -> ""
    }
    val soort = when (e.k) {
        "goal" -> "doelpunt"
        "pen" -> "doelpunt uit een strafschop"
        "eigen" -> "eigen doelpunt"
        "mis" -> "strafschop gemist"
        "geel" -> "gele kaart"
        "rood" -> "rode kaart"
        "geelrood" -> "tweede gele kaart"
        "wissel" -> "wissel, erin"
        else -> e.k
    }
    val omschrijving = "Minuut ${e.t}, $club, $soort, ${e.p}" + (stand?.let { ", stand $it" } ?: "")
    @Composable
    fun Tekst(eind: Boolean) {
        Column(
            horizontalAlignment = if (eind) Alignment.End else Alignment.Start,
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .clickable(enabled = e.p.isNotEmpty(), role = Role.Button) { nav.open(Pagina.Voetballer(club, e.p)) },
        ) {
            Text(
                e.p.ifEmpty { "–" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (stand != null) FontWeight.ExtraBold else FontWeight.SemiBold,
                textAlign = if (eind) TextAlign.End else TextAlign.Start,
                maxLines = 2,
            )
            if (onder.isNotEmpty()) {
                Text(
                    onder,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = if (eind) TextAlign.End else TextAlign.Start,
                )
            }
            // Eigen regel: naast de assist werd het label te smal en brak het per letter af
            if (eerste) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        "1e doelpunt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(if (stand != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = omschrijving },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            if (thuis) {
                Tekst(true)
                GebeurtenisIcoon(e.k)
            }
        }
        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniChip { Text(e.t, fontWeight = FontWeight.Bold) }
            if (stand != null) {
                Text(stand, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!thuis) {
                GebeurtenisIcoon(e.k)
                Tekst(false)
            }
        }
    }
}

@Composable
private fun GebeurtenisIcoon(k: String) {
    val sem = LocalPouleKleuren.current
    when (k) {
        "goal", "pen" -> Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(18.dp))
        "eigen" -> Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(18.dp), tint = sem.liveRood)
        "mis" -> Icon(Icons.Rounded.Close, null, Modifier.size(18.dp), tint = sem.liveRood)
        "geel" -> KaartjeVorm(rood = false)
        "rood" -> KaartjeVorm(rood = true)
        "geelrood" -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            KaartjeVorm(rood = false, klein = true)
            KaartjeVorm(rood = true, klein = true)
        }
        "wissel" -> Icon(Icons.Rounded.SwapVert, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        else -> Spacer(Modifier.size(18.dp))
    }
}

// ---------- Opstelling ----------

private data class Kenmerk(val goals: Int = 0, val geel: Boolean = false, val rood: Boolean = false, val eruit: Int? = null, val erin: Int? = null)

private fun kenmerken(ev: List<Gebeurtenis>, kant: String, naam: String): Kenmerk {
    var k = Kenmerk()
    for (e in ev) {
        if (e.s != kant) continue
        val min = minOf(90, e.minuut.toInt())
        when {
            (e.k == "goal" || e.k == "pen") && zelfdeNaam(e.p, naam) -> k = k.copy(goals = k.goals + 1)
            e.k == "geel" && zelfdeNaam(e.p, naam) -> k = k.copy(geel = true)
            (e.k == "rood" || e.k == "geelrood") && zelfdeNaam(e.p, naam) -> k = k.copy(rood = true)
            e.k == "wissel" && zelfdeNaam(e.x, naam) -> k = k.copy(eruit = min)
            e.k == "wissel" && zelfdeNaam(e.p, naam) -> k = k.copy(erin = min)
        }
    }
    return k
}

/** Zet formaties als `"4231"` of `"4-2-3-1"` netjes om naar `"4-2-3-1"`. */
internal fun formatieLabel(formatie: String): String {
    val cijfers = formatie.filter { it.isDigit() }
    return if (cijfers.length >= 2) cijfers.toList().joinToString("-") else formatie.trim()
}

/** Basisspelers in linies: keeper, verdediging, middenveld, aanval (uit de formatie of de posities). */
internal fun linies(o: Opstelling): List<List<OpstellingSpeler>> {
    val xi = o.basis
    if (xi.isEmpty()) return emptyList()
    val form = o.formatie.filter { it.isDigit() }.map { it.digitToInt() }.filter { it > 0 }
    if (form.isNotEmpty() && form.sum() == xi.size - 1) {
        val keeper = xi.firstOrNull { it.p == "K" } ?: xi.first()
        val veld = xi.filter { it !== keeper }
        val uit = mutableListOf(listOf(keeper))
        var i = 0
        for (n in form) {
            uit += veld.subList(i, i + n)
            i += n
        }
        return uit
    }
    if (xi.all { it.p.isNotEmpty() }) {
        return listOf("K", "V", "M", "A").map { p -> xi.filter { it.p == p } }.filter { it.isNotEmpty() }
    }
    val keeper = xi.firstOrNull { it.p == "K" } ?: xi.first()
    val rest = xi.filter { it !== keeper }
    return listOf(listOf(keeper), rest.take(4), rest.drop(4).take(4), rest.drop(8))
        .filter { it.isNotEmpty() }
}

@Composable
private fun VeldKaart(m: Wedstrijd, o: Pair<Opstelling, Opstelling>, ev: List<Gebeurtenis>) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    val lijn = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    Kaart(
        titel = "Opstelling",
        onderTitel = listOf(formatieLabel(o.first.formatie), formatieLabel(o.second.formatie))
            .filter { it.isNotEmpty() }
            .takeIf { it.size == 2 }
            ?.let { "${m.home} ${it[0]} · ${m.away} ${it[1]}" },
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.62f)
                .clip(RoundedCornerShape(14.dp))
                .background(sem.goedGroenContainer.copy(alpha = 0.55f)),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val st = Stroke(width = 2.dp.toPx())
                drawRoundRect(lijn, Offset(8f, 8f), Size(w - 16f, h - 16f), CornerRadius(12f), style = st)
                drawLine(lijn, Offset(8f, h / 2), Offset(w - 8f, h / 2), strokeWidth = 2.dp.toPx())
                drawCircle(lijn, radius = w * 0.13f, center = Offset(w / 2, h / 2), style = st)
                drawRect(lijn, Offset(w * 0.25f, 8f), Size(w * 0.5f, h * 0.12f), style = st)
                drawRect(lijn, Offset(w * 0.25f, h - 8f - h * 0.12f), Size(w * 0.5f, h * 0.12f), style = st)
            }
            val breed = maxWidth
            val hoog = maxHeight
            // thuisploeg bovenaan (keeper bovenaan), uitploeg onderaan (keeper onderaan)
            listOf(Triple(o.first, "h", true), Triple(o.second, "a", false)).forEach { (opst, kant, boven) ->
                val club = if (boven) m.home else m.away
                val l = linies(opst)
                l.forEachIndexed { li, spelers ->
                    val yFractie = if (boven) 0.06f + li * (0.40f / maxOf(1, l.size)) else 0.94f - li * (0.40f / maxOf(1, l.size))
                    val rij = spelers.reversed()
                    rij.forEachIndexed { si, s ->
                        val xFractie = (si + 1f) / (rij.size + 1f)
                        val k = kenmerken(ev, kant, s.n)
                        Column(
                            modifier = Modifier
                                .width(70.dp)
                                .offset(x = breed * xFractie - 35.dp, y = hoog * yFractie - 18.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .clickable(enabled = s.n.isNotEmpty(), role = Role.Button) {
                                    nav.open(Pagina.Voetballer(club, s.n))
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (boven) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                    contentColor = if (boven) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.size(26.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(s.nr.ifEmpty { "•" }, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                achternaam(s.n),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (k.goals > 0 || k.geel || k.rood || k.eruit != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    repeat(minOf(k.goals, 3)) { Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(10.dp)) }
                                    if (k.geel) KaartjeVorm(rood = false, klein = true)
                                    if (k.rood) KaartjeVorm(rood = true, klein = true)
                                    if (k.eruit != null) Text("▼${k.eruit}'", style = MaterialTheme.typography.labelSmall, color = sem.liveRood)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun achternaam(n: String): String {
    val w = n.trim().split(Regex("""\s+"""))
    return if (w.size <= 1) n else w.drop(1).joinToString(" ")
}

@Composable
private fun BankKaart(club: String, o: Opstelling, ev: List<Gebeurtenis>, kant: String) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    Kaart(titel = "Bank $club") {
        if (o.bank.isEmpty()) Uitleg("Geen bank bekend.")
        o.bank.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider()
            val k = kenmerken(ev, kant, s.n)
            TikRij(onClick = { nav.open(Pagina.Voetballer(club, s.n)) }) {
                Text(s.nr, Modifier.width(26.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(s.n, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (k.erin != null) MiniChip { Text("▲${k.erin}'", color = sem.goedOpGroenContainer) }
                if (k.goals > 0) MiniChip { Icon(Icons.Rounded.SportsSoccer, null, Modifier.size(12.dp)); if (k.goals > 1) Text("${k.goals}") }
                if (k.geel) KaartjeVorm(rood = false, klein = true)
                if (k.rood) KaartjeVorm(rood = true, klein = true)
            }
        }
    }
}

// ---------- Statistieken ----------

@Composable
private fun StatsLeeg(t: String) {
    Text(
        t,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
    )
}

@Composable
private fun StatistiekenTab(staat: StatsStaat, m: Wedstrijd) {
    when (staat) {
        StatsStaat.Niet -> {
            StatsLeeg("Deze wedstrijd is niet gevonden bij Flashscore.")
            Uitleg("Bron: Flashscore.")
        }
        StatsStaat.Geen -> {
            StatsLeeg("Flashscore heeft (nog) geen statistieken van deze wedstrijd.")
            Uitleg("Bron: Flashscore.")
        }
        is StatsStaat.Wacht -> {
            StatsLeeg(
                "De statistieken zijn er nog niet. " +
                    if (staat.bezig) "Tijdens de wedstrijd komen ze om de 5 minuten binnen." else "Ze worden elk uur bijgewerkt; kijk later nog eens.",
            )
            Uitleg("Bron: Flashscore.")
        }
        is StatsStaat.Ok -> {
            staat.groepen.forEachIndexed { i, (titel, rijen) ->
                Kaart(titel = titel) {
                    if (i == 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { ClubKnop(m.home, grootte = 20.dp, vet = true) }
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { ClubKnop(m.away, grootte = 20.dp, vet = true) }
                        }
                    }
                    rijen.forEach { s -> StatRegel(s.label, s.h, s.a, s.hv, s.av) }
                }
            }
            Uitleg(
                (if (staat.live) "Live: wordt om de 5 minuten bijgewerkt. " else "") +
                    (if (staat.bijgewerkt.isBlank()) "" else staat.bijgewerkt.trim() + " ") + "Bron: Flashscore.",
            )
        }
    }
}

@Composable
private fun StatRegel(label: String, h: String, a: String, hv: Double, av: Double) {
    val totaal = (hv + av).takeIf { it > 0 } ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) {
        contentDescription = "$label: $h tegen $a"
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(h, style = MaterialTheme.typography.labelLarge, fontWeight = if (hv > av) FontWeight.Bold else FontWeight.Normal)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Text(a, style = MaterialTheme.typography.labelLarge, fontWeight = if (av > hv) FontWeight.Bold else FontWeight.Normal)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { (hv / totaal).toFloat() },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .graphicsSpiegel(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            LinearProgressIndicator(
                progress = { (av / totaal).toFloat() },
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp),
                color = MaterialTheme.colorScheme.tertiary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
        }
    }
}

/** Balk van rechts naar links laten groeien (voor de thuisploeg). */
private fun Modifier.graphicsSpiegel(): Modifier = this.graphicsLayer { scaleX = -1f }

// ---------- Video ----------

@Composable
private fun VideoKaart(videos: List<Video>) {
    var spelen by remember { mutableStateOf<Video?>(null) }
    Kaart(titel = "Video") {
        videos.forEach { v ->
            TikRij(onClick = { spelen = v }) {
                Icon(Icons.Rounded.PlayCircle, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(v.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Uitleg(listOf(v.titel, v.duur).filter { it.isNotEmpty() }.joinToString(" · "))
                }
            }
        }
        Uitleg("Video's van Eyecons. Eyecons kan vooraf reclame tonen.")
    }
    spelen?.let { v -> VideoSpeler(v) { spelen = null } }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VideoSpeler(v: Video, sluit: () -> Unit) {
    Dialog(onDismissRequest = sluit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                    IconButton(onClick = sluit) { Icon(Icons.Rounded.Close, contentDescription = "Sluiten") }
                    Text(v.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    val uri = LocalUriHandler.current
                    TextButton(onClick = { runCatching { uri.openUri(v.url) } }) { Text("Open bij Eyecons") }
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            webViewClient = WebViewClient()
                            webChromeClient = WebChromeClient()
                            loadUrl(v.url + "/embed")
                        }
                    },
                    onRelease = { it.destroy() },
                )
                Uitleg(v.titel, Modifier.padding(16.dp))
            }
        }
    }
}
