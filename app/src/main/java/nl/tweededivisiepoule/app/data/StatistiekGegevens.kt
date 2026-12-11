package nl.tweededivisiepoule.app.data

import kotlin.math.roundToInt
import kotlin.math.sqrt
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

/*
 * Statistieken, weetjes en de Luck-index (`statsData0`, `rankHistory`, `statsExtra`, `luckStats` in de webapp;
 * `StatistiekGegevens.swift` en `GelukGegevens.swift` in de iPhone-app). Alleen bevestigde uitslagen tellen
 * mee (geen live standen). Alle punten per wedstrijd worden in één rekensessie uitgerekend (snel).
 */

data class ClubGemiddelde(val club: String, val gem: Double, val n: Int)

data class WedstrijdGemiddelde(val r: Int, val m: Wedstrijd, val gem: Double)

class SpelerStat {
    var n = 0
    var exact = 0
    var toto = 0
    var gelijk = 0
    var goals = 0
    var wvdd = 0
    var solo = 0
    val club = mutableMapOf<String, Pair<Int, Int>>()
    var beste: Pair<Int, Int>? = null
    var slechtste: Pair<Int, Int>? = null
    var lieveling: ClubGemiddelde? = null
    var hekel: ClubGemiddelde? = null

    val totoProcent: Int get() = if (n > 0) (toto.toDouble() / n * 100).roundToInt() else 0
}

class Statistieken {
    val spelers = mutableMapOf<String, SpelerStat>()
    var aantal = 0
    var meestVoorspeld: List<Pair<String, Int>> = emptyList()
    var meestUitgekomen: List<Pair<String, Int>> = emptyList()
    var voorspeldThuis = 0.0
    var echtThuis = 0.0
    var moeilijkst: WedstrijdGemiddelde? = null
    var makkelijkst: WedstrijdGemiddelde? = null
}

private fun teken(x: Pair<Int, Int>) = when {
    x.first > x.second -> 1
    x.first < x.second -> -1
    else -> 0
}

private fun top3(d: Map<String, Int>): List<Pair<String, Int>> =
    d.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(3).map { it.key to it.value }

