package nl.tweededivisiepoule.app.melding

import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.tweededivisiepoule.app.R
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.widget.WidgetOpslag

/** Eén wedstrijd op het scorebord (zelfde velden als `rondeStaten` in cloudflare/liveact.mjs). */
data class ScorebordWedstrijd(
    val id: String,
    val thuis: String,
    val uit: String,
    /** 1 = nog niet begonnen, 2 = bezig, 3 = afgelopen (live), 4 = uitslag ingevuld. */
    val st: Int,
    val stage: Int,
    /** Begin van de helft (seconden, Flashscore). */
    val dd: Double,
    /** Aftrap (seconden). */
    val ko: Long,
    val stand: String?,
    val voorspelling: String?,
    val punten: Int?,
    val wvdd: Boolean,
) {
    val bezig get() = st == 2
    val rust get() = st == 2 && stage == 38

    /** Begin van de klok van deze wedstrijd (ms), zodat de minuut op het toestel zelf doorloopt. */
    val klokVanaf: Long?
        get() = if (st == 2 && dd > 0 && (stage == 12 || stage == 13)) ((dd - if (stage == 13) 45 * 60 else 0) * 1000).toLong() else null
}

/** De stand van één deelnemer in de lopende ronde: wedstrijden van vandaag, punten en plek. */
data class ScorebordStaat(
    val wedstrijden: List<ScorebordWedstrijd>,
    val punten: Int,
    val plek: Int,
    val aantal: Int,
    val top: Int,
) {
    /** De wedstrijd bovenaan: de Wedstrijd van de Dag als die bezig is, anders een andere die bezig is, dan de volgende. */
    val hoofd: ScorebordWedstrijd?
        get() = wedstrijden.firstOrNull { it.bezig && it.wvdd } ?: wedstrijden.firstOrNull { it.bezig }
            ?: wedstrijden.firstOrNull { it.st == 1 } ?: wedstrijden.lastOrNull()

    companion object {
        fun lees(json: String): ScorebordStaat? = runCatching {
            val o = Json.parseToJsonElement(json).jsonObject
            fun JsonObject.i(k: String) = this[k]?.jsonPrimitive?.intOrNull
            fun JsonObject.t(k: String) = this[k]?.jsonPrimitive?.content
            ScorebordStaat(
                wedstrijden = o["w"]?.jsonArray.orEmpty().map { e ->
                    val w = e.jsonObject
                    ScorebordWedstrijd(
                        id = w.t("id").orEmpty(),
                        thuis = w.t("h").orEmpty(),
                        uit = w.t("a").orEmpty(),
                        st = w.i("st") ?: 1,
                        stage = w.i("stage") ?: 0,
                        dd = w["dd"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                        ko = w["ko"]?.jsonPrimitive?.doubleOrNull?.toLong() ?: 0L,
                        stand = w.t("s"),
                        voorspelling = w.t("v"),
                        punten = w.i("p"),
                        wvdd = w["wvdd"]?.jsonPrimitive?.booleanOrNull ?: false,
                    )
                },
                punten = o.i("pt") ?: 0,
                plek = o.i("pl") ?: 0,
                aantal = o.i("n") ?: 0,
                top = o.i("top") ?: 0,
            )
        }.getOrNull()
    }
}

/**
 * Live scorebord op het vergrendelscherm: een doorlopende, stille melding met de tussenstanden van vandaag en jouw
 * voorlopige punten (zoals de Live Activity van de iPhone). Poule-hulp stuurt de stand (`soort: 'scorebord'`) bij de
 * start, na elke verandering en aan het eind. Op Android 16 vraagt de app om hem als "Live Update" bovenaan te tonen.
 */
object LiveScorebord {
    private const val ID = 4242
    private const val UUR = 3_600_000L
    private const val PREFS = "poule_meldingen"
    private const val LAATSTE_AT = "scorebordAt"

    internal fun isNieuwer(at: Long?, laatsteAt: Long): Boolean = at == null || at >= laatsteAt

    fun vanServer(context: Context, data: Map<String, String>) {
        val ronde = data["ronde"]?.toIntOrNull() ?: return
        val at = data["at"]?.toLongOrNull()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val laatste = prefs.getLong(LAATSTE_AT, 0L)
        if (!isNieuwer(at, laatste)) return
        val staat = ScorebordStaat.lees(data["staat"].orEmpty()) ?: return
        if (at != null) prefs.edit().putLong(LAATSTE_AT, at).apply()
        toon(context, ronde, staat, klaar = data["event"] == "end")
        // ook de widget "Wedstrijd van de Dag" bijwerken (wordt aangeroepen op een achtergronddraad van Firebase)
        runCatching { runBlocking { WidgetOpslag.vanScorebord(context, staat, ronde = ronde) } }
    }

    fun stop(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID) }
    }

    /** Korte regel per wedstrijd, bijv. "FC Duinrand 1–0 SV Polderzon · jij 2–1 · +7". */
    fun regel(w: ScorebordWedstrijd): String {
        val stand = when {
            w.stand != null -> w.stand.replace("-", "–")
            else -> Tijd.klok(w.ko * 1000)
        }
        val wat = when {
            w.rust -> " (rust)"
            w.bezig -> ""
            w.st >= 3 -> " (einde)"
            else -> ""
        }
        val jij = w.voorspelling?.let { " · jij ${it.replace("-", "–")}" }.orEmpty()
        val pnt = w.punten?.let { if (it > 0) " · +$it" else " · 0" }.orEmpty()
        return "${w.thuis} $stand ${w.uit}$wat$jij$pnt"
    }

    fun kop(ronde: Int, s: ScorebordStaat, klaar: Boolean): String {
        val plek = if (s.plek > 0 && s.aantal > 0) " · ${s.plek}e van ${s.aantal}" else ""
        return (if (klaar) "Ronde $ronde: vandaag klaar" else "Ronde $ronde live") + " · ${s.punten} pnt$plek"
    }

    fun toon(context: Context, ronde: Int, s: ScorebordStaat, klaar: Boolean) {
        if (!Meldingen.toegestaan(context) || !Registratie.scorebordAan(context)) return
        Meldingen.maakKanalen(context)
        val hoofd = s.hoofd
        val b = NotificationCompat.Builder(context, Meldingen.KANAAL_SCOREBORD)
            .setSmallIcon(R.drawable.ic_melding)
            .setContentTitle(kop(ronde, s, klaar))
            .setContentText(hoofd?.let { regel(it) }.orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(s.wedstrijden.joinToString("\n") { regel(it) }))
            .setContentIntent(Meldingen.openIntent(context, "./?tab=ronde&r=$ronde", ID))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setOngoing(!klaar)
            .setAutoCancel(klaar)
        val klok = hoofd?.klokVanaf
        if (!klaar && klok != null) {
            b.setShowWhen(true).setUsesChronometer(true).setWhen(klok)
        }
        if (klaar) {
            b.setTimeoutAfter(UUR)
        } else {
            // vervalt vanzelf als er twee uur niets binnenkomt (bijv. geen verbinding meer)
            b.setTimeoutAfter(2 * UUR)
            b.setShortCriticalText("${s.punten} pnt")
            if (Build.VERSION.SDK_INT >= 36) b.setRequestPromotedOngoing(true)
        }
        runCatching { NotificationManagerCompat.from(context).notify(ID, b.build()) }
    }
}
