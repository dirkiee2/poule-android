package nl.tweededivisiepoule.app.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.materialkolor.hct.Hct
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.Citaat
import nl.tweededivisiepoule.app.data.ClubGem
import nl.tweededivisiepoule.app.data.JouwSeizoen
import nl.tweededivisiepoule.app.data.Maat
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SEIZOEN_NAAM
import nl.tweededivisiepoule.app.data.geluk
import nl.tweededivisiepoule.app.data.jouwSeizoen
import nl.tweededivisiepoule.app.data.komma
import nl.tweededivisiepoule.app.data.prijzenId
import nl.tweededivisiepoule.app.data.seizoenBeschikbaar
import nl.tweededivisiepoule.app.data.seizoenClaude
import nl.tweededivisiepoule.app.data.seizoenHelft
import nl.tweededivisiepoule.app.data.seizoenTitel
import nl.tweededivisiepoule.app.data.seizoenVoorThuis
import nl.tweededivisiepoule.app.data.seizoenZin
import nl.tweededivisiepoule.app.data.volgVerslagenMetUitslag

/*
 * "Jouw seizoen" (`openWrapped`/`wrSlides` in de webapp, `SeizoenVerhaal.swift` in de iPhone-app): schermvullende
 * verhalen die vanzelf verder gaan (8 seconden), tikken = verder (links = terug), vasthouden = pauze.
 * Bewust een eigen, uitbundige kleurenset per scherm (zoals in de webapp en op de iPhone). Die kleuren komen uit
 * de HCT-kleurruimte van Material (tint + toon), niet uit vaste kleurcodes.
 */

private const val DUUR_MS = 8_000L

/** Kleuren van één scherm: kleurtint van het begin en eind van het verloop, en van de accentkleur. */
private data class DiaKleur(val van: Double, val naar: Double, val accent: Double)

private fun hct(hue: Double, chroma: Double, tone: Double) = Color(Hct.from(hue, chroma, tone).toInt())

/** Bijna wit en bijna zwart (toon 98 en 8), voor tekst op de kleurvlakken. */
private val Licht = hct(0.0, 0.0, 98.0)
private val Donker = hct(0.0, 0.0, 8.0)

enum class DiaSoort { WELKOM, PUNTEN, TOP3, EXACT, LIEVELING, CLUBS, GELUK, MATEN, CLAUDE, SLOT }

private data class Dia(val nr: Int, val soort: DiaSoort, val kleur: DiaKleur, val woord: String)

private data class Verhaal(val d: JouwSeizoen, val soort: String, val dias: List<Dia>, val claude: Pair<Citaat?, Citaat?>, val zin: String)

private fun PouleState.maakVerhaal(p: String, soort0: String, tot0: Int): Verhaal {
    val beschikbaar = seizoenBeschikbaar()
    val soort = soort0.ifEmpty { beschikbaar?.first ?: "half" }
    val tot = if (tot0 > 0) tot0 else beschikbaar?.second ?: seizoenHelft()
    val g = geluk()
    val d = jouwSeizoen(p, tot, g)
    val dias = mutableListOf<Dia>()
    fun voeg(s: DiaSoort, van: Double, naar: Double, acc: Double, w: String) { dias += Dia(dias.size, s, DiaKleur(van, naar, acc), w) }
    voeg(DiaSoort.WELKOM, 282.0, 300.0, 120.0, naam(p))
    voeg(DiaSoort.PUNTEN, 165.0, 185.0, 95.0, "punten")
    if (d.top3.isNotEmpty()) voeg(DiaSoort.TOP3, 40.0, 10.0, 80.0, "top 3")
    voeg(DiaSoort.EXACT, 60.0, 75.0, 100.0, "raak")
    d.lieveling?.let { voeg(DiaSoort.LIEVELING, 280.0, 245.0, 210.0, it.uitslag) }
    if (d.lief != null && d.hekel != null) voeg(DiaSoort.CLUBS, 150.0, 25.0, 125.0, d.lief.club)
    d.geluk?.let { gl ->
        val woord = if (gl.netto > 0) "geluk" else if (gl.netto < 0) "pech" else "quitte"
        if (gl.netto < 0) voeg(DiaSoort.GELUK, 260.0, 25.0, 20.0, woord) else voeg(DiaSoort.GELUK, 150.0, 215.0, 145.0, woord)
    }
    if (d.tweeling != null || d.tegenpool != null) voeg(DiaSoort.MATEN, 350.0, 295.0, 340.0, "jij & ik")
    val c = seizoenClaude(p, soort)
    if (c.first != null || c.second != null) voeg(DiaSoort.CLAUDE, 305.0, 45.0, 60.0, "gezegd")
    voeg(DiaSoort.SLOT, 282.0, 355.0, 120.0, seizoenTitel(p, tot, g))
    return Verhaal(d, soort, dias, c, seizoenZin(p, soort))
}