fun PouleState.statistieken(): Statistieken {
    val st = Statistieken()
    spelers.forEach { st.spelers[it] = SpelerStat() }
    val gedaan = rondeNummers.flatMap { r -> wedstrijden(r).filter { parseScore(it.result) != null }.map { r to it } }
    st.aantal = gedaan.size
    // alle punten in één keer
    val uitkomst = metKern {
        gedaan.associate { (r, m) ->
            val js = m.alsJsonObject().toString()
            m.id to spelers.associateWith { p -> voorspelling(r, p)?.let { uitlegJson(js, it.alsJsonObject().toString()) } }
        }
    }
    val voorspeld = mutableMapOf<String, Int>()
    val uitgekomen = mutableMapOf<String, Int>()
    var vH = 0
    var vN = 0
    var eH = 0
    val gemiddelden = mutableListOf<WedstrijdGemiddelde>()
    for ((r, m) in gedaan) {
        val res = parseScore(m.result) ?: continue
        uitgekomen[m.result] = (uitgekomen[m.result] ?: 0) + 1
        if (res.first > res.second) eH++
        var tot = 0
        var cnt = 0
        val goed = mutableListOf<String>()
        for (p in spelers) {
            val ps = parseScore(voorspelling(r, p)?.scores?.get(m.id)) ?: continue
            val c = uitkomst[m.id]?.get(p) ?: continue
            val q = st.spelers[p] ?: continue
            q.n++
            cnt++
            tot += c.pts
            if (c.perfect) q.exact++
            if (teken(ps) == teken(res)) {
                q.toto++
                goed += p
            }
            if (ps.first == ps.second) q.gelijk++
            q.goals += ps.first + ps.second
            if (m.isWvdD) q.wvdd += c.pts
            for (t in listOf(m.home, m.away)) {
                val k = q.club[t] ?: (0 to 0)
                q.club[t] = (k.first + c.pts) to (k.second + 1)
            }
            val sleutel = "${ps.first}-${ps.second}"
            voorspeld[sleutel] = (voorspeld[sleutel] ?: 0) + 1
            vN++
            if (ps.first > ps.second) vH++
        }
        if (goed.size == 1 && cnt >= 4) st.spelers[goed[0]]?.let { it.solo++ }
        if (cnt >= 4) gemiddelden += WedstrijdGemiddelde(r, m, tot.toDouble() / cnt)
    }
    val metUitslag = rondeNummers.filter { rondeHeeftUitslag(it) }
    for (p in spelers) {
        val q = st.spelers[p] ?: continue
        for (r in metUitslag) {
            val v = rondePunten(r, p, liveMee = false)
            if (q.beste == null || v > q.beste!!.second) q.beste = r to v
            if (q.slechtste == null || v < q.slechtste!!.second) q.slechtste = r to v
        }
        val cl = q.club.filter { it.value.second >= 3 }
            .map { ClubGemiddelde(it.key, it.value.first.toDouble() / it.value.second, it.value.second) }
            .sortedWith(compareByDescending<ClubGemiddelde> { it.gem }.thenByDescending { it.n }.thenBy { it.club })
        q.lieveling = cl.firstOrNull()
        q.hekel = if (cl.size > 1) cl.last() else null
    }
    st.meestVoorspeld = top3(voorspeld)
    st.meestUitgekomen = top3(uitgekomen)
    st.voorspeldThuis = if (vN > 0) vH.toDouble() / vN else 0.0
    st.echtThuis = if (gedaan.isEmpty()) 0.0 else eH.toDouble() / gedaan.size
    // stabiel sorteren: bij gelijk gemiddelde blijft de volgorde van het programma
    val gesorteerd = gemiddelden.sortedBy { it.gem }
    st.moeilijkst = gesorteerd.firstOrNull()
    st.makkelijkst = gesorteerd.lastOrNull()
    return st
}

/** Plek en punten per speler na elke ronde met een uitslag (`rankHistory`). */
data class StandPunt(val p: String, val r: Int, val plek: Int, val pts: Int)

fun PouleState.standVerloop(): List<StandPunt> =
    rondeNummers.filter { rondeHeeftUitslag(it) }.flatMap { r ->
        stand(tot = r, metExtras = false).map { StandPunt(it.p, r, it.rank, it.pts) }
    }

data class Weetje(val titel: String, val p: String, val tekst: String)

/** 3,4 (één decimaal, Nederlandse komma), zoals `fmt1` in de webapp. */
fun komma(x: Double): String = String.format(java.util.Locale.US, "%.1f", Math.round(x * 10) / 10.0).replace(".", ",")

/** De vier vaste weetjes bovenaan (Het Orakel, Toto-koning, Eigen koers, WvdD-expert). */
fun PouleState.feiten(st: Statistieken): List<Weetje> {
    fun leider(k: (SpelerStat) -> Double): Pair<String, Double> {
        var beste: Pair<String, Double>? = null
        for (p in spelers) {
            val v = k(st.spelers[p] ?: SpelerStat())
            if (beste == null || v > beste.second) beste = p to v
        }
        return beste ?: ("" to 0.0)
    }
    val ex = leider { it.exact.toDouble() }
    val tt = leider { if (it.n > 0) it.toto.toDouble() / it.n else 0.0 }
    val so = leider { it.solo.toDouble() }
    val wv = leider { it.wvdd.toDouble() }
    // een weetje met 0 (nog niemand) laten we weg
    return buildList {
        if (ex.second > 0) add(Weetje("Het Orakel", ex.first, "${ex.second.toInt()} exacte uitslagen"))
        if (tt.second > 0) add(Weetje("Toto-koning", tt.first, "${(tt.second * 100).roundToInt()}% juiste uitkomst"))
        if (so.second > 0) add(Weetje("Eigen koers", so.first, "${so.second.toInt()}× als enige de juiste uitkomst"))
        if (wv.second > 0) add(Weetje("WvdD-expert", wv.first, "${wv.second.toInt()} punten uit Wedstrijden van de Dag"))
    }
}

