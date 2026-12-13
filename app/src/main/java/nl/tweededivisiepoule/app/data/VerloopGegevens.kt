package nl.tweededivisiepoule.app.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

/**
 * Verloop van de ronde (`roundTimeline` in de webapp, `VerloopGegevens.swift` in de iPhone-app): de ronde
 * nagespeeld uit de doelpunten met minuut (live: Flashscore, daarna het verslag), met per moment de
 * rondepunten en de plek van iedere speler. Klok = aftrap + minuut (+15 minuten rust na minuut 45);
 * het laatste moment is altijd de echte (live) stand.
 */
data class VerloopMoment(
    val nr: Int,
    val t: Long,
    val label: String,
    /** ko, goal, end of nu */
    val soort: String,
    val punten: Map<String, Int>,
    val plek: Map<String, Int>,
)

private data class Stap(
    val t: Long,
    val m: Wedstrijd,
    val k: String,
    val h: Int = 0,
    val a: Int = 0,
    val sh: String = "",
    val sa: String = "",
    val naam: String = "",
)

fun PouleState.rondeVerloop(r: Int): List<VerloopMoment> {
    val nu = tikMs
    val ms = wedstrijden(r).filter { Tijd.begonnen(it, nu) }
    if (ms.isEmpty()) return emptyList()

    val stappen = mutableListOf<Stap>()
    for (m in ms) {
        val ko = Tijd.aftrap(m)
        val isLive = parseScore(m.result) == null && !handmatigLive
        val fs = if (handmatigLive) {
            emptyList()
        } else {
            leesGebeurtenissen(liveFs[m.id]?.get("ev")).map { e ->
                val club = if (e.s == "a") m.away else m.home
                e.copy(p = if (e.p.isEmpty()) "" else volledigeNaam(e.p, club))
            }
        }
        val ev = if (isLive) {
            fs
        } else {
            val ruw = seizoen[verslagId(r)]?.get("m").alsKaart()[m.id].alsKaart()
            val vi = if (ruw["state"] == "niet gevonden") emptyList() else leesGebeurtenissen(ruw["ev"])
            if (vi.any { it.isDoelpunt } || fs.none { it.isDoelpunt }) vi else fs
        }
        stappen += Stap(ko, m, "ko")
        var h = 0
        var a = 0
        var sh = ""
        var sa = ""
        var laatst = ko
        for (e in ev.filter { it.isDoelpunt }) {
            val wie = if (e.k == "eigen") "Eigen doelpunt" else e.p
            if (e.voor == "h") {
                h++
                if (sh.isEmpty()) sh = wie
            } else {
                a++
                if (sa.isEmpty()) sa = wie
            }
            val mn = e.minuut
            val basis = kotlin.math.floor(mn)
            val extra = ((mn - basis) * 100).roundToLong()
            val t = min(nu, ko + ((basis.toLong() + extra + (if (basis > 45) 15 else 0)) * 60_000L))
            laatst = max(laatst, t)
            val naam = when (e.k) {
                "eigen" -> "${e.p.ifEmpty { "?" }} (eigen doelpunt)"
                "pen" -> "${e.p.ifEmpty { "?" }} (strafschop)"
                else -> e.p
            }
            stappen += Stap(t, m, "goal", h, a, sh, sa, naam)
        }
        if (!isLive && parseScore(m.result) != null) {
            stappen += Stap(min(nu, max(laatst, ko + 110 * 60_000L)), m, "end")
        }
    }
    stappen.sortWith(compareBy<Stap> { it.t }.thenBy { if (it.k == "ko") 0 else 1 })

    val preds = spelers.associateWith { voorspelling(r, it)?.alsJsonObject()?.toString() }
    val huidig = linkedMapOf<String, Wedstrijd>()
    val uit = mutableListOf<VerloopMoment>()

    return metKern {
        fun foto(t: Long, label: String, soort: String) {
            val json = huidig.values.map { it.alsJsonObject().toString() }
            val v = spelers.associateWith { p -> json.sumOf { w -> uitlegJson(w, preds[p])?.pts ?: 0 } }
            val volgorde = spelers.withIndex()
                .sortedWith(compareByDescending<IndexedValue<String>> { v[it.value] ?: 0 }.thenBy { it.index })
                .map { it.value }
            val rk = mutableMapOf<String, Int>()
            var pl = 0
            volgorde.forEachIndexed { i, p ->
                if (i == 0 || v[p] != v[volgorde[i - 1]]) pl = i + 1
                rk[p] = pl
            }
            uit += VerloopMoment(uit.size, t, label, soort, v, rk)
        }

        fun stand(m: Wedstrijd, h: Int, a: Int, sh: String, sa: String) = m.copy(
            result = "$h-$a",
            scorerHome = if (m.isWvdD) sh else "",
            scorerAway = if (m.isWvdD) sa else "",
        )

        stappen.forEachIndexed { i, e ->
            val m = e.m
            val klok = Tijd.klok(e.t)
            var label = when (e.k) {
                "ko" -> {
                    huidig[m.id] = stand(m, 0, 0, "", "")
                    "$klok · Aftrap ${m.home} – ${m.away}"
                }
                "goal" -> {
                    huidig[m.id] = stand(m, e.h, e.a, e.sh, e.sa)
                    "$klok · ${m.home} ${e.h}-${e.a} ${m.away}" + if (e.naam.isEmpty()) "" else " · ${e.naam}"
                }
                else -> {
                    huidig[m.id] = m
                    "$klok · Einde ${m.home} ${m.result} ${m.away}"
                }
            }
            // momenten op hetzelfde tijdstip worden één punt
            if (i + 1 < stappen.size && stappen[i + 1].t == e.t) return@forEachIndexed
            val zelfde = stappen.take(i + 1).filter { it.t == e.t }
            if (zelfde.size > 1 && zelfde.all { it.k == "ko" }) label = "$klok · Aftrap (${zelfde.size} wedstrijden)"
            foto(e.t, label, if (zelfde.any { it.k == "goal" }) "goal" else e.k)
        }
        // nu: alles op de echte (live) stand
        ms.forEach { huidig[it.id] = metLive(it).first }
        val eind = min(nu, stappen.maxOfOrNull { it.t } ?: nu)
        val bezig = ms.any { parseScore(it.result) == null }
        if (bezig) {
            foto(nu, "${Tijd.klok(nu)} · Nu", "nu")
        } else {
            val laatste = uit.lastOrNull()
            if (laatste != null) {
                foto(eind, laatste.label, laatste.soort)
                if (uit.size > 1) {
                    // na afloop: het laatste moment niet dubbel
                    val echt = uit.removeAt(uit.lastIndex)
                    uit.removeAt(uit.lastIndex)
                    uit += echt.copy(nr = uit.size)
                }
            }
        }
        uit.toList()
    }
}

/** Wie standaard aan staat: jij en de koploper van de ronde (ben jij koploper: de nummer 2) (`tlDefault`). */
fun PouleState.verloopStandaard(v: List<VerloopMoment>): Set<String> {
    val eind = v.lastOrNull() ?: return setOf(ik)
    val leider = spelers.withIndex().filter { it.value != ik }
        .sortedWith(compareByDescending<IndexedValue<String>> { eind.punten[it.value] ?: 0 }.thenBy { it.index })
        .firstOrNull()?.value
    return setOfNotNull(ik, leider)
}

/** Wat een moment opleverde voor een speler (`tlDelta`). */
fun verloopVerschil(v: List<VerloopMoment>, i: Int, p: String): Int {
    if (i <= 0 || i !in v.indices) return 0
    return (v[i].punten[p] ?: 0) - (v[i - 1].punten[p] ?: 0)
}
