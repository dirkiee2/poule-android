package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.tweededivisiepoule.app.data.CompactRegel
import nl.tweededivisiepoule.app.data.JouwBlok
import nl.tweededivisiepoule.app.data.NieuwsBericht
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Prijs
import nl.tweededivisiepoule.app.data.Prijzen
import nl.tweededivisiepoule.app.data.Tekst
import nl.tweededivisiepoule.app.data.TerugblikBlok
import nl.tweededivisiepoule.app.data.compactVerslag
import nl.tweededivisiepoule.app.data.heeftVerslag
import nl.tweededivisiepoule.app.data.jouwRonde
import nl.tweededivisiepoule.app.data.nieuws
import nl.tweededivisiepoule.app.data.plekken
import nl.tweededivisiepoule.app.data.prijzen
import nl.tweededivisiepoule.app.data.prijzenId
import nl.tweededivisiepoule.app.data.samenvatting
import nl.tweededivisiepoule.app.data.tekst
import nl.tweededivisiepoule.app.data.terugblikId
import nl.tweededivisiepoule.app.data.videoId
import nl.tweededivisiepoule.app.data.videos
import nl.tweededivisiepoule.app.data.verslagId
import nl.tweededivisiepoule.app.data.voorbeschouwingId
import nl.tweededivisiepoule.app.data.wanneer
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/** "Jij" voor jezelf, anders de (bij)naam. */
fun PouleState.wie(p: String): String = if (p == ik) "Jij" else naam(p)

private fun streep(score: String): String = score.replace("-", "–")

// MARK: - Terugblik en voorbeschouwing

