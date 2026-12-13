package nl.tweededivisiepoule.app.melding

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import nl.tweededivisiepoule.app.MainActivity
import nl.tweededivisiepoule.app.R

/**
 * Pushmeldingen op Android. De server stuurt naar Android alleen gegevens (`scripts/appbericht.mjs` in poule-app,
 * `platform: 'android'`): titel, tekst, link (`url`), soort (`tag`), groep (`thread`), kanaal en `category`.
 * De app maakt er zelf de melding van, zodat er knoppen bij kunnen (Invullen, Herinner me over 1 uur) en meldingen
 * van één ronde of één wedstrijd bij elkaar staan. Dezelfde `tag` vervangt de vorige melding.
 */
object Meldingen {
    const val KANAAL_ALGEMEEN = "algemeen"
    const val KANAAL_HERINNERING = "herinnering"
    const val KANAAL_LIVE = "live"
    const val KANAAL_SCOREBORD = "scorebord"

    const val EXTRA_URL = "poule.url"
    const val EXTRA_NOTIF_ID = "poule.notifId"
    const val CATEGORIE_INVULLEN = "invullen"

    private const val ACTIE_LATER = "nl.tweededivisiepoule.app.LATER"
    private const val ACTIE_TOON = "nl.tweededivisiepoule.app.TOON"
    private const val UUR = 3_600_000L

    /** De vier kanalen; de speler kan ze in de Android-instellingen elk apart aan- of uitzetten. */
    fun maakKanalen(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(KANAAL_HERINNERING, "Herinneringen", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Voor de aftrap: je hebt nog niet alles ingevuld."
                },
                NotificationChannel(KANAAL_LIVE, "Live doelpunten", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Doelpunten tijdens de wedstrijden."
                },
                NotificationChannel(KANAAL_ALGEMEEN, "Ronde, terugblik en prijzen", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Ronde klaar, terugblik, voorbeschouwing en seizoensprijzen."
                },
                NotificationChannel(KANAAL_SCOREBORD, "Live scorebord", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tussenstanden en jouw voorlopige punten op speeldagen, zonder geluid."
                    setShowBadge(false)
                },
            ),
        )
    }

    /** Mag de app meldingen laten zien? (Android 13+: toestemming; ook uitgezet in de instellingen telt.) */
    fun toegestaan(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Opent de app op de plek van de link. */
    fun openIntent(context: Context, link: String, code: Int, notifId: Int = 0): PendingIntent {
        val i = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_URL, link)
        if (notifId != 0) i.putExtra(EXTRA_NOTIF_ID, notifId)
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Een melding van de server (of de herinnering van over een uur) laten zien. */
    fun toon(context: Context, data: Map<String, String>) {
        val titel = data["title"].orEmpty()
        val tekst = data["body"].orEmpty()
        if (titel.isEmpty() && tekst.isEmpty()) return
        if (!toegestaan(context)) return
        maakKanalen(context)
        val tag = data["tag"].orEmpty()
        val groep = data["thread"].orEmpty().ifEmpty { tag }
        val kanaal = data["kanaal"].takeIf { it in setOf(KANAAL_ALGEMEEN, KANAAL_HERINNERING, KANAAL_LIVE) } ?: KANAAL_ALGEMEEN
        val id = if (tag.isNotEmpty()) tag.hashCode() else (titel + tekst).hashCode()
        val link = data["url"].orEmpty().ifEmpty { "./" }

        val b = NotificationCompat.Builder(context, kanaal)
            .setSmallIcon(R.drawable.ic_melding)
            .setContentTitle(titel)
            .setContentText(tekst)
            .setStyle(NotificationCompat.BigTextStyle().bigText(tekst))
            .setAutoCancel(true)
            .setContentIntent(openIntent(context, link, id))
            .setPriority(if (data["voorrang"] == "high") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (kanaal == KANAAL_HERINNERING) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_SOCIAL)
        if (groep.isNotEmpty()) b.setGroup(groep)
        if (data["category"] == CATEGORIE_INVULLEN) {
            val invulLink = if (link.contains("tab=")) link else "./?tab=ronde"
            b.addAction(0, "Invullen", openIntent(context, invulLink, id + 1, notifId = id))
            b.addAction(0, "Herinner me over 1 uur", laterIntent(context, data, id))
        }
        val nm = NotificationManagerCompat.from(context)
        runCatching { nm.notify(id, b.build()) }
        // Groepsmelding: zo staan alle meldingen van één ronde of wedstrijd onder elkaar
        if (groep.isNotEmpty()) {
            val samen = NotificationCompat.Builder(context, kanaal)
                .setSmallIcon(R.drawable.ic_melding)
                .setGroup(groep)
                .setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(openIntent(context, link, groep.hashCode()))
                .build()
            runCatching { nm.notify(("groep-$groep").hashCode(), samen) }
        }
    }

    private fun laterIntent(context: Context, data: Map<String, String>, id: Int): PendingIntent {
        val i = Intent(context, LaterOntvanger::class.java).setAction(ACTIE_LATER)
        data.forEach { (k, v) -> i.putExtra("d.$k", v) }
        return PendingIntent.getBroadcast(context, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** "Herinner me over 1 uur": melding nu weghalen en over een uur dezelfde melding nog eens, op dit toestel. */
    internal fun later(context: Context, intent: Intent) {
        val data = intent.extras?.keySet().orEmpty().filter { it.startsWith("d.") }
            .associate { it.removePrefix("d.") to intent.getStringExtra(it).orEmpty() }
        val tag = data["tag"].orEmpty()
        val groep = data["thread"].orEmpty().ifEmpty { tag }
        val id = if (tag.isNotEmpty()) tag.hashCode() else (data["title"].orEmpty() + data["body"].orEmpty()).hashCode()
        val nmCompat = NotificationManagerCompat.from(context)
        nmCompat.cancel(id)
        if (groep.isNotEmpty()) {
            val groepId = ("groep-$groep").hashCode()
            val nm = context.getSystemService(NotificationManager::class.java)
            val overige = nm?.activeNotifications.orEmpty().any {
                it.notification.group == groep && it.id != groepId && it.id != id
            }
            if (!overige) nmCompat.cancel(groepId)
        }
        val toon = Intent(context, LaterOntvanger::class.java).setAction(ACTIE_TOON)
        data.forEach { (k, v) -> toon.putExtra("d.$k", v) }
        val pi = PendingIntent.getBroadcast(context, id, toon, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        // geen exacte wekker nodig (en dus geen extra toestemming): een paar minuten later is prima
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + UUR, pi)
    }

    internal fun opnieuw(context: Context, intent: Intent) {
        val data = intent.extras?.keySet().orEmpty().filter { it.startsWith("d.") }
            .associate { it.removePrefix("d.") to intent.getStringExtra(it).orEmpty() }
        toon(context, data)
    }

    internal fun isLater(intent: Intent) = intent.action == ACTIE_LATER
    internal fun isToon(intent: Intent) = intent.action == ACTIE_TOON
}
