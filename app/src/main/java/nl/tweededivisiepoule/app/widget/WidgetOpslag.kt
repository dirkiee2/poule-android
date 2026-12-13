package nl.tweededivisiepoule.app.widget

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.serialization.json.Json
import nl.tweededivisiepoule.app.data.WidgetGegevens
import nl.tweededivisiepoule.app.data.WidgetWedstrijd
import nl.tweededivisiepoule.app.melding.ScorebordStaat
import nl.tweededivisiepoule.app.melding.ScorebordWedstrijd

/** Bewaart de widgetgegevens op het toestel en tekent de widgets opnieuw. */
object WidgetOpslag {
    private const val PREFS = "poule_widgets"
    private const val SLEUTEL = "gegevens"
    internal val GLANCE_SLEUTEL = stringPreferencesKey(SLEUTEL)
    private val json = Json { ignoreUnknownKeys = true }

    fun lees(context: Context): WidgetGegevens? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SLEUTEL, null)
            ?.let { parseer(it) }

    internal fun parseer(raw: String?): WidgetGegevens? =
        raw?.takeIf { it.isNotEmpty() }?.let { runCatching { json.decodeFromString<WidgetGegevens>(it) }.getOrNull() }

    suspend fun bewaar(context: Context, g: WidgetGegevens?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val nieuw = g?.let { json.encodeToString(WidgetGegevens.serializer(), it) }
        if (nieuw == prefs.getString(SLEUTEL, null)) return
        if (nieuw == null) prefs.edit().remove(SLEUTEL).apply() else prefs.edit().putString(SLEUTEL, nieuw).apply()
        tekenOpnieuw(context, nieuw)
    }

    /** Het live scorebord kwam binnen (app dicht): de stand van de Wedstrijd van de Dag in de widget bijwerken. */
    suspend fun vanScorebord(context: Context, staat: ScorebordStaat, ronde: Int = 0, nu: Long = System.currentTimeMillis()) {
        val g = lees(context) ?: return
        val bijgewerkt = pasScorebordToe(g, staat, ronde, nu) ?: return
        bewaar(context, bijgewerkt)
    }

    internal fun pasScorebordToe(g: WidgetGegevens, staat: ScorebordStaat, ronde: Int = 0, nu: Long = System.currentTimeMillis()): WidgetGegevens? {
        val w = g.wvdd
        val x = w?.let { old -> staat.wedstrijden.firstOrNull { it.id == old.id } } ?: staat.hoofd ?: return null
        val status = when {
            x.st == 4 -> "uitslag"
            x.st == 3 -> "klaar"
            x.rust -> "rust"
            x.st == 2 -> "bezig"
            else -> ""
        }
        val minuut = when {
            status != "bezig" -> ""
            else -> scorebordMinuut(x, nu)
        }
        val nieuwW = if (w != null && w.id == x.id) {
            w.copy(stand = x.stand ?: w.stand, status = status, minuut = minuut, punten = x.punten ?: w.punten)
        } else {
            WidgetWedstrijd(
                id = x.id,
                ronde = if (ronde > 0) ronde else (w?.ronde ?: g.ronde),
                thuis = x.thuis,
                uit = x.uit,
                aftrap = x.ko * 1000L,
                isWvdd = x.wvdd,
                stand = x.stand,
                status = status,
                minuut = minuut,
                jij = x.voorspelling,
                punten = x.punten,
            )
        }
        return g.copy(bijgewerkt = nu, wvdd = nieuwW)
    }

    private fun scorebordMinuut(x: ScorebordWedstrijd, nu: Long): String {
        val vanaf = x.klokVanaf ?: return ""
        val min = ((nu - vanaf) / 60_000L).toInt().coerceAtLeast(1)
        return when {
            x.stage == 12 && min > 45 -> "45+${min - 45}'"
            x.stage == 13 && min > 90 -> "90+${min - 90}'"
            else -> "$min'"
        }
    }

    suspend fun tekenOpnieuw(context: Context, nieuwJson: String? = null) {
        val raw = nieuwJson ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SLEUTEL, null).orEmpty()
        werkWidgetBij(context, VolgendeRondeWidget(), raw)
        werkWidgetBij(context, StandWidget(), raw)
        werkWidgetBij(context, WvddWidget(), raw)
    }

    private suspend fun <T : GlanceAppWidget> werkWidgetBij(context: Context, widget: T, raw: String) {
        runCatching {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(widget::class.java).forEach { id ->
                updateAppWidgetState(context, id) { prefs ->
                    if (raw.isEmpty()) prefs.remove(GLANCE_SLEUTEL) else prefs[GLANCE_SLEUTEL] = raw
                }
                widget.update(context, id)
            }
        }
    }
}