/** Kaart op Thuis en onderaan Ronde: titel, begin van de inleiding en "Lees verder". */
@Composable
fun TekstKaart(soort: String, r: Int, tekst: Tekst, lees: () -> Unit) {
    Kaart(modifier = Modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = lees)) {
        Bovenkop("$soort · ronde $r")
        Text(tekst.titel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        tekst.inleiding.firstOrNull()?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Lees verder", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun TerugblikInhoud(state: PouleState, r: Int) = TekstInhoud(state, r, terugblik = true)

@Composable
fun VoorbeschouwingInhoud(state: PouleState, r: Int) = TekstInhoud(state, r, terugblik = false)

/** Terugblik of voorbeschouwing in een venster, met blokken tussen de alinea's en een kaart per wedstrijd. */
@Composable
private fun TekstInhoud(state: PouleState, r: Int, terugblik: Boolean) {
    val id = if (terugblik) terugblikId(r) else voorbeschouwingId(r)
    LaunchedEffect(id) {
        state.volgSeizoen(id)
        if (terugblik) {
            state.volgSeizoen(verslagId(r))
            state.volgSeizoen(videoId(r))
        }
    }
    val t = state.tekst(id)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Bovenkop("${if (terugblik) "Terugblik" else "Voorbeschouwing"} · ronde $r")
        if (t == null) {
            Uitleg(if (terugblik) "Er is nog geen terugblik voor deze ronde." else "Er is nog geen voorbeschouwing voor deze ronde.")
            return@Column
        }
        Text(t.titel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        t.inleiding.forEachIndexed { i, alinea ->
            Text(alinea, style = MaterialTheme.typography.bodyLarge)
            // blokken na deze alinea (een te hoog nummer komt na de laatste)
            t.blokken.filter { it.na == i || (i == t.inleiding.lastIndex && it.na > i) }.forEach { b ->
                TerugblikBlokWeergave(state, r, b)
            }
        }
        if (t.poule.isNotEmpty()) {
            Kaart(titel = "In de poule") {
                t.poule.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        Text("De wedstrijden", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        state.wedstrijden(r)
            .filter { t.wedstrijden[it.id] != null || (terugblik && parseScore(it.result) != null) }
            .forEach { m -> TekstWedstrijdKaart(state, r, m, t.wedstrijden[m.id]?.titel, t.wedstrijden[m.id]?.tekst, terugblik) }
        Uitleg(
            if (terugblik) {
                "Geschreven door Claude (AI). Er kan een foutje in staan."
            } else {
                "Geschreven door Claude (AI). Claude voorspelt bewust geen uitslagen. Er kan een foutje in staan."
            },
        )
    }
}

@Composable
private fun TekstWedstrijdKaart(
    state: PouleState,
    r: Int,
    m: Wedstrijd,
    titel: String?,
    tekst: String?,
    terugblik: Boolean,
) {
    val nav = LocalNavigatie.current
    val stand = parseScore(m.result)
    val regels = if (terugblik) state.compactVerslag(r, m) else emptyList()
    Kaart {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { ClubKnop(m.home, vet = true) }
            Text(
                if (stand != null) "${stand.first}–${stand.second}" else "${Tijd.datumKort(m.date)} ${m.time.ifEmpty { Tijd.STANDAARD_AFTRAP }}",
                style = if (stand != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { ClubKnop(m.away, vet = true) }
        }
        if (m.isWvdD) MiniChip { Text("Wedstrijd van de Dag", style = MaterialTheme.typography.labelMedium) }
        if (!titel.isNullOrBlank()) Text(titel, style = MaterialTheme.typography.titleMedium)
        if (!tekst.isNullOrBlank()) Text(tekst, style = MaterialTheme.typography.bodyMedium)
        if (regels.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            regels.forEach { CompacteRegel(it) }
        }
        if (terugblik && state.heeftVerslag(r, m)) {
            val video = state.videos(r, m).isNotEmpty()
            Surface(
                onClick = { nav.toon(Venster.Verslag(r, m.id)) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Article, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Wedstrijdverslag", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (video) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Video", style = MaterialTheme.typography.labelMedium)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}

/** Doelpunt of rode kaart met tussenstand (compact verslag). */
@Composable
fun CompacteRegel(c: CompactRegel) {
    val nav = LocalNavigatie.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (c.speler.isNotEmpty()) Modifier.clickable { nav.open(Pagina.Voetballer(c.club, c.speler)) } else Modifier)
            .padding(vertical = 3.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            c.minuut,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.width(44.dp),
        )
        ClubEmbleem(club = c.club, grootte = 20.dp)
        when (c.soort) {
            "rood" -> KaartjeVorm(rood = true, klein = true)
            "geelrood" -> Row { KaartjeVorm(rood = false, klein = true); KaartjeVorm(rood = true, klein = true) }
        }
        Column(Modifier.weight(1f)) {
            Text(c.speler.ifEmpty { "–" }, style = MaterialTheme.typography.bodyMedium)
            val extra = when (c.soort) {
                "pen" -> "strafschop"
                "eigen" -> "eigen doelpunt"
                else -> null
            }
            if (extra != null) {
                Text(extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (c.stand.isNotEmpty()) Text(c.stand, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

/** Eén blok tussen de alinea's van de terugblik. Een blok zonder bruikbare gegevens tekent niets. */
@Composable
fun TerugblikBlokWeergave(state: PouleState, r: Int, b: TerugblikBlok) {
    val nav = LocalNavigatie.current
    when (b.soort) {
        TerugblikBlok.Soort.WEDSTRIJD -> {
            val m = state.wedstrijden(r).firstOrNull { it.id == b.wedstrijd && parseScore(it.result) != null } ?: return
            BlokKaart(b.tekst) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) { ClubKnop(m.home, vet = true) }
                    Text(streep(m.result), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { ClubKnop(m.away, vet = true) }
                }
                val ex = b.exact.filter { it in state.spelers }
                if (ex.isEmpty()) {
                    Uitleg("Niemand had hem exact goed.")
                } else {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Exact goed:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ex.forEach { p -> DeelnemerChip(state, p) }
                    }
                }
            }
        }
        TerugblikBlok.Soort.STAND -> if (b.rijen.isNotEmpty()) {
            BlokKaart(b.tekst) {
                BlokTabel(state, "Competitiestand na ronde $r", b.rijen, clubs = true, uitgelicht = b.club) {
                    nav.open(Pagina.Club(it))
                }
            }
        }
        TerugblikBlok.Soort.KLASSEMENT -> {
            val rijen = b.rijen.filter { it.naam in state.spelers }
            if (rijen.isNotEmpty()) {
                BlokKaart(b.tekst) {
                    BlokTabel(state, "Klassement van de poule na ronde $r", rijen, clubs = false, uitgelicht = state.ik) {
                        nav.open(Pagina.Deelnemer(it))
                    }
                }
            }
        }
        TerugblikBlok.Soort.VERLOOP -> VerloopKaart(state, r)
        TerugblikBlok.Soort.CIJFER -> b.getal?.let { g ->
            BlokKaart(b.tekst) { GrootCijfer("$g", b.label) }
        }
    }
}

@Composable
private fun BlokKaart(bijschrift: String, inhoud: @Composable () -> Unit) {
    Kaart {
        inhoud()
        if (bijschrift.isNotEmpty()) {
            Text(bijschrift, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GrootCijfer(getal: String, label: String, kleur: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Text(getal, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = kleur, maxLines = 1)
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun DeelnemerChip(state: PouleState, p: String) {
    val nav = LocalNavigatie.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button) { nav.open(Pagina.Deelnemer(p)) }
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 22.dp, isIk = p == state.ik)
        Text(state.wie(p), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BlokTabel(
    state: PouleState,
    titel: String,
    rijen: List<TerugblikBlok.Rij>,
    clubs: Boolean,
    uitgelicht: String,
    open: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(titel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        rijen.forEach { r ->
            val licht = r.naam == uitgelicht
            Surface(
                onClick = { open(r.naam) },
                shape = MaterialTheme.shapes.small,
                color = if (licht) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "${r.plek}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(24.dp),
                    )
                    Beweging(r.plek, r.was)
                    if (clubs) {
                        ClubEmbleem(club = r.naam, grootte = 22.dp)
                    } else {
                        SpelerAvatar(naam = state.naam(r.naam), fotoDataUri = state.foto(r.naam), grootte = 22.dp, isIk = r.naam == state.ik)
                    }
                    Text(
                        if (clubs) r.naam else state.wie(r.naam),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (clubs) "${r.gespeeld}" else "+${r.ronde}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${r.punten}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.widthIn(min = 30.dp),
                    )
                }
            }
        }
    }
}

/** ▲2 / ▼1 naast een plek; leeg vak als er niets veranderde. */
@Composable
fun Beweging(plek: Int, was: Int?) {
    val sem = LocalPouleKleuren.current
    Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
        if (was != null && was != plek) {
            val op = plek < was
            val verschil = kotlin.math.abs(was - plek)
            Surface(
                shape = CircleShape,
                color = if (op) sem.goedGroenContainer else MaterialTheme.colorScheme.errorContainer,
                contentColor = if (op) sem.goedOpGroenContainer else MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.semantics {
                    contentDescription = if (op) "$verschil plekken gestegen" else "$verschil plekken gezakt"
                },
            ) {
                Text(
                    "${if (op) "▲" else "▼"}$verschil",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

// MARK: - Vorige ronde

@Composable
fun VorigeRondeKaart(state: PouleState) {
    val r = state.laatsteAfgeslotenRonde()
    if (r <= 0) return
    val nav = LocalNavigatie.current
    val s = state.samenvatting(r)
    val mijn = s.punten.firstOrNull { it.first == state.ik }
    val sem = LocalPouleKleuren.current
    Kaart {
        Bovenkop("Vorige ronde · ronde $r")
        if (s.winnaars.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(sem.goud),
                )
                val namen = s.winnaars.joinToString(" en ") { state.wie(it) }
                Text(
                    "$namen ${if (s.winnaars.size > 1) "winnen" else "wint"} met ${s.top} punten",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (mijn != null) {
            val plek = s.punten.count { it.second > mijn.second } + 1
            Text(
                "Jij haalde ${mijn.second} punten${if (mijn.second > 0) " (${plek}e van de ronde)" else ""}.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        besteTekst(state, s)?.let { Uitleg(it) }
        TextButton(onClick = { nav.ronde(r) }, contentPadding = ButtonDefaults.TextButtonContentPadding) {
            Text("Bekijk ronde")
        }
    }
}

private fun besteTekst(state: PouleState, s: nl.tweededivisiepoule.app.data.RondeSamenvatting): String? {
    if (s.beste.isEmpty()) return null
    // de wedstrijd waar de beste voorspelling door de minste mensen werd gedaan
    val groep = s.beste.groupBy { it.m.id }.values.minByOrNull { it.size } ?: return null
    val eerste = groep.first()
    val wie = groep.map { if (it.p == state.ik) "jij" else state.naam(it.p) }
    val lijst = when {
        wie.size > 3 -> wie.take(3).joinToString(", ") + " en nog ${wie.size - 3}"
        wie.size > 1 -> wie.dropLast(1).joinToString(", ") + " en " + wie.last()
        else -> wie[0]
    }
    return "Beste voorspelling: ${eerste.score} bij ${eerste.m.home} – ${eerste.m.away} (${eerste.pts} punten), van $lijst."
}

// MARK: - Jouw ronde

/** Kaart "Jouw ronde": kop + blokken die Claude per deelnemer koos. Elk blok tekent de app zelf. */
@Composable
fun JouwRondeKaart(state: PouleState, r: Int) {
    val k = state.jouwRonde(r, state.ik) ?: return
    Kaart {
        Bovenkop("Jouw ronde · ronde $r")
        Text(k.kop, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            k.blokken.forEach { JouwBlokWeergave(state, r, it) }
        }
    }
}

@Composable
private fun JouwBlokWeergave(state: PouleState, r: Int, b: JouwBlok) {
    val sem = LocalPouleKleuren.current
    val toonKleur = when (b.toon) {
        JouwBlok.Toon.POSITIEF -> sem.goedOpGroenContainer
        JouwBlok.Toon.NEGATIEF -> MaterialTheme.colorScheme.error
        JouwBlok.Toon.NEUTRAAL -> MaterialTheme.colorScheme.primary
    }
    val bijschrift: @Composable () -> Unit = {
        if (b.tekst.isNotEmpty()) {
            Text(b.tekst, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (b.soort) {
        JouwBlok.Soort.TEKST -> Text(b.tekst, style = MaterialTheme.typography.bodyLarge)
        JouwBlok.Soort.CITAAT -> Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(Modifier.height(IntrinsicSize.Min).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(toonKleur),
                )
                Text(b.tekst, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium)
            }
        }
        JouwBlok.Soort.CIJFER -> GrootCijfer("${b.getal ?: 0}", b.label, toonKleur)
        JouwBlok.Soort.WEDSTRIJD -> {
            val m = state.wedstrijden(r).firstOrNull { it.id == b.wedstrijd } ?: return
            val v = state.voorspelling(r, state.ik)?.scores?.get(m.id)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            ClubKnop(m.home)
                            ClubKnop(m.away)
                        }
                        Text(streep(m.result), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Jij", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            parseScore(v)?.let { "${it.first}–${it.second}" } ?: "niet ingevuld",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        state.punten(r, m, state.ik, liveMee = false)?.let { PuntenPil(it) }
                    }
                    bijschrift()
                }
            }
        }
        JouwBlok.Soort.STAND -> {
            val l = state.plekken(state.ik, r)
            val nu = l.lastOrNull()?.second
            val was = l.dropLast(1).lastOrNull()?.second
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { GrootCijfer(nu?.let { "${it}e" } ?: "–", "in het klassement") }
                    if (nu != null) Beweging(nu, was)
                }
                bijschrift()
            }
        }
        JouwBlok.Soort.VERLOOP -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Jouw plek per ronde", style = MaterialTheme.typography.titleSmall)
            PlekGrafiek(state.plekken(state.ik, r), state.spelers.size, r)
            bijschrift()
        }
        JouwBlok.Soort.DUEL -> {
            val q = b.speler.takeIf { it in state.spelers } ?: return
            val a = state.rondePunten(r, state.ik, liveMee = false)
            val c = state.rondePunten(r, q, liveMee = false)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DuelKant(state, state.ik, a, a > c, Modifier.weight(1f))
                        Text("vs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DuelKant(state, q, c, c > a, Modifier.weight(1f))
                    }
                    bijschrift()
                }
            }
        }
    }
}

@Composable
private fun DuelKant(state: PouleState, p: String, pts: Int, wint: Boolean, modifier: Modifier) {
    val nav = LocalNavigatie.current
    val sem = LocalPouleKleuren.current
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button) { nav.open(Pagina.Deelnemer(p)) }
            .semantics(mergeDescendants = true) { contentDescription = "${state.wie(p)}: $pts punten" }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 40.dp, isIk = p == state.ik)
        Text(state.wie(p), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "$pts",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = if (wint) sem.goedOpGroenContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Lijntje met de plek per ronde (1 bovenaan). */
@Composable
fun PlekGrafiek(punten: List<Pair<Int, Int>>, aantal: Int, uitgelicht: Int) {
    if (punten.isEmpty()) return
    val lijn = MaterialTheme.colorScheme.primary
    val raster = MaterialTheme.colorScheme.outlineVariant
    val n = maxOf(aantal, 2)
    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.height(120.dp).padding(end = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$n", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(
            Modifier
                .weight(1f)
                .height(120.dp)
                .semantics { contentDescription = "Jouw plek per ronde, nu ${punten.last().second}e" },
        ) {
            val minR = punten.first().first
            val maxR = maxOf(punten.last().first, minR + 1)
            fun x(r: Int) = (r - minR).toFloat() / (maxR - minR) * (size.width - 12f) + 6f
            fun y(p: Int) = (p - 1).toFloat() / (n - 1) * (size.height - 12f) + 6f
            drawLine(raster, Offset(0f, y(1)), Offset(size.width, y(1)), strokeWidth = 1f)
            drawLine(raster, Offset(0f, y(n)), Offset(size.width, y(n)), strokeWidth = 1f)
            val pad = Path()
            punten.forEachIndexed { i, (r, p) -> if (i == 0) pad.moveTo(x(r), y(p)) else pad.lineTo(x(r), y(p)) }
            drawPath(pad, lijn, style = Stroke(width = 3.dp.toPx()))
            punten.forEach { (r, p) ->
                drawCircle(lijn, radius = if (r == uitgelicht) 5.dp.toPx() else 2.5.dp.toPx(), center = Offset(x(r), y(p)))
            }
        }
    }
}

// MARK: - Nieuws

/** Nieuwskaart op Thuis: de vier nieuwste berichten en "Alle nieuws". */
@Composable
fun NieuwsKaart(state: PouleState) {
    val l = state.nieuws()
    if (l.isEmpty()) return
    val nav = LocalNavigatie.current
    Kaart(titel = "Nieuws", rechtsBoven = { TextButton(onClick = { nav.toon(Venster.NieuwsLijst) }) { Text("Alle nieuws") } }) {
        l.take(4).forEachIndexed { i, x ->
            NieuwsRegel(state, x)
            if (i < minOf(4, l.size) - 1) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Nieuws in de clubpagina: de vijf nieuwste berichten over die club. */
@Composable
fun ClubNieuwsKaart(state: PouleState, club: String) {
    LaunchedEffect(Unit) { state.volgSeizoen(nl.tweededivisiepoule.app.data.NIEUWS_ID) }
    val l = state.nieuws(club).take(5)
    if (l.isEmpty()) return
    Kaart(titel = "Nieuws") {
        l.forEachIndexed { i, x ->
            NieuwsRegel(state, x)
            if (i < l.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun NieuwsRegel(state: PouleState, x: NieuwsBericht) {
    val nav = LocalNavigatie.current
    TikRij(onClick = { nav.toon(Venster.Nieuws(x.id)) }) {
        NieuwsLogos(x.clubs)
        Column(Modifier.weight(1f)) {
            Text(x.kop, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${x.bron} · ${wanneer(x.at, state.tikMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Clubrondjes van het bericht (hooguit twee), anders een krantje. */
@Composable
private fun NieuwsLogos(clubs: List<String>) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        val c = clubs.take(2)
        when (c.size) {
            0 -> Icon(Icons.Rounded.Newspaper, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            1 -> ClubEmbleem(club = c[0], grootte = 34.dp)
            else -> Box(Modifier.size(40.dp)) {
                ClubEmbleem(club = c[0], grootte = 26.dp)
                Box(Modifier.offset(x = 14.dp, y = 14.dp)) { ClubEmbleem(club = c[1], grootte = 26.dp) }
            }
        }
    }
}

/** Eén bericht: kop, clubs, samenvatting en de link naar het artikel. */
@Composable
fun NieuwsInhoud(state: PouleState, id: String) {
    val x = state.nieuws().firstOrNull { it.id == id }
    val uri = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (x == null) {
            Uitleg("Dit bericht staat er niet meer.")
            return@Column
        }
        Text(
            "${x.bron} · ${wanneer(x.at, state.tikMs)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(x.kop, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (x.clubs.isNotEmpty()) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                x.clubs.forEach { c ->
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        ClubKnop(c, grootte = 18.dp, vet = true, modifier = Modifier.padding(horizontal = 10.dp))
                    }
                }
            }
        }
        x.samenvatting.lines().filter { it.isNotBlank() }.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        if (x.url.startsWith("https://")) {
            OutlinedButton(onClick = { runCatching { uri.openUri(x.url) } }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Lees verder bij ${x.bron}")
            }
        }
        Uitleg(
            "Samenvatting in eigen woorden door Claude (AI), op basis van het artikel van ${x.bron}. " +
                "Er kan een foutje in staan; het artikel zelf is leidend.",
        )
    }
}

/** Alle nieuws, te filteren op club. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NieuwsLijstInhoud(state: PouleState) {
    var filter by rememberSaveable { mutableStateOf("") }
    val alle = state.nieuws()
    val fav = state.profielen[state.ik]?.fav.orEmpty()
    val clubs = alle.flatMap { it.clubs }.distinct().sortedBy { it.lowercase() }
    val rijen = if (filter.isEmpty()) alle else state.nieuws(filter)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Nieuws", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = filter.isEmpty(), onClick = { filter = "" }, label = { Text("Alles") })
            if (fav.isNotEmpty() && fav in clubs) {
                FilterChip(selected = filter == fav, onClick = { filter = fav }, label = { Text("Mijn club") })
            }
            clubs.filter { it != fav }.forEach { c ->
                FilterChip(selected = filter == c, onClick = { filter = c }, label = { Text(c) })
            }
        }
        if (rijen.isEmpty()) Uitleg("Nog geen nieuws over deze club.")
        rijen.forEach { NieuwsRegel(state, it) }
        Uitleg("Van de regionale omroepen en VI.nl, elk uur bijgewerkt. Samenvattingen door Claude (AI).")
    }
}

// MARK: - Seizoensprijzen

@Composable
fun PrijzenKaart(state: PouleState, pz: Prijzen) {
    val nav = LocalNavigatie.current
    val mijn = pz.prijzen.filter { state.ik in it.winnaars }.map { it.naam }
    Kaart(modifier = Modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { nav.toon(Venster.Prijzen(pz.soort)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
            Text(pz.naam, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
        }
        Text(pz.titel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (mijn.isNotEmpty()) {
            Text("Jij wint: ${mijn.joinToString(", ")}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        } else {
            pz.inleiding.firstOrNull()?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        Text("Bekijk de prijzen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun PrijzenInhoud(state: PouleState, soort: String) {
    LaunchedEffect(soort) { state.volgSeizoen(prijzenId(soort)) }
    val pz = state.prijzen(soort)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Bovenkop(if (soort == "eind") "Eindprijzen" else "Prijzen halverwege")
        if (pz == null) {
            Uitleg("De prijzen zijn er nog niet.")
            return@Column
        }
        Text(pz.titel, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        pz.inleiding.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
        Text("De prijzen", style = MaterialTheme.typography.titleMedium)
        pz.prijzen.forEach { PrijsKaart(state, it) }
        Uitleg("Wie een prijs wint, is uitgerekend met alle voorspellingen t/m ronde ${pz.upto}. De teksten zijn geschreven door Claude (AI).")
    }
}

@Composable
private fun PrijsKaart(state: PouleState, z: Prijs) {
    val mijn = state.ik in z.winnaars
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (mijn) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (mijn) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🏆", fontSize = 22.sp)
                Column {
                    Text(z.naam, style = MaterialTheme.typography.titleMedium)
                    if (z.uitleg.isNotEmpty()) Text(z.uitleg, style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(z.winnaars.joinToString(", ") { state.wie(it) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                if (z.waarde.isNotEmpty()) MiniChip { Text(z.waarde, style = MaterialTheme.typography.labelMedium) }
            }
            if (z.tekst.isNotEmpty()) Text(z.tekst, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