/** Extra weetjes (`statsExtra`), vanaf 4 complete rondes. */
fun PouleState.extraWeetjes(): List<Weetje> {
    val rs = rondeNummers.filter { r -> wedstrijden(r).let { ms -> ms.isNotEmpty() && ms.all { parseScore(it.result) != null } } }
    if (rs.size < 4 || spelers.isEmpty()) return emptyList()
    val uit = mutableListOf<Weetje>()
    val rp = spelers.associateWith { p -> rs.map { rondePunten(it, p, liveMee = false) } }
    fun gem(a: List<Int>) = if (a.isEmpty()) 0.0 else a.sum().toDouble() / a.size
    fun sd(a: List<Int>): Double {
        val m = gem(a)
        return sqrt(a.sumOf { (it - m) * (it - m) } / maxOf(a.size, 1))
    }
    val con = spelers.map { Triple(it, sd(rp[it].orEmpty()), gem(rp[it].orEmpty())) }.minByOrNull { it.second }!!
    uit += Weetje(
        "Meest constant",
        con.first,
        "rondes wijken gemiddeld maar ${komma(con.second)} punten af van zijn gemiddelde (${komma(con.third)})",
    )
    val vorm = spelers.map { it to rp[it].orEmpty().takeLast(3).sum() }.maxWithOrNull(compareBy<Pair<String, Int>> { it.second }.thenByDescending { spelers.indexOf(it.first) })!!
    uit += Weetje("In vorm", vorm.first, "${vorm.second} punten in de laatste 3 rondes")
    // thuis- en uitspecialist: punten voor de uitslag (zonder bonus) bij thuis- en uitwinsten
    val t = mapOf("h" to mutableMapOf<String, Pair<Int, Int>>(), "a" to mutableMapOf())
    metKern {
        for (r in rs) {
            for (m in wedstrijden(r)) {
                val x = parseScore(m.result) ?: continue
                if (x.first == x.second) continue
                val k = if (x.first > x.second) "h" else "a"
                val js = m.alsJsonObject().toString()
                for (p in spelers) {
                    val v = voorspelling(r, p) ?: continue
                    if (parseScore(v.scores[m.id]) == null) continue
                    val c = uitlegJson(js, v.alsJsonObject().toString()) ?: continue
                    val o = t[k]!![p] ?: (0 to 0)
                    t[k]!![p] = (o.first + 1) to (o.second + c.base)
                }
            }
        }
    }
    for ((k, lab, wat) in listOf(Triple("h", "Thuisspecialist", "bij thuiswinsten"), Triple("a", "Uitspecialist", "bij uitwinsten"))) {
        val kand = spelers.mapNotNull { p -> t[k]!![p]?.takeIf { it.first >= 5 }?.let { p to it.second.toDouble() / it.first } }
        kand.maxWithOrNull(compareBy<Pair<String, Double>> { it.second }.thenByDescending { spelers.indexOf(it.first) })?.let {
            uit += Weetje(lab, it.first, "gemiddeld ${komma(it.second)} punten per wedstrijd $wat")
        }
    }
    return uit
}

// MARK: - Luck-index

val GELUK_SOORTEN = listOf("eigen", "gelijk", "laat", "pen")
val GELUK_NAAM = mapOf("eigen" to "Eigen doelpunt", "gelijk" to "Late gelijkmaker", "laat" to "Late goal", "pen" to "Strafschop")

data class GelukDoelpunt(val voor: String, val minuut: Double, val minTekst: String, val wie: String, val soort: String?)
data class GelukMoment(val doelpunt: GelukDoelpunt, val d: Int)
data class GelukItem(
    val r: Int,
    val m: Wedstrijd,
    val uitslag: Pair<Int, Int>,
    val voorspeld: Pair<Int, Int>,
    val was: Int,
    val zonder: Int,
    val anders: Pair<Int, Int>,
    val momenten: List<GelukMoment>,
) {
    val netto: Int get() = was - zonder
}

