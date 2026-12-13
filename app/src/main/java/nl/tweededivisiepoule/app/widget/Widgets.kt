package nl.tweededivisiepoule.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.compose.ui.unit.DpSize
import androidx.glance.text.TextAlign
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.datastore.preferences.core.Preferences
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import nl.tweededivisiepoule.app.MainActivity
import nl.tweededivisiepoule.app.data.WidgetGegevens
import nl.tweededivisiepoule.app.data.WidgetWedstrijd
import nl.tweededivisiepoule.app.model.Tijd

/*
 * Widgets op het startscherm (Jetpack Glance), in de kleuren van de telefoon (Material You via GlanceTheme).
 * Ze lezen alleen wat de app de laatste keer heeft bewaard (WidgetOpslag); tikken opent de app op de juiste plek.
 */

private fun openApp(context: Context, link: String) =
    actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse(link))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )

/** Over hoe lang, in gewone woorden: "nog 25 min", "nog 3 uur", "morgen 14:30", "za 17 okt 14:30". */
fun hoeLang(ms: Long, nu: Long): String {
    val d = ms - nu
    return when {
        d <= 0 -> "begonnen"
        d < 60 * 60_000L -> "nog ${maxOf(1, d / 60_000L)} min"
        d < 12 * 3_600_000L -> "nog ${(d + 30 * 60_000L) / 3_600_000L} uur"
        Tijd.dag(ms) == Tijd.dag(nu + 86_400_000L) -> "morgen ${Tijd.klok(ms)}"
        Tijd.dag(ms) == Tijd.dag(nu) -> "vandaag ${Tijd.klok(ms)}"
        else -> "${Tijd.datumKort(Tijd.dag(ms))} ${Tijd.klok(ms)}"
    }
}

@Composable
private fun Kaart(context: Context, link: String, inhoud: @Composable ColumnScope.() -> Unit) {
    GlanceTheme {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(24.dp)
                .padding(14.dp)
                .clickable(openApp(context, link)),
        ) { inhoud() }
    }
}

@Composable
private fun Kop(tekst: String) = Text(
    tekst,
    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
    maxLines = 1,
)

@Composable
private fun Groot(tekst: String) = Text(
    tekst,
    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold),
    maxLines = 1,
)

@Composable
private fun Gewoon(tekst: String, vet: Boolean = false) = Text(
    tekst,
    style = TextStyle(
        color = GlanceTheme.colors.onSurface,
        fontSize = 14.sp,
        fontWeight = if (vet) FontWeight.Medium else FontWeight.Normal,
    ),
    maxLines = 2,
)

@Composable
private fun Klein(tekst: String) = Text(
    tekst,
    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
    maxLines = 2,
)

@Composable
private fun Leeg(context: Context) = Kaart(context, "poule://thuis") {
    Kop("TWEEDE DIVISIE POULE")
    Spacer(GlanceModifier.height(6.dp))
    Klein("Open de app om in te loggen")
}

private val SMAL = DpSize(110.dp, 110.dp)
private val BREED = DpSize(250.dp, 110.dp)

/** "Op slot over 2 dagen", zoals de iPhone-widget. */
fun opSlotTekst(ms: Long, nu: Long): String = "Op slot " + Tijd.nogTekst(ms - nu).replaceFirst("nog ", "over ")

private val dagUur = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.forLanguageTag("nl-NL"))

/** Korte status van een wedstrijd: "67'", "Rust", "Afgelopen", "Uitslag", "za 14:30". */
fun wvddStatus(w: WidgetWedstrijd, nu: Long): String = when (w.status) {
    "bezig" -> w.minuut.ifEmpty { "Bezig" }
    "rust" -> "Rust"
    "klaar" -> "Afgelopen"
    "uitslag" -> "Uitslag"
    else -> Instant.ofEpochMilli(w.aftrap).atZone(ZoneId.of("Europe/Amsterdam")).format(dagUur)
}

/** "1–0", of de aftrap ("14:30") zolang er geen stand is. */
private fun standTekst(w: WidgetWedstrijd) = w.stand?.replace("-", "–") ?: Tijd.klok(w.aftrap)

// ---------- Volgende ronde ----------

@Composable
fun VolgendeRondeInhoud(context: Context, g: WidgetGegevens, nu: Long, breed: Boolean = false) =
    Kaart(context, "poule://ronde?r=${g.ronde}") {
        val aftrap = g.volgendeAftrap?.takeIf { it > nu }
        Kop("VOLGENDE RONDE")
        if (aftrap == null) {
            Text(
                if (g.volgendeAftrap != null) "Ronde ${g.ronde} bezig" else "Geen ronde open",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            return@Kaart
        }
        Text("Ronde ${g.ronde}", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Klein(opSlotTekst(aftrap, nu))
        Spacer(GlanceModifier.defaultWeight())
        if (breed) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(modifier = GlanceModifier.defaultWeight()) { Voortgang(g) }
                Spacer(GlanceModifier.width(16.dp))
                Klein("${g.klaar} van ${g.deelnemers} klaar")
            }
        } else {
            Voortgang(g)
            Klein("${g.klaar} van ${g.deelnemers} klaar")
        }
    }

