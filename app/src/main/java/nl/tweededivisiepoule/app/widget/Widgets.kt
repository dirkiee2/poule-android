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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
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
private fun Kaart(context: Context, link: String, inhoud: @Composable () -> Unit) {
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
    Kop("Tweede Divisie Poule")
    Spacer(GlanceModifier.height(6.dp))
    Klein("Open de app één keer, dan staat hier je poule.")
}

// ---------- Volgende ronde ----------

@Composable
fun VolgendeRondeInhoud(context: Context, g: WidgetGegevens, nu: Long) = Kaart(context, "poule://ronde?r=${g.ronde}") {
    Kop("Ronde ${g.ronde}")
    Groot(g.volgendeAftrap?.let { hoeLang(it, nu) } ?: "Bezig")
    Spacer(GlanceModifier.height(6.dp))
    val gedaan = (g.wedstrijden - g.nogInvullen).coerceAtLeast(0)
    if (g.volgendeAftrap != null && g.wedstrijden > 0) {
        LinearProgressIndicator(
            progress = gedaan.toFloat() / g.wedstrijden,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp),
            color = GlanceTheme.colors.primary,
            backgroundColor = GlanceTheme.colors.secondaryContainer,
        )
        Spacer(GlanceModifier.height(6.dp))
        Gewoon(if (g.nogInvullen == 0) "Alles ingevuld" else "Nog ${g.nogInvullen} in te vullen", vet = g.nogInvullen > 0)
    }
    Klein("${g.klaar} van ${g.deelnemers} klaar")
}

class VolgendeRondeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val g = WidgetOpslag.lees(context)
        provideContent {
            if (g == null) Leeg(context) else VolgendeRondeInhoud(context, g, System.currentTimeMillis())
        }
    }
}

class VolgendeRondeOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VolgendeRondeWidget()
}

// ---------- Jouw stand ----------

@Composable
fun StandInhoud(context: Context, g: WidgetGegevens) = Kaart(context, "poule://stand") {
    Kop(if (g.live) "Jouw stand · tussenstand" else "Jouw stand")
    Row(verticalAlignment = Alignment.Bottom) {
        Groot(if (g.plek > 0) "${g.plek}e" else "–")
        Text(
            "  ${g.punten} punten",
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp),
            maxLines = 1,
        )
    }
    Spacer(GlanceModifier.height(4.dp))
    Klein(
        when {
            g.plek == 1 -> "Je staat bovenaan"
            g.achter > 0 -> "${g.achter} punten achter ${g.koploper}"
            else -> "Gelijk met ${g.koploper}"
        },
    )
}

class StandWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val g = WidgetOpslag.lees(context)
        provideContent { if (g == null) Leeg(context) else StandInhoud(context, g) }
    }
}

class StandOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StandWidget()
}

// ---------- Wedstrijd van de Dag ----------

fun wvddStatus(w: WidgetWedstrijd, nu: Long): String = when (w.status) {
    "bezig" -> if (w.minuut.isNotEmpty()) "Live · ${w.minuut}" else "Live"
    "rust" -> "Rust"
    "klaar", "uitslag" -> "Afgelopen"
    else -> hoeLang(w.aftrap, nu)
}

@Composable
fun WvddInhoud(context: Context, w: WidgetWedstrijd?, nu: Long) = Kaart(context, w?.let { "poule://ronde?r=${it.ronde}" } ?: "poule://thuis") {
    Kop("Wedstrijd van de Dag")
    if (w == null) {
        Spacer(GlanceModifier.height(6.dp))
        Klein("Nog geen Wedstrijd van de Dag.")
        return@Kaart
    }
    Spacer(GlanceModifier.height(4.dp))
    Gewoon(w.thuis, vet = true)
    Gewoon(w.uit, vet = true)
    Spacer(GlanceModifier.height(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            w.stand?.replace("-", " – ") ?: Tijd.klok(w.aftrap),
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Text(
            "  " + wvddStatus(w, nu),
            style = TextStyle(
                color = if (w.status == "bezig") GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
    val jij = w.jij?.let { "Jij: ${it.replace("-", "–")}" } ?: "Nog niet ingevuld"
    Klein(jij + (w.punten?.let { " · $it pnt" } ?: ""))
}

class WvddWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val g = WidgetOpslag.lees(context)
        provideContent { if (g == null) Leeg(context) else WvddInhoud(context, g.wvdd, System.currentTimeMillis()) }
    }
}

class WvddOntvanger : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WvddWidget()
}
