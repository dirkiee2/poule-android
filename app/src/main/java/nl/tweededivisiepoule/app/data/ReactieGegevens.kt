package nl.tweededivisiepoule.app.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import nl.tweededivisiepoule.app.model.pad2

/*
 * Reacties van één deelnemer in één ronde (`reacties/09_Dirk`): emoji's bij voorspellingen van anderen
 * (`e` {"09-1|Daan": "😂"}) en opmerkingen per wedstrijd (`c` {"09-1": {t, at}}). Zelfde regels als
 * `rxBar`/`rxModal` in de webapp en ReactieGegevens.swift; melden gaat via poule-hulp (`POST /melden`).
 */

data class Opmerking(val t: String, val at: Long?)

data class Reactie(
    val e: Map<String, String> = emptyMap(),
    val c: Map<String, Opmerking> = emptyMap(),
) {
    companion object {
        fun lees(d: Map<String, Any?>): Reactie {
            val e = d["e"].alsKaart().mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
            val c = d["c"].alsKaart().mapNotNull { (mid, v) ->
                val x = v.alsKaart()
                val t = x["t"] as? String
                if (t.isNullOrEmpty()) null else mid to Opmerking(t, (x["at"] as? Timestamp)?.toDate()?.time)
            }.toMap()
            return Reactie(e, c)
        }
    }
}

/** De zes emoji's van de webapp (`RX_EMOJI`). */
val REACTIE_EMOJI = listOf("😂", "🔥", "👏", "🙈", "🤡", "😱")
const val MAX_OPMERKING = 140
const val MAX_VERBORGEN = 20

fun reactieId(r: Int, p: String): String = pad2(r) + "_" + p

/** Luisteren naar de reacties van een ronde (hooguit twee rondes tegelijk, zoals `watchRx`). */
fun PouleState.volgReacties(r: Int) {
    if (proef || reactieVolg.containsKey(r)) return
    if (reactieVolg.size >= 2) {
        reactieVolg.keys.firstOrNull { it != r }?.let { oud ->
            reactieVolg.remove(oud)?.forEach { it.remove() }
            reacties = reacties - oud
        }
    }
    val db = db()
    reactieVolg[r] = spelers.map { p ->
        db.collection("reacties").document(reactieId(r, p)).addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            val d = snap.data
            val ronde = (reacties[r] ?: emptyMap()).toMutableMap()
            if (d == null) ronde.remove(p) else ronde[p] = Reactie.lees(d)
            reacties = reacties + (r to ronde)
        }
    }
}

/** Emoji's op de voorspelling van `naar` bij wedstrijd `mid`, in vaste volgorde, zonder verborgen deelnemers. */
fun PouleState.reactiesOp(r: Int, mid: String, naar: String): List<Pair<String, List<String>>> {
    val per = mutableMapOf<String, MutableList<String>>()
    for (p in spelers) {
        if (p in verborgen) continue
        val e = reacties[r]?.get(p)?.e?.get("$mid|$naar") ?: continue
        per.getOrPut(e) { mutableListOf() } += p
    }
    return REACTIE_EMOJI.mapNotNull { e -> per[e]?.let { e to it.toList() } }
}

/** Opmerkingen bij een wedstrijd, oudste eerst; verborgen deelnemers ontbreken. */
fun PouleState.opmerkingen(r: Int, mid: String): List<Triple<String, String, Long?>> =
    spelers.filter { it !in verborgen }.mapNotNull { p ->
        reacties[r]?.get(p)?.c?.get(mid)?.let { Triple(p, it.t, it.at) }
    }.sortedBy { it.third ?: Long.MAX_VALUE }

/** Aantal reacties (opmerkingen + emoji's) bij een wedstrijd. */
fun PouleState.reactieAantal(r: Int, mid: String): Int =
    opmerkingen(r, mid).size + spelers.sumOf { p -> reactiesOp(r, mid, p).sumOf { it.second.size } }

fun PouleState.mijnEmoji(r: Int, mid: String, naar: String): String? =
    reacties[r]?.get(ik)?.e?.get("$mid|$naar")

private fun PouleState.zetLokaal(r: Int, mijn: Reactie) {
    val ronde = (reacties[r] ?: emptyMap()).toMutableMap()
    ronde[ik] = mijn
    reacties = reacties + (r to ronde)
}

private suspend fun PouleState.schrijfReactie(r: Int, velden: Map<String, Any>) {
    if (proef) return
    val data = velden.toMutableMap()
    data["round"] = r
    data["updatedAt"] = FieldValue.serverTimestamp()
    db().collection("reacties").document(reactieId(r, ik)).set(data, SetOptions.merge()).await()
}