private fun Context.minderBeweging(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

private fun Context.schermlezer(): Boolean =
    (getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isTouchExplorationEnabled == true

@Composable
fun SeizoenVerhaal(state: PouleState, p: String, soort: String, tot: Int) {
    val nav = LocalNavigatie.current
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        state.volgSeizoen(prijzenId("half"))
        state.volgSeizoen(prijzenId("eind"))
        state.volgVerslagenMetUitslag()
    }
    val verhaal by produceState<Verhaal?>(
        null,
        p,
        soort,
        tot,
        state.seizoen[prijzenId("half")],
        state.seizoen[prijzenId("eind")],
        state.seizoen.keys.count { it.startsWith("verslag-") },
    ) {
        value = withContext(Dispatchers.Default) { runCatching { state.maakVerhaal(p, soort, tot) }.getOrNull() }
    }
    BackHandler { nav.terug() }
    val v = verhaal
    if (v == null) {
        Box(Modifier.fillMaxSize().background(hct(282.0, 40.0, 15.0)), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Licht)
        }
        return
    }
    var i by remember { mutableIntStateOf(0) }
    var voortgang by remember { mutableFloatStateOf(0f) }
    var pauze by remember { mutableStateOf(false) }
    val minder = remember { context.minderBeweging() }
    val schermlezer = remember { context.schermlezer() }
    val dias = v.dias
    fun stap(d: Int) {
        val n = i + d
        when {
            n < 0 -> voortgang = 0f
            n >= dias.size -> nav.terug()
            else -> {
                i = n
                voortgang = 0f
            }
        }
    }
    // Vanzelf verder na 8 seconden; niet met een schermlezer en niet op het slotscherm
    LaunchedEffect(i) {
        voortgang = 0f
        while (true) {
            delay(50)
            if (pauze || schermlezer) continue
            if (i == dias.lastIndex) {
                voortgang = 1f
                return@LaunchedEffect
            }
            voortgang += 50f / DUUR_MS
            if (voortgang >= 1f) {
                stap(1)
                return@LaunchedEffect
            }
        }
    }
    val dia = dias[i.coerceIn(0, dias.lastIndex)]
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(hct(dia.kleur.van, 48.0, 18.0), hct(dia.kleur.naar, 56.0, 34.0))))
            // tikken: links terug, rechts verder; vasthouden: pauze. Knoppen (Sluiten, Delen) gaan voor.
            // Op het slotscherm alleen de linkerrand (terug), zodat de Deel-knop vrij blijft.
            .pointerInput(i, dias.size) {
                detectTapGestures(
                    onPress = {
                        pauze = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pauze = false
                        }
                    },
                    onTap = { o ->
                        val slot = dias.getOrNull(i)?.soort == DiaSoort.SLOT
                        when {
                            slot && o.x > 64.dp.toPx() -> Unit
                            o.x < size.width / 2f -> stap(-1)
                            else -> stap(1)
                        }
                    },
                )
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Volgende") { stap(1); true },
                    CustomAccessibilityAction("Vorige") { stap(-1); true },
                )
            },
    ) {
        WoordPatroon(dia.woord, beweeg = !minder)
        AnimatedContent(
            targetState = dia,
            transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(200)) },
            label = "dia",
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(start = 24.dp, end = 24.dp, top = 64.dp, bottom = 24.dp),
        ) { d ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                DiaInhoud(state, v, d, hct(d.kleur.accent, 70.0, 88.0), minder)
            }
        }
        if (dia.soort == DiaSoort.SLOT && v.d.plek <= 3 && !minder) Confetti()
        // voortgang en sluiten
        Column(
            Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dias.indices.forEach { k ->
                    val f = if (k < i) 1f else if (k == i) voortgang else 0f
                    Canvas(Modifier.weight(1f).height(3.dp)) {
                        drawRoundRect(Licht.copy(alpha = 0.3f), cornerRadius = CornerRadius(size.height))
                        drawRoundRect(Licht, size = Size(size.width * f, size.height), cornerRadius = CornerRadius(size.height))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(
                    onClick = { nav.terug() },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = Licht.copy(alpha = 0.18f), contentColor = Licht),
                ) { Icon(Icons.Rounded.Close, contentDescription = "Sluiten") }
            }
        }
    }
}

