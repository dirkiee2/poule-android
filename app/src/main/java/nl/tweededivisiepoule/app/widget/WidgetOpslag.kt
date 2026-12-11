package nl.tweededivisiepoule.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.serialization.json.Json
import nl.tweededivisiepoule.app.data.WidgetGegevens
import nl.tweededivisiepoule.app.melding.ScorebordStaat

/** Bewaart de widgetgegevens op het toestel en tekent de widgets opnieuw. */
object WidgetOpslag {
    private const val PREFS = "poule_widgets"
    private const val SLEUTEL = "gegevens"
    private val json = Json { ignoreUnknownKeys = true }

    fun lees(context: Context): WidgetGegevens? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SLEUTEL, null)
            ?.let { runCatching { json.decodeFromString<WidgetGegevens>(it) }.getOrNull() }

    suspend fun bewaar(context: Context, g: WidgetGegevens?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val nieuw = g?.let { json.encodeToString(WidgetGegevens.serializer(), it) }
        if (nieuw == prefs.getString(SLEUTEL, null)) return
        if (nieuw == null) prefs.edit().remove(SLEUTEL).apply() else prefs.edit().putString(SLEUTEL, nieuw).apply()
        tekenOpnieuw(context)
    }

    /** Het live scorebord kwam binnen (app dicht): de stand van de Wedstrijd van de Dag in de widget bijwerken. */
    suspend fun vanScorebord(context: Context, staat: ScorebordStaat) {
        val g = lees(context) ?: return
        val w = g.wvdd ?: return
        val x = staat.wedstrijden.firstOrNull { it.id == w.id } ?: return
        val status = when {
            x.st == 4 -> "uitslag"
            x.st == 3 -> "klaar"
            x.rust -> "rust"
            x.st == 2 -> "bezig"
            else -> ""
        }
        bewaar(
            context,
            g.copy(
                bijgewerkt = System.currentTimeMillis(),
                wvdd = w.copy(stand = x.stand ?: w.stand, status = status, punten = x.punten ?: w.punten),
                punten = g.punten,
            ),
        )
    }

    suspend fun tekenOpnieuw(context: Context) {
        runCatching { VolgendeRondeWidget().updateAll(context) }
        runCatching { StandWidget().updateAll(context) }
        runCatching { WvddWidget().updateAll(context) }
    }
}
