package nl.tweededivisiepoule.app.fout

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.tweededivisiepoule.app.BuildConfig

/**
 * Crashmelder (zoals `Foutmelder.swift` in de iPhone-app). Loopt de app vast, dan bewaart hij meteen wat er misging
 * en de laatste 20 stappen (tabblad, pagina, venster). Bij de volgende keer openen ziet de speler een excuus en gaat de
 * melding naar poule-hulp (`POST <hulpUrl>/fout`, `bron: 'android'`), zodat de beheerder hem ziet in Beheer.
 */
object Foutmelder {
    private const val PREFS = "poule_fouten"
    private const val OPEN = "open"
    private const val MAX_STAPPEN = 20

    private val stappen = ArrayDeque<String>()
    private var prefs: SharedPreferences? = null

    /** Was de app de vorige keer vastgelopen? Dan toont AppShell één keer een excuus. */
    var vorigeKeerVastgelopen = false
        private set

    fun installeer(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        vorigeKeerVastgelopen = p.contains(OPEN)
        val vorige = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { draad, fout ->
            runCatching { bewaar(p, fout) }
            vorige?.uncaughtException(draad, fout)
        }
    }

    /** Een stap van de speler onthouden (alleen in het geheugen; bij een crash gaat hij mee). */
    fun stap(tekst: String) {
        val tijd = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        synchronized(stappen) {
            stappen.addLast("$tijd $tekst".take(120))
            while (stappen.size > MAX_STAPPEN) stappen.removeFirst()
        }
    }

    fun excuusGezien() {
        vorigeKeerVastgelopen = false
    }

    internal fun melding(fout: Throwable, nu: Long = System.currentTimeMillis()): String {
        val gezien = LinkedHashSet<Throwable>()
        var oorzaak = fout
        while (gezien.size < 20 && gezien.add(oorzaak)) {
            val volgende = oorzaak.cause ?: break
            if (volgende in gezien) break
            oorzaak = volgende
        }
        val regels = buildList {
            add("${fout::class.java.name}: ${fout.message.orEmpty()}".take(300))
            fout.stackTrace.take(25).forEach { add("  at $it") }
            if (oorzaak !== fout) {
                add("Oorzaak: ${oorzaak::class.java.name}: ${oorzaak.message.orEmpty()}".take(300))
                oorzaak.stackTrace.take(10).forEach { add("  at $it") }
            }
        }
        val st = synchronized(stappen) { stappen.toList() }
        return buildJsonObject {
            put("bron", "android")
            put("soort", (oorzaak::class.java.simpleName.ifEmpty { "Fout" }).take(80))
            put("tekst", regels.joinToString("\n").take(6000))
            put("stappen", JsonArray(st.map { JsonPrimitive(it) }))
            put("versie", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            put("toestel", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60))
            put("os", "Android ${Build.VERSION.RELEASE}")
            put("at", nu)
        }.toString()
    }

    private fun bewaar(p: SharedPreferences, fout: Throwable) {
        // commit (niet apply): de app stopt direct hierna
        p.edit().putString(OPEN, melding(fout)).commit()
    }

    private suspend fun postFout(basis: String, tok: String, body: String): Int = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("$basis/fout").openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 20_000
                c.doOutput = true
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("authorization", "Bearer $tok")
                c.outputStream.use { it.write(body.toByteArray()) }
                c.responseCode
            } finally {
                c.disconnect()
            }
        }.getOrDefault(0)
    }

    /** Na het inloggen: een bewaarde crash naar poule-hulp sturen. Lukt het niet, dan de volgende keer opnieuw. */
    suspend fun verstuur(hulpUrl: String?) {
        val p = prefs ?: return
        val body = p.getString(OPEN, null) ?: return
        val basis = hulpUrl?.trimEnd('/')?.takeIf { it.startsWith("https://") } ?: return
        val geldig = runCatching { Json.parseToJsonElement(body) }.isSuccess
        if (!geldig) {
            p.edit().remove(OPEN).apply()
            return
        }
        val gebruiker = FirebaseAuth.getInstance().currentUser ?: return
        val tok = runCatching { gebruiker.getIdToken(false).await().token }.getOrNull() ?: return
        var st = postFout(basis, tok, body)
        if (st == 401 || st == 403) {
            val nieuwTok = runCatching { gebruiker.getIdToken(true).await().token }.getOrNull()
            if (nieuwTok != null && nieuwTok != tok) st = postFout(basis, nieuwTok, body)
        }
        // verstuurd, of de server wil hem niet (te veel vandaag, onleesbaar): niet blijven proberen (behalve 401/403)
        if (st in 200..499 && st != 401 && st != 403) p.edit().remove(OPEN).apply()
    }

    /** Voor tests: de laatste stappen. */
    internal fun stappenNu(): List<String> = synchronized(stappen) { stappen.toList() }
}