/** Achtergrond: een woord dat zich herhaalt en langzaam schuift. */
@Composable
private fun WoordPatroon(woord: String, beweeg: Boolean) {
    val schuif = if (beweeg) {
        val t = rememberInfiniteTransition(label = "patroon")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Reverse), label = "schuif").value
    } else {
        0f
    }
    val rij = List(8) { woord.uppercase() }.joinToString(" · ")
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(0.dp))
            .semantics { },
    ) {
        Column(
            Modifier
                .rotate(-12f)
                .offset(x = (-200).dp, y = (-40).dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(11) { k ->
                Text(
                    "$rij · $rij",
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    color = Licht.copy(alpha = 0.07f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.offset(x = ((if (k % 2 == 0) -1 else 1) * schuif * 120).dp),
                )
            }
        }
    }
}

/** Getal dat optelt (`wrNum`), eventueel pas na een pauze ("raad eens"). */
@Composable
private fun TelOp(waarde: Int, teken: String = "", vertragingMs: Long = 0, grootte: Int = 96, kleur: Color = Licht) {
    var doel by remember { mutableIntStateOf(0) }
    LaunchedEffect(waarde) {
        delay(vertragingMs + 200)
        doel = kotlin.math.abs(waarde)
    }
    val nu by animateIntAsState(doel, tween(1200), label = "tel")
    Text(
        "$teken$nu",
        fontSize = grootte.sp,
        lineHeight = (grootte * 1.05).sp,
        fontWeight = FontWeight.Black,
        color = kleur,
        modifier = Modifier.semantics { contentDescription = "$teken${kotlin.math.abs(waarde)}" },
    )
}

/** Komt pas na 1,6 seconde tevoorschijn (het antwoord bij "raad eens"). */
@Composable
private fun Onthul(inhoud: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(1_600)
        a.animateTo(1f, tween(500))
    }
    Box(Modifier.alpha(a.value).offset(y = ((1f - a.value) * 12).dp)) { inhoud() }
}

@Composable
private fun Oog(t: String, accent: Color) =
    Text(t.uppercase(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = accent)

@Composable
private fun Kop(t: String) = Text(t, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, color = Licht)

@Composable
private fun Zin(t: String) = Text(t, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Licht)

@Composable
private fun Klein(t: String) = Text(t, style = MaterialTheme.typography.bodyMedium, color = Licht.copy(alpha = 0.85f))

@Composable
private fun Vak(modifier: Modifier = Modifier, inhoud: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Licht.copy(alpha = 0.14f))
            .padding(14.dp),
    ) { inhoud() }
}

