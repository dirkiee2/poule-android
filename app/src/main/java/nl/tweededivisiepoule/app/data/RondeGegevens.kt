package nl.tweededivisiepoule.app.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Ronde
import nl.tweededivisiepoule.app.model.StandRij
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

// Hulp voor het tabblad Ronde (zoals PouleData, TussenstandGegevens en RondePlaatjeGegevens in de iPhone-app).

/** Heeft deze deelnemer deze wedstrijd ingevuld? (ook als de uitslag zelf nog verborgen is: `predstatus`) */
fun PouleState.ingevuld(r: Int, p: String, mid: String): Boolean {
    if (parseScore(voorspelling(r, p)?.scores?.get(mid)) != null) return true
    return predStatus[PouleState.sleutel(r, p)]?.filled?.contains(mid) == true
}

/** Staat er nog iets in de vakjes dat niet is opgeslagen? */
fun PouleState.heeftConcept(r: Int, mid: String): Boolean =
    concepten[r]?.scores?.containsKey(mid) == true || concepten[r]?.makers?.containsKey(mid) == true

/** Wordt deze ronde nu gespeeld (wedstrijd vandaag of in de laatste 4 uur begonnen, `playingNow`)? */
fun PouleState.wordtGespeeld(r: Int): Boolean {
    val nu = tikMs
    val vandaag = Tijd.dag(nu)
    return wedstrijden(r).any { m ->
        val k = Tijd.aftrap(m)
        k <= nu && (Tijd.dag(k) == vandaag || nu - k < 14_400_000L)
    }
}

// ---------- Tussenstand zelf invullen (alleen als de beheerder live standen op handmatig zet) ----------

data class TussenstandConcept(val h: String, val a: String, val sh: String, val sa: String)

/** Mag ik de tussenstand van deze wedstrijd invullen (`liveCell`)? */
fun PouleState.magTussenstand(m: Wedstrijd): Boolean =
    handmatigLive && ik in spelers && Tijd.begonnen(m, tikMs) && parseScore(m.result) == null

fun PouleState.tussenstandConcept(r: Int, m: Wedstrijd): TussenstandConcept {
    val l = handmatigRuw[Ronde.docId(r)]?.get(m.id).orEmpty()
    val s = parseScore(l["score"] as? String)
    return TussenstandConcept(
        h = s?.first?.toString().orEmpty(),
        a = s?.second?.toString().orEmpty(),
        sh = l["sh"] as? String ?: "",
        sa = l["sa"] as? String ?: "",
    )
}

/** Leeg = tussenstand wissen. Gooit een fout met een Nederlandse tekst (`saveLive`). */
suspend fun PouleState.slaTussenstandOp(r: Int, m: Wedstrijd, h0: String, a0: String, sh: String, sa: String) {
    if (!Tijd.begonnen(m, tikMs)) throw IllegalStateException("Deze wedstrijd is nog niet begonnen.")
    val h = h0.trim()
    val a = a0.trim()
    val hi = h.toIntOrNull()
    val ai = a.toIntOrNull()
    val waarde: Any = when {
        h.isEmpty() && a.isEmpty() -> FieldValue.delete()
        hi != null && ai != null && hi in 0..99 && ai in 0..99 -> buildMap<String, Any> {
            put("score", "$hi-$ai")
            put("by", ik)
            put("at", FieldValue.serverTimestamp())
            if (m.isWvdD) {
                put("sh", if (hi > 0) sh.trim() else "")
                put("sa", if (ai > 0) sa.trim() else "")
            }
        }
        else -> throw IllegalStateException("Vul beide scores in.")
    }
    if (proef) throw IllegalStateException("Voorbeeldmodus: er is niets opgeslagen.")
    db().collection("live").document(Ronde.docId(r))
        .set(mapOf("round" to r, "scores" to mapOf(m.id to waarde)), SetOptions.merge())
        .await()
}

// ---------- Rondeoverzicht als plaatje (`recapCanvas`) ----------

data class RondePlaatje(
    val r: Int,
    val datum: String,
    val klaar: Boolean,
    val rijen: List<Rij>,
    val top: Int,
    val winnaars: List<String>,
    val beste: List<BesteGroep>,
    val meerBeste: Int,
    val stijgers: List<Stijger>,
    val stijging: Int,
    val stand: List<StandRij>,
) {
    data class Rij(val p: String, val pts: Int, val exact: Int)
    data class BesteGroep(val namen: List<String>, val score: String, val wedstrijd: String, val pts: Int, val waarom: String)
    data class Stijger(val p: String, val van: Int, val naar: Int)
}