@Composable
private fun Voortgang(g: WidgetGegevens) {
    if (g.ikKlaar) {
        Text("✓ Alles ingevuld", style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    } else {
        Text("Jij: ${g.ikIngevuld} van ${g.ikTotaal}", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        Spacer(GlanceModifier.height(3.dp))
        LinearProgressIndicator(
            progress = g.ikIngevuld.toFloat() / maxOf(g.ikTotaal, 1),
            modifier = GlanceModifier.fillMaxWidth().height(6.dp),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.secondaryContainer,
        )
        Spacer(GlanceModifier.height(3.dp))
    }
}

@Composable
private fun huidigeWidgetGegevens(context: Context): WidgetGegevens? {
    val raw = currentState<Preferences>()[WidgetOpslag.GLANCE_SLEUTEL]
    return WidgetOpslag.parseer(raw) ?: WidgetOpslag.lees(context)
}

class VolgendeRondeWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Responsive(setOf(SMAL, BREED))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val g = huidigeWidgetGegevens(context)
            if (g == null) Leeg(context) else VolgendeRondeInhoud(context, g, System.currentTimeMillis(), LocalSize.current.width >= BREED.width)
        }
    }
}

class VolgendeRondeOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VolgendeRondeWidget()
}

// ---------- Jouw stand ----------

/** "Koploper", "12 achter Speler 3", of leeg zonder stand. */
fun achterTekst(g: WidgetGegevens): String = when {
    g.plek == 0 -> ""
    g.achter == 0 -> "Koploper"
    else -> "${g.achter} achter ${g.koploper.ifEmpty { "de koploper" }}"
}

@Composable
fun StandInhoud(context: Context, g: WidgetGegevens) = Kaart(context, "poule://stand") {
    Kop(if (g.live) "STAND · LIVE" else "JOUW STAND")
    Spacer(GlanceModifier.defaultWeight())
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            if (g.plek > 0) "${g.plek}" else "–",
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 40.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        if (g.plek > 0) {
            Text("e", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }
    if (g.plek > 0) {
        Gewoon("${g.punten} punten", vet = true)
        Klein(achterTekst(g))
    } else {
        Klein("Nog geen stand")
    }
}

class StandWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val g = huidigeWidgetGegevens(context)
            if (g == null) Leeg(context) else StandInhoud(context, g)
        }
    }
}

class StandOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StandWidget()
}

// ---------- Wedstrijd van de Dag ----------

@Composable
fun WvddInhoud(context: Context, w: WidgetWedstrijd?, nu: Long, breed: Boolean = false) =
    Kaart(context, w?.let { "poule://ronde?r=${it.ronde}" } ?: "poule://thuis") {
        if (w == null) {
            Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                Text("⚽", style = TextStyle(fontSize = 22.sp), maxLines = 1)
                Klein("Geen wedstrijd")
            }
            return@Kaart
        }
        val bezig = w.status == "bezig" || w.status == "rust"
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (w.isWvdd) "WEDSTRIJD VAN DE DAG" else "LIVE",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Text(
                (if (w.status == "bezig") "● " else "") + wvddStatus(w, nu),
                style = TextStyle(
                    color = if (bezig) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        Spacer(GlanceModifier.defaultWeight())
        if (breed) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(w.thuis, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 2, modifier = GlanceModifier.defaultWeight())
                Text(standTekst(w), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold), maxLines = 1, modifier = GlanceModifier.padding(horizontal = 10.dp))
                Text(w.uit, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End), maxLines = 2, modifier = GlanceModifier.defaultWeight())
            }
        } else {
            Text(w.thuis, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            Text(w.uit, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            Text(standTekst(w), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        }
        Spacer(GlanceModifier.defaultWeight())
        JouwRegel(w)
    }

@Composable
private fun JouwRegel(w: WidgetWedstrijd) {
    val v = w.jij
    if (v != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Jij: ${v.replace("-", "–")}", style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp), maxLines = 1)
            val p = w.punten
            if (p != null && w.stand != null) {
                Text(
                    "  $p pt",
                    style = TextStyle(
                        color = when {
                            p >= 10 -> GlanceTheme.colors.tertiary
                            p > 0 -> GlanceTheme.colors.primary
                            else -> GlanceTheme.colors.onSurfaceVariant
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    } else if (w.status.isEmpty()) {
        Text("Nog niet ingevuld", style = TextStyle(color = GlanceTheme.colors.tertiary, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

class WvddWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition
    override val sizeMode = SizeMode.Responsive(setOf(SMAL, BREED))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val g = huidigeWidgetGegevens(context)
            if (g == null) Leeg(context) else WvddInhoud(context, g.wvdd, System.currentTimeMillis(), LocalSize.current.width >= BREED.width)
        }
    }
}

class WvddOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WvddWidget()
}