@Composable
private fun DiaInhoud(state: PouleState, v: Verhaal, dia: Dia, accent: Color, minder: Boolean) {
    val d = v.d
    val aantal = state.spelers.size
    fun wedstrijd(m: nl.tweededivisiepoule.app.model.Wedstrijd) = "${m.home} – ${m.away}"
    when (dia.soort) {
        DiaSoort.WELKOM -> {
            SpelerAvatar(naam = state.naam(d.p), fotoDataUri = state.foto(d.p), grootte = 120.dp)
            Oog(SEIZOEN_NAAM[v.soort] ?: "Jouw seizoen", accent)
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 40.sp, fontWeight = FontWeight.Black, color = Licht)) { append(state.naam(d.p) + ",\n") }
                    withStyle(SpanStyle(fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = accent)) {
                        append(if (v.soort == "half") "dit was jouw eerste seizoenshelft" else "dit was jouw seizoen")
                    }
                },
                lineHeight = 40.sp,
            )
            Klein("Tot en met ronde ${d.tot}. Tik om verder te gaan, houd vast om te pauzeren.")
        }
        DiaSoort.PUNTEN -> {
            Oog("Je punten", accent)
            TelOp(d.pts, grootte = 104)
            Text(
                buildAnnotatedString {
                    append("Goed voor ")
                    withStyle(SpanStyle(color = accent)) { append("plek ${d.plek}") }
                    append(" van $aantal.")
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Licht,
            )
            if (d.pad.size > 1) {
                PlekLijn(d.pad, aantal, minder)
                Klein("Zo ging je plek per ronde. De lijn bovenin is plek 1.")
            }
        }
        DiaSoort.TOP3 -> {
            Oog("Je beste rondes", accent)
            Kop("Jouw top ${d.top3.size}")
            val mx = (d.top3.maxOfOrNull { it.v } ?: 1).coerceAtLeast(1)
            d.top3.forEachIndexed { k, x ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${k + 1}", fontSize = 28.sp, fontWeight = FontWeight.Black, color = accent, modifier = Modifier.width(30.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Ronde ${x.r}", style = MaterialTheme.typography.titleMedium, color = Licht)
                            if (x.winst) {
                                Box(
                                    Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(hct(85.0, 60.0, 80.0))
                                        .semantics { contentDescription = "rondewinst" },
                                )
                            }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth(x.v.toFloat() / mx)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                    Text("${x.v}", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Licht)
                }
            }
            Klein(
                if (d.winsten > 0) {
                    "Je won ${d.winsten} ${if (d.winsten == 1) "ronde" else "rondes"}. Het gouden bolletje = rondewinst."
                } else {
                    "Een rondewinst zat er nog niet in."
                },
            )
        }
        DiaSoort.EXACT -> {
            Oog("Raad eens…", accent)
            Kop("Hoe vaak had jij de exacte uitslag?")
            Onthul {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TelOp(d.exact, vertragingMs = 1_600)
                        Text("keer", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Licht, modifier = Modifier.padding(bottom = 18.dp))
                    }
                    val t = d.mooiste
                    if (t != null) {
                        val ook = when (t.ook) {
                            0 -> "Alleen jij had hem!"
                            1 -> "Eén ander had hem ook."
                            else -> "${t.ook} anderen hadden hem ook."
                        }
                        Text(
                            buildAnnotatedString {
                                append("Mooiste: ")
                                withStyle(SpanStyle(color = accent)) { append("${wedstrijd(t.m)} ${t.uitslag.first}-${t.uitslag.second}") }
                                append(" in ronde ${t.r}. $ook")
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Licht,
                        )
                    } else {
                        Zin("Volgende keer beter!")
                    }
                }
            }
        }
        DiaSoort.LIEVELING -> d.lieveling?.let { l ->
            Oog("Je lievelingsuitslag", accent)
            Text(l.uitslag, fontSize = 120.sp, lineHeight = 124.sp, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
            Text(
                buildAnnotatedString {
                    append("Je voorspelde hem ")
                    withStyle(SpanStyle(color = accent)) { append("${l.n} keer") }
                    append(".")
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Licht,
            )
            Klein(if (l.raak > 0) "${l.raak} keer werd het ook echt ${l.uitslag}." else "Het werd nog nooit ${l.uitslag}. Volhouden!")
        }
        DiaSoort.CLUBS -> if (d.lief != null && d.hekel != null) {
            Oog("Lieveling en hoofdpijn", accent)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ClubVak("Lieveling", d.lief, accent, Modifier.weight(1f).rotate(-3f))
                ClubVak("Hoofdpijn", d.hekel, accent, Modifier.weight(1f).rotate(3f))
            }
            Klein("Gemiddeld over de wedstrijden van die club (minstens 3).")
        }
        DiaSoort.GELUK -> d.geluk?.let { g ->
            val teken = if (g.netto > 0) "+" else if (g.netto < 0) "−" else ""
            Oog("Geluk of pech?", accent)
            Kop("Late goals, eigen doelpunten en strafschoppen leverden jou…")
            Onthul {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TelOp(g.netto, teken = teken, vertragingMs = 1_600)
                        Text("punten", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Licht, modifier = Modifier.padding(bottom = 18.dp))
                    }
                    Zin(
                        when {
                            g.netto > 0 -> "Gelukzak!"
                            g.netto < 0 -> "Pech! Het zat je niet mee."
                            else -> "Geluk en pech hielden elkaar precies in evenwicht."
                        },
                    )
                    g.groot?.let { b -> Klein("Grootste moment: ${wedstrijd(b.m)} in ronde ${b.r} (${metTekenMin(b.netto)}).") }
                }
            }
        }
        DiaSoort.MATEN -> {
            Oog("Jij en de anderen", accent)
            d.tweeling?.let { MaatVak(state, d.p, "Tweelingziel", it, "${it.zelfde} keer precies dezelfde voorspelling", accent) }
            d.tegenpool?.let {
                val pct = Math.round(it.anders.toDouble() / maxOf(1, it.n) * 100)
                MaatVak(state, d.p, "Tegenpool", it, "in $pct% van de wedstrijden een andere uitkomst", accent)
            }
        }
        DiaSoort.CLAUDE -> {
            Oog("Over jouw seizoen", accent)
            Kop("Uit de terugblikken en voorbeschouwingen")
            v.claude.first?.let { CitaatVak("🔥 Leukste plaagstoot", it, licht = false, Modifier.rotate(-2f)) }
            v.claude.second?.let { CitaatVak("💛 Mooiste compliment", it, licht = true, Modifier.rotate(2f)) }
        }
        DiaSoort.SLOT -> SeizoenSlot(state, d, v.soort, dia.woord, v.zin, accent, dia.kleur)
    }
}