/** "Piet, Klaas en Jan". */
fun enLijst(a: List<String>): String = when (a.size) {
    0 -> ""
    1 -> a[0]
    else -> a.dropLast(1).joinToString(", ") + " en " + a.last()
}

/** Waarom zoveel punten: "exacte uitslag + 1 doelpuntenmaker" (`why`). */
fun waaromTekst(c: PouleKern.Uitkomst): String {
    val sc = when {
        c.hitH && c.hitA -> "beide doelpuntenmakers"
        c.hitH || c.hitA -> "1 doelpuntenmaker"
        else -> ""
    }
    return c.cat.lowercase() + if (sc.isEmpty()) "" else " + $sc"
}

fun PouleState.rondePlaatje(r: Int): RondePlaatje {
    val ms = wedstrijden(r)
    val gespeeld = ms.filter { parseScore(it.result) != null }
    val exact = mutableMapOf<String, Int>()
    data class Kandidaat(val p: String, val m: Wedstrijd, val c: PouleKern.Uitkomst, val s: String)
    var beste = mutableListOf<Kandidaat>()
    val vJs = spelers.associateWith { voorspelling(r, it)?.alsJsonObject()?.toString() }
    metKern {
        for (m in gespeeld) {
            val mJs = m.alsJsonObject().toString()
            for (p in spelers) {
                val s = voorspelling(r, p)?.scores?.get(m.id)
                if (s.isNullOrEmpty()) continue
                val c = uitlegJson(mJs, vJs[p]) ?: continue
                if (c.perfect) exact[p] = (exact[p] ?: 0) + 1
                if (beste.isEmpty() || c.pts > beste[0].c.pts) {
                    beste = mutableListOf(Kandidaat(p, m, c, s))
                } else if (c.pts == beste[0].c.pts) {
                    beste += Kandidaat(p, m, c, s)
                }
            }
        }
    }
    if ((beste.firstOrNull()?.c?.pts ?: 0) <= 0) beste = mutableListOf()
    val rijen = spelers.map { RondePlaatje.Rij(it, rondePunten(r, it, liveMee = false), exact[it] ?: 0) }
        .sortedWith(compareByDescending<RondePlaatje.Rij> { it.pts }.thenBy { it.p })
    val top = rijen.firstOrNull()?.pts ?: 0
    val winnaars = rijen.filter { it.pts == top && it.pts > 0 }.map { it.p }

    // beste voorspellingen per wedstrijd; eerst waar het het minst vaak lukte
    val volgorde = ms.withIndex().associate { it.value.id to it.index }
    val groepen = beste.groupBy { it.m.id }.values
        .sortedWith(compareBy<List<Kandidaat>> { it.size }.thenBy { volgorde[it[0].m.id] ?: 0 })
    val getoond = groepen.take(3).map { g ->
        RondePlaatje.BesteGroep(
            namen = g.map { naam(it.p) },
            score = g[0].s,
            wedstrijd = "${g[0].m.home} – ${g[0].m.away}",
            pts = g[0].c.pts,
            waarom = waaromTekst(g[0].c),
        )
    }

    // stijgers in het klassement ten opzichte van de vorige ronde
    val nu = stand(tot = r, metExtras = false)
    val stijgers = mutableListOf<RondePlaatje.Stijger>()
    var stijging = 0
    rondeNummers.filter { it < r }.lastOrNull()?.let { vorige ->
        val oud = stand(tot = vorige, metExtras = false).associate { it.p to it.rank }
        for (x in nu) {
            val o = oud[x.p] ?: continue
            val d = o - x.rank
            if (d > stijging) {
                stijging = d
                stijgers.clear()
            }
            if (d > 0 && d == stijging) stijgers += RondePlaatje.Stijger(x.p, o, x.rank)
        }
        stijgers.sortBy { it.naar }
    }
    val a = ms.firstOrNull()
    val b = ms.lastOrNull()
    val datum = when {
        a == null || b == null -> ""
        a.date == b.date -> Tijd.datumKort(a.date)
        else -> "${Tijd.datumKort(a.date)} – ${Tijd.datumKort(b.date)}"
    }
    return RondePlaatje(
        r = r,
        datum = datum,
        klaar = gespeeld.size == ms.size,
        rijen = rijen,
        top = top,
        winnaars = winnaars,
        beste = getoond,
        meerBeste = maxOf(0, groepen.size - getoond.size),
        stijgers = stijgers,
        stijging = stijging,
        stand = nu.take(3),
    )
}
