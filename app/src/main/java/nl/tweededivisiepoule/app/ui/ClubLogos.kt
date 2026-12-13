package nl.tweededivisiepoule.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Clublogo's komen van de website van de poule (`<webadres>/logos/<slug>.png`, dezelfde
 * bestanden als de webapp). Ze staan niet in deze openbare repository. Eén keer downloaden,
 * daarna van het toestel (30 dagen). Geen logo of geen verbinding: de app toont de beginletters.
 */
object ClubLogos {
    private const val MAX_PX = 144
    private const val VERS_MS = 30L * 24 * 60 * 60 * 1000

    @Volatile
    private var basis: String = ""
    private var map: File? = null
    private val geheugen = LruCache<String, Bitmap>(48)
    private val ontbreekt = ConcurrentHashMap.newKeySet<String>()

    /** `webadres` uit de instellingen; leeg = geen logo's (proef- en testbouwen zonder website). */
    fun stel(context: Context, webadres: String) {
        basis = if (webadres.isBlank()) "" else webadres.trimEnd('/') + "/logos/"
        map = File(context.cacheDir, "logos")
    }

    val aan: Boolean get() = basis.isNotEmpty()

    /** Zelfde omzetting als `slug` in de webapp: "Rijnsburgse Boys" -> "rijnsburgse-boys". */
    fun slug(club: String): String = Normalizer.normalize(club, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')

    fun uitGeheugen(club: String): Bitmap? = geheugen.get(slug(club))

    /** Alleen voor tests en schermafbeeldingen: een logo klaarzetten zonder website. */
    fun zetInGeheugen(club: String, bmp: Bitmap) {
        geheugen.put(slug(club), bmp)
    }

    private val sloten = ConcurrentHashMap<String, Any>()

    suspend fun laad(club: String): Bitmap? {
        val s = slug(club)
        if (!aan || s.isEmpty() || s in ontbreekt) return null
        geheugen.get(s)?.let { return it }
        return withContext(Dispatchers.IO) {
            val slot = sloten.computeIfAbsent(s) { Any() }
            synchronized(slot) {
                if (s in ontbreekt) return@synchronized null
                geheugen.get(s)?.let { return@synchronized it }
                val bestand = map?.let { File(it, "$s.png") }
                val vers = bestand != null && bestand.exists() &&
                    System.currentTimeMillis() - bestand.lastModified() < VERS_MS
                if (!vers && bestand != null) download(s, bestand)
                val bmp = bestand?.takeIf { it.exists() }?.let { decodeer(it) }
                if (bmp != null) geheugen.put(s, bmp)
                bmp
            }
        }
    }

    private fun download(s: String, doel: File) {
        runCatching {
            val con = URL(basis + s + ".png").openConnection() as HttpURLConnection
            con.connectTimeout = 8000
            con.readTimeout = 8000
            try {
                if (con.responseCode == 200) {
                    doel.parentFile?.mkdirs()
                    val tmp = File(doel.parentFile, "$s.${System.nanoTime()}.tmp")
                    try {
                        con.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
                        if (!tmp.renameTo(doel)) tmp.delete()
                    } catch (e: Throwable) {
                        tmp.delete()
                        throw e
                    }
                } else if (con.responseCode == 404) {
                    doel.delete()
                    ontbreekt.add(s)
                }
            } finally {
                con.disconnect()
            }
        }
    }

    private fun decodeer(f: File): Bitmap? = runCatching {
        val grens = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, grens)
        var stap = 1
        while (grens.outWidth / (stap * 2) >= MAX_PX && grens.outHeight / (stap * 2) >= MAX_PX) stap *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = stap })
    }.getOrNull()
}