@Composable
private fun ClubVak(label: String, c: ClubGem, accent: Color, modifier: Modifier) {
    Vak(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(c.club, style = MaterialTheme.typography.titleMedium, color = Licht)
            Text("${komma(c.gem)} punten per wedstrijd", style = MaterialTheme.typography.bodyMedium, color = Licht)
        }
    }
}

@Composable
private fun MaatVak(state: PouleState, p: String, label: String, m: Maat, tekst: String, accent: Color) {
    Vak(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.width(92.dp)) {
                SpelerAvatar(naam = state.naam(p), fotoDataUri = state.foto(p), grootte = 52.dp)
                Box(Modifier.offset(x = 40.dp)) { SpelerAvatar(naam = state.naam(m.q), fotoDataUri = state.foto(m.q), grootte = 52.dp) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
                Text(state.wie(m.q), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Licht)
                Text(tekst, style = MaterialTheme.typography.bodyMedium, color = Licht)
            }
        }
    }
}

@Composable
private fun CitaatVak(label: String, c: Citaat, licht: Boolean, modifier: Modifier) {
    val tekst = if (licht) Donker else Licht
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (licht) Licht.copy(alpha = 0.92f) else Donker.copy(alpha = 0.3f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = tekst)
        Text("“${c.t}”", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = tekst)
        Text(
            "${if (c.bron == "voorbeschouwing") "Voorbeschouwing" else "Terugblik"} ronde ${c.r}",
            style = MaterialTheme.typography.labelSmall,
            color = tekst.copy(alpha = 0.75f),
        )
    }
}

/** Lijntje met je plek per ronde (1 = boven), tekent zichzelf. */
@Composable
private fun PlekLijn(pad: List<Int>, aantal: Int, minder: Boolean) {
    val deel = remember { Animatable(if (minder) 1f else 0f) }
    LaunchedEffect(Unit) { deel.animateTo(1f, tween(1_400)) }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .semantics { contentDescription = "Plek per ronde: " + pad.joinToString(", ") },
    ) {
        fun x(k: Int) = k * (size.width - 20f) / maxOf(1, pad.size - 1) + 10f
        fun y(r: Int) = (r - 1) * (size.height - 24f) / maxOf(1, aantal - 1) + 12f
        drawLine(Licht.copy(alpha = 0.3f), Offset(10f, 12f), Offset(size.width - 10f, 12f), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
        val lijn = Path()
        pad.forEachIndexed { k, r -> if (k == 0) lijn.moveTo(x(k), y(r)) else lijn.lineTo(x(k), y(r)) }
        val meet = PathMeasure()
        meet.setPath(lijn, false)
        val stuk = Path()
        meet.getSegment(0f, meet.length * deel.value, stuk, true)
        drawPath(stuk, Licht, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (deel.value >= 1f) drawCircle(Licht, 8.dp.toPx(), Offset(x(pad.lastIndex), y(pad.last())))
    }
}

/** Slotscherm: titel, de vier cijfers, de zin van Claude en delen als plaatje (`wrCanvas`). */
@Composable
private fun SeizoenSlot(state: PouleState, d: JouwSeizoen, soort: String, titel: String, zin: String, accent: Color, kleur: DiaKleur) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val laag = rememberGraphicsLayer()
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Oog(SEIZOEN_NAAM[soort] ?: "Jouw seizoen", accent)
        // Dit blok wordt ook het plaatje om te delen (met eigen achtergrond)
        Box(
            Modifier
                .drawWithContent {
                    laag.record { this@drawWithContent.drawContent() } // check-material: ignore=email
                    drawLayer(laag)
                }
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(hct(kleur.van, 48.0, 18.0), hct(kleur.naar, 56.0, 34.0))))
                .padding(4.dp),
        ) {
            SeizoenSamenvatting(state, d, titel, zin, accent)
        }
        Button(
            onClick = {
                scope.launch {
                    runCatching {
                        val bmp = laag.toImageBitmap().asAndroidBitmap()
                        val map = File(context.cacheDir, "delen").apply { mkdirs() }
                        val bestand = File(map, "jouw-seizoen.png")
                        withContext(Dispatchers.IO) { bestand.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".bestanden", bestand)
                        val stuur = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(stuur, SEIZOEN_NAAM[soort] ?: "Jouw seizoen"))
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Licht, contentColor = Donker),
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Delen")
        }
    }
}