/** Emoji zetten; dezelfde nog een keer haalt hem weg. Niet op je eigen voorspelling. */
suspend fun PouleState.zetEmoji(r: Int, mid: String, naar: String, emoji: String) {
    if (naar == ik) return
    val sleutel = "$mid|$naar"
    val weg = mijnEmoji(r, mid, naar) == emoji
    val mijn = reacties[r]?.get(ik) ?: Reactie()
    zetLokaal(r, mijn.copy(e = if (weg) mijn.e - sleutel else mijn.e + (sleutel to emoji)))
    try {
        schrijfReactie(r, mapOf("e" to mapOf(sleutel to if (weg) FieldValue.delete() else emoji)))
    } catch (e: Exception) {
        zetLokaal(r, mijn)
        throw e
    }
}

/** Opmerking plaatsen of wijzigen (hooguit 140 tekens); leeg = weghalen. */
suspend fun PouleState.zetOpmerking(r: Int, mid: String, tekst: String) {
    val t = tekst.trim().take(MAX_OPMERKING)
    val mijn = reacties[r]?.get(ik) ?: Reactie()
    zetLokaal(r, mijn.copy(c = if (t.isEmpty()) mijn.c - mid else mijn.c + (mid to Opmerking(t, System.currentTimeMillis()))))
    try {
        schrijfReactie(
            r,
            mapOf("c" to mapOf(mid to if (t.isEmpty()) FieldValue.delete() else mapOf("t" to t, "at" to FieldValue.serverTimestamp()))),
        )
    } catch (e: Exception) {
        zetLokaal(r, mijn)
        throw e
    }
}

// ---------- Melden en verbergen ----------

const val MELD_BEDANKT = "Bedankt voor je melding. De beheerder kijkt er binnen 24 uur naar."
const val MELD_MISLUKT = "Melden lukte niet. Controleer je verbinding en probeer het later opnieuw."
const val VERBERG_TE_VEEL = "Je kunt hooguit 20 deelnemers verbergen. Toon eerst iemand weer."

/**
 * Meldt een opmerking, bijnaam of foto bij de beheerder (`POST <hulpUrl>/melden`). Geeft de tekst terug
 * voor het venstertje: bedankt, of wat er misging. Proefmodus: meteen bedankt, zonder netwerk.
 */
suspend fun PouleState.meld(soort: String, van: String, ronde: Int? = null, wedstrijd: String? = null, tekst: String? = null): String {
    if (proef) return MELD_BEDANKT
    val basis = hulpUrl?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: return MELD_MISLUKT
    return runCatching {
        val tok = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: return MELD_MISLUKT
        val body = buildJsonObject {
            put("soort", soort)
            put("van", van)
            if (ronde != null) put("ronde", ronde)
            if (wedstrijd != null) put("wedstrijd", wedstrijd)
            if (tekst != null) put("tekst", tekst)
        }.toString()
        withContext(Dispatchers.IO) {
            val c = URL("$basis/melden").openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                c.doOutput = true
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("authorization", "Bearer $tok")
                c.outputStream.use { it.write(body.toByteArray()) }
                val st = c.responseCode
                if (st == 200) {
                    MELD_BEDANKT
                } else {
                    val tekstUit = (c.errorStream ?: c.inputStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    runCatching {
                        (Json.parseToJsonElement(tekstUit).jsonObject["fout"] as? JsonPrimitive)?.content
                    }.getOrNull() ?: MELD_MISLUKT
                }
            } finally {
                c.disconnect()
            }
        }
    }.getOrDefault(MELD_MISLUKT)
}

/**
 * Verbergt of toont een deelnemer: meteen op het toestel en in `users/<uid>.verborgen` (als de database
 * het toestaat). Geeft null als het gelukt is, anders de uitleg.
 */
suspend fun PouleState.verberg(p: String, aan: Boolean): String? {
    val nieuw = verborgen.toMutableSet()
    if (aan) {
        if (p !in nieuw && nieuw.size >= MAX_VERBORGEN) return VERBERG_TE_VEEL
        nieuw += p
    } else {
        nieuw -= p
    }
    if (nieuw == verborgen) return null
    bewaarVerborgenLokaal(nieuw, gezet = true)
    if (!proef) {
        val uid = huidigUid()
        if (uid != null) {
            runCatching {
                db().collection("users").document(uid).set(mapOf("verborgen" to nieuw.toList()), SetOptions.merge()).await()
                bewaarVerborgenLokaal(nieuw, gezet = false)
            }
        }
    }
    return null
}

/** Scherpe profielfoto (720×720) uit `fotos/<naam>`, pas geladen als hij bij de huidige kleine foto hoort. */
suspend fun PouleState.groteFoto(p: String): String? {
    if (proef || p in verborgen) return null
    val klein = foto(p)
    if (klein.isEmpty()) return null
    val verwacht = nl.tweededivisiepoule.app.ui.fotoSleutel(klein)
    return runCatching {
        val doc = db().collection("fotos").document(p).get().await()
        if (doc.getString("k") != verwacht) return@runCatching null
        doc.getString("f")
    }.getOrNull()?.takeIf { it.startsWith("data:image/") && it.length <= 150_000 }
}