class GelukSpeler {
    var eigen = 0
    var gelijk = 0
    var laat = 0
    var pen = 0
    var netto = 0
    val items = mutableListOf<GelukItem>()

    fun tel(soort: String, d: Int) {
        when (soort) {
            "eigen" -> eigen += d
            "gelijk" -> gelijk += d
            "laat" -> laat += d
            else -> pen += d
        }
        netto += d
    }

    fun van(soort: String): Int = when (soort) {
        "eigen" -> eigen
        "gelijk" -> gelijk
        "laat" -> laat
        else -> pen
    }
}

class Geluk {
    val spelers = mutableMapOf<String, GelukSpeler>()
    var gebruikt = 0
    var totaal = 0
}

/** Doelpunten uit het verslag, met soort gelukstreffer (`luckGoals`); null als het verslag niet bij de uitslag past. */
fun gelukDoelpunten(uitslag: Pair<Int, Int>, ev: List<Gebeurtenis>): List<GelukDoelpunt>? {
    if (ev.isEmpty()) return null
    var h = 0
    var a = 0
    val uit = mutableListOf<GelukDoelpunt>()
    for (e in ev.filter { it.isDoelpunt }) {
        val f = e.voor
        if (f == "h") h++ else a++
        val laat = e.minuut >= 86
        val soort = when {
            e.k == "eigen" -> "eigen"
            laat && h == a -> "gelijk"
            laat -> "laat"
            e.k == "pen" -> "pen"
            else -> null
        }
        uit += GelukDoelpunt(f, e.minuut, e.t.filter { it.isDigit() || it == '+' }, e.p, soort)
    }
    return if (h == uitslag.first && a == uitslag.second) uit else null
}

fun PouleState.geluk(): Geluk {
    val g = Geluk()
    spelers.forEach { g.spelers[it] = GelukSpeler() }
    metKern {
        for (r in rondeNummers) {
            for (m in wedstrijden(r)) {
                val res = parseScore(m.result) ?: continue
                g.totaal++
                val x = seizoen[verslagId(r)]?.get("m").alsKaart()[m.id].alsKaart()
                if (x.isEmpty() || x["state"] == "niet gevonden") continue
                val gl = gelukDoelpunten(res, leesGebeurtenissen(x["ev"])) ?: continue
                g.gebruikt++
                val treffers = GELUK_SOORTEN.flatMap { k -> gl.filter { it.soort == k } }
                if (treffers.isEmpty()) continue
                for (p in spelers) {
                    val v = voorspelling(r, p)
                    val ps = parseScore(v?.scores?.get(m.id)) ?: continue
                    val vjs = v?.alsJsonObject()?.toString()
                    fun basis(u: Pair<Int, Int>): Int =
                        uitlegJson(m.copy(result = "${u.first}-${u.second}").alsJsonObject().toString(), vjs)?.base ?: 0
                    val was = basis(res)
                    var voor = was
                    val weg = mutableListOf<GelukDoelpunt>()
                    val momenten = mutableListOf<GelukMoment>()
                    for (d in treffers) {
                        weg += d
                        val alt = (res.first - weg.count { it.voor == "h" }) to (res.second - weg.count { it.voor == "a" })
                        val na = basis(alt)
                        val verschil = voor - na
                        momenten += GelukMoment(d, verschil)
                        g.spelers[p]?.tel(d.soort ?: "pen", verschil)
                        voor = na
                    }
                    val anders = (res.first - treffers.count { it.voor == "h" }) to (res.second - treffers.count { it.voor == "a" })
                    g.spelers[p]?.items?.add(GelukItem(r, m, res, ps, was, voor, anders, momenten.sortedBy { it.doelpunt.minuut }))
                }
            }
        }
    }
    return g
}

/** Alle verslagen van rondes met een uitslag (voor de Luck-index). */
fun PouleState.volgVerslagenMetUitslag() {
    rondeNummers.filter { r -> wedstrijden(r).any { parseScore(it.result) != null } }.forEach { volgSeizoen(verslagId(it)) }
}