@Composable
private fun SeizoenSamenvatting(state: PouleState, d: JouwSeizoen, titel: String, zin: String, accent: Color) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Licht.copy(alpha = 0.14f))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SpelerAvatar(naam = state.naam(d.p), fotoDataUri = state.foto(d.p), grootte = 56.dp)
            Column {
                Text(state.naam(d.p), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Licht, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(titel, style = MaterialTheme.typography.titleMedium, color = accent)
            }
        }
        listOf(listOf("${d.pts}" to "punten", "${d.plek}e" to "plek"), listOf("${d.exact}" to "exact", "${d.beste?.v ?: 0}" to "beste ronde")).forEach { rij ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rij.forEach { (w, onder) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                        Text(w, fontSize = 32.sp, fontWeight = FontWeight.Black, color = Licht)
                        Text(onder, style = MaterialTheme.typography.bodyMedium, color = Licht.copy(alpha = 0.8f))
                    }
                }
            }
        }
        if (zin.isNotEmpty()) {
            Text("“$zin”", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic, color = Licht)
        }
    }
}

/** Confetti voor de top 3 (niet bij "minder beweging"). */
@Composable
private fun Confetti() {
    val val0 = remember { Animatable(0f) }
    LaunchedEffect(Unit) { val0.animateTo(1f, tween(3_200, easing = LinearEasing)) }
    val kleuren = listOf(hct(90.0, 70.0, 85.0), hct(350.0, 60.0, 75.0), hct(140.0, 60.0, 80.0), hct(50.0, 70.0, 75.0), hct(210.0, 50.0, 85.0), Licht)
    Canvas(Modifier.fillMaxSize()) {
        repeat(36) { k ->
            val start = (k % 9) * 0.08f
            val f = ((val0.value - start) / (1f - start)).coerceIn(0f, 1f)
            if (f <= 0f || f >= 1f) return@repeat
            val x = ((k * 37) % 100) / 100f * size.width
            val y = -40f + f * (size.height + 80f)
            rotate(((k * 53) % 360) + f * 540f, Offset(x, y)) {
                drawRoundRect(kleuren[k % kleuren.size], Offset(x - 4.dp.toPx(), y - 7.dp.toPx()), Size(8.dp.toPx(), 14.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
        }
    }
}

/** Kaart op Thuis (`homeWrapped`): opvallende verhaal-kaart met kleurverloop. */
@Composable
fun SeizoenKaart(state: PouleState) {
    val a = state.seizoenVoorThuis() ?: return
    val nav = LocalNavigatie.current
    val accent = hct(120.0, 70.0, 88.0)
    Surface(
        onClick = { nav.open(Pagina.Seizoen(state.ik, a.first, a.second)) },
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(hct(282.0, 40.0, 18.0), hct(300.0, 60.0, 32.0))))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SpelerAvatar(naam = state.naam(state.ik), fotoDataUri = state.foto(state.ik), grootte = 48.dp, isIk = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Text(
                        if (a.first == "eind") "Het seizoen zit erop" else "Halverwege het seizoen",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }
                Text(SEIZOEN_NAAM[a.first] ?: "Jouw seizoen", style = MaterialTheme.typography.titleMedium, color = Licht)
                Text(
                    "Je punten, je beste ronde, je geluk en je tweelingziel in de poule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Licht.copy(alpha = 0.84f),
                )
            }
        }
    }
}
