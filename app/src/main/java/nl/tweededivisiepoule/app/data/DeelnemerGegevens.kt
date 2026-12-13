package nl.tweededivisiepoule.app.data

import java.text.Normalizer
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.StandRij
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

/*
 * Gegevens voor de pagina van één deelnemer (`playerStats`, `playerModal`, `predRoundModal` in de webapp).
 * Alleen wedstrijden die al begonnen zijn tellen mee: voorspellingen van open wedstrijden blijven geheim.
 */

/** Soort voorspelling (`PCATS`/`catKey`). */
enum class Soort(val titel: String) {
    EXACT("Exacte uitslag"),
    PLUS("Winnaar of gelijkspel + goals"),
    WINNAAR("Winnaar goed"),
    HALF("Goals van één ploeg"),
    NIETS("Niets goed"),
    LEEG("Niet ingevuld");

    companion object {
        fun van(c: PouleKern.Uitkomst): Soort = when {
            c.base >= 10 -> EXACT
            c.base >= 7 -> PLUS
            c.base >= 5 -> WINNAAR
            c.base > 0 -> HALF
            c.cat == "Niet ingevuld" -> LEEG
            else -> NIETS
        }
    }
}

data class DeelnemerRonde(
    val r: Int,
    val pts: Int,
    /** Er is minstens één uitslag. */
    val iets: Boolean,
    /** Alle uitslagen bekend en alles op slot. */
    val klaar: Boolean,
    val medaille: Boolean,
)

data class Voltreffer(val r: Int, val m: Wedstrijd, val goals: Int, val uitkomst: PouleKern.Uitkomst)

data class DeelnemerStats(
    val rondes: List<DeelnemerRonde> = emptyList(),
    val soorten: Map<Soort, Int> = emptyMap(),
    val vaakst: Pair<String, Int>? = null,
    val thuis: Int = 0,
    val gelijk: Int = 0,
    val uit: Int = 0,
    val aantal: Int = 0,
    val exact: Int = 0,
    val voltreffer: Voltreffer? = null,
    val beste: DeelnemerRonde? = null,
    val slechtste: DeelnemerRonde? = null,
)

fun PouleState.deelnemerStats(p: String): DeelnemerStats {
    val rondes = mutableListOf<DeelnemerRonde>()
    val soorten = mutableMapOf<Soort, Int>()
    val freq = mutableMapOf<String, Int>()
    var thuis = 0
    var gelijk = 0
    var uit = 0
    var aantal = 0
    var exact = 0
    var voltreffer: Voltreffer? = null
    metKern {
        for (r in rondeNummers) {
            val alle = wedstrijden(r)
            val ms = alle.filter { Tijd.opSlot(it, tikMs) }
            if (ms.isEmpty()) continue
            val v = voorspelling(r, p)
            val vJs = v?.alsJsonObject()?.toString()
            var pts = 0
            var iets = false
            for (m in ms) {
                parseScore(v?.scores?.get(m.id))?.let { (h, a) ->
                    aantal++
                    freq["$h-$a"] = (freq["$h-$a"] ?: 0) + 1
                    when {
                        h > a -> thuis++
                        h < a -> uit++
                        else -> gelijk++
                    }
                }
                if (parseScore(m.result) == null) continue
                val c = uitlegJson(m.alsJsonObject().toString(), vJs) ?: continue
                iets = true
                pts += c.pts
                val k = Soort.van(c)
                soorten[k] = (soorten[k] ?: 0) + 1
                if (k == Soort.EXACT) {
                    val res = parseScore(m.result) ?: continue
                    exact++
                    val g = res.first + res.second
                    val b = voltreffer
                    val beter = b == null || g > b.goals || (g == b.goals && Tijd.aftrap(m) > Tijd.aftrap(b.m))
                    if (beter) voltreffer = Voltreffer(r, m, g, c)
                }
            }
            val compleet = alle.isNotEmpty() && alle.all { parseScore(it.result) != null }
            val klaar = compleet && alle.all { Tijd.opSlot(it, tikMs) }
            rondes += DeelnemerRonde(r, pts, iets, klaar, rondeWinnaars(r).contains(p))
        }
    }
    val top = freq.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).firstOrNull()
    val klaar = rondes.filter { it.klaar }
    return DeelnemerStats(
        rondes = rondes,
        soorten = soorten,
        vaakst = top?.let { it.key to it.value },
        thuis = thuis,
        gelijk = gelijk,
        uit = uit,
        aantal = aantal,
        exact = exact,
        voltreffer = voltreffer,
        beste = klaar.maxByOrNull { it.pts },
        slechtste = klaar.minByOrNull { it.pts },
    )
}

/** Plek, punten en medailles in de vaste stand (met extra punten). */
fun PouleState.standVan(p: String): StandRij? =
    stand(tot = laatsteAfgeslotenRonde(), metExtras = true).firstOrNull { it.p == p }

// ---------- Zoeken ----------

data class ZoekUitkomst(
    val deelnemers: List<String> = emptyList(),
    val clubs: List<String> = emptyList(),
    val voetballers: List<Pair<String, String>> = emptyList(),
    val wedstrijden: List<Pair<Int, Wedstrijd>> = emptyList(),
) {
    val isLeeg: Boolean get() = deelnemers.isEmpty() && clubs.isEmpty() && voetballers.isEmpty() && wedstrijden.isEmpty()
}

private fun vouw(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "").lowercase().trim()

/** Zoekt op deelnemers (ook bijnaam), clubs, voetballers en wedstrijden/rondes (`ZoekGegevens.swift`). */
fun PouleState.zoek(tekst: String): ZoekUitkomst {
    val z = vouw(tekst)
    if (z.isEmpty()) return ZoekUitkomst()
    val past: (String) -> Boolean = { vouw(it).contains(z) }
    val deelnemers = spelers.filter { past(it) || past(naam(it)) }
    val gevondenClubs = clubs.filter(past)
    val voetballers = mutableListOf<Pair<String, String>>()
    buiten@ for (c in clubs) {
        for (s in selectie(c).flatMap { it.namen }) {
            if (past(s)) {
                voetballers += c to s
                if (voetballers.size >= 30) break@buiten
            }
        }
    }
    val treffers = mutableListOf<Pair<Int, Wedstrijd>>()
    val rondeNr = z.toIntOrNull()?.takeIf { rondes.containsKey(it) }
        ?: z.removePrefix("ronde").trim().takeIf { z.startsWith("ronde") }?.toIntOrNull()?.takeIf { rondes.containsKey(it) }
    if (rondeNr != null) {
        wedstrijden(rondeNr).take(15).forEach { treffers += rondeNr to it }
    } else {
        buiten@ for (r in rondeNummers.reversed()) {
            for (m in wedstrijden(r)) {
                if (past(m.home) || past(m.away)) {
                    treffers += r to m
                    if (treffers.size >= 15) break@buiten
                }
            }
        }
    }
    return ZoekUitkomst(deelnemers, gevondenClubs, voetballers, treffers)
}
