package nl.tweededivisiepoule.app.data

import kotlin.math.abs
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore

/*
 * "Jouw seizoen" (`wrHalf`/`wrAvail`/`wrData`/`wrTitel`/`wrClaude`/`wrZin` in de webapp, `SeizoenGegevens.swift`
 * in de iPhone-app): het seizoensoverzicht per deelnemer, na de eerste seizoenshelft en na de laatste ronde.
 */

data class RondeScore(val r: Int, val v: Int, val winst: Boolean)
data class Mooiste(val r: Int, val m: Wedstrijd, val uitslag: Pair<Int, Int>, val ook: Int)
data class Lieveling(val uitslag: String, val n: Int, val raak: Int)
data class ClubGem(val club: String, val gem: Double)
data class Maat(val q: String, val n: Int, val zelfde: Int, val anders: Int)
data class SeizoenGeluk(val netto: Int, val groot: GelukItem?)
data class Citaat(val t: String, val r: Int, val bron: String)

data class JouwSeizoen(
    val p: String,
    val tot: Int,
    val rondes: List<Int>,
    val pts: Int,
    val plek: Int,
    val winsten: Int,
    val pad: List<Int>,
    val beste: RondeScore?,
    val top3: List<RondeScore>,
    val n: Int,
    val exact: Int,
    val mooiste: Mooiste?,
    val gemGoals: Double,
    val gelijk: Int,
    val lieveling: Lieveling?,
    val lief: ClubGem?,
    val hekel: ClubGem?,
    val geluk: SeizoenGeluk?,
    val tweeling: Maat?,
    val tegenpool: Maat?,
)

val SEIZOEN_NAAM = mapOf("half" to "Jouw eerste seizoenshelft", "eind" to "Jouw seizoen")

/** Halverwege = de middelste ronde (34 rondes → ronde 17), zoals de seizoensprijzen. */
fun PouleState.seizoenHelft(): Int {
    val n = rondeNummers
    if (n.isEmpty()) return 0
    return n[maxOf(0, n.size / 2 - 1)]
}

private fun PouleState.seizoenRondeAf(r: Int): Boolean {
    val ms = wedstrijden(r).filter { !Tijd.uitgesteld(it) }
    return ms.isNotEmpty() && ms.all { parseScore(it.result) != null }
}

/** `wrAvail`: welke versie er is (eind gaat voor half): soort + t/m ronde. */
fun PouleState.seizoenBeschikbaar(): Pair<String, Int>? {
    val n = rondeNummers
    val max = n.lastOrNull() ?: return null
    if (seizoenRondeAf(max)) return "eind" to max
    val h = seizoenHelft()
    if (n.filter { it <= h }.all { seizoenRondeAf(it) }) return "half" to h
    return null
}

/** Kaart op Thuis: de tussenversie tot drie rondes na de helft, de eindversie blijft staan. */
fun PouleState.seizoenVoorThuis(): Pair<String, Int>? {
    val a = seizoenBeschikbaar() ?: return null
    if (a.first == "half" && laatsteAfgeslotenRonde() > a.second + 3) return null
    return a
}

private fun teken(s: Pair<Int, Int>) = if (s.first > s.second) 1 else if (s.first < s.second) -1 else 0

fun PouleState.jouwSeizoen(p: String, tot: Int, g: Geluk? = null): JouwSeizoen {
    val aantal = spelers.size
    val rs = rondeNummers.filter { r -> r <= tot && wedstrijden(r).any { parseScore(it.result) != null } }
    val rk = stand(tot = tot, metExtras = false)
    val mijn = rk.firstOrNull { it.p == p }
    val pad = rs.map { r -> stand(tot = r, metExtras = false).firstOrNull { it.p == p }?.rank ?: aantal }
    val scores = rs.map { r -> RondeScore(r, rondePunten(r, p, liveMee = false), p in rondeWinnaars(r)) }
    val beste = scores.fold(null as RondeScore?) { b, s -> if (b == null || s.v > b.v) s else b }
    val top3 = scores.sortedWith(compareByDescending<RondeScore> { it.v }.thenBy { it.r }).take(3)

    var n = 0
    var exact = 0
    var goals = 0
    var gelijk = 0
    var mooiste: Mooiste? = null
    val freq = linkedMapOf<String, IntArray>() // n, raak
    val club = linkedMapOf<String, IntArray>() // n, pts
    val maten = mutableMapOf<String, IntArray>() // n, zelfde, anders
    val gespeeld = rs.flatMap { r -> wedstrijden(r).map { r to it } }
    val punten = metKern {
        gespeeld.associate { (r, m) ->
            m.id to (voorspelling(r, p)?.let { uitlegJson(m.alsJsonObject().toString(), it.alsJsonObject().toString())?.pts } ?: 0)
        }
    }
    for ((r, m) in gespeeld) {
        val res = parseScore(m.result) ?: continue
        val ps = parseScore(voorspelling(r, p)?.scores?.get(m.id)) ?: continue
        n++
        goals += ps.first + ps.second
        if (ps.first == ps.second) gelijk++
        val k = "${ps.first}-${ps.second}"
        val raak = ps == res
        val f = freq.getOrPut(k) { IntArray(2) }
        f[0]++
        if (raak) f[1]++
        val pts = punten[m.id] ?: 0
        for (t in listOf(m.home, m.away)) {
            val c = club.getOrPut(t) { IntArray(2) }
            c[0]++
            c[1] += pts
        }
        val anderen = spelers.filter { it != p }.mapNotNull { q -> parseScore(voorspelling(r, q)?.scores?.get(m.id))?.let { q to it } }
        for ((q, v) in anderen) {
            val o = maten.getOrPut(q) { IntArray(3) }
            o[0]++
            if (v == ps) o[1]++
            if (teken(v) != teken(ps)) o[2]++
        }
        if (raak) {
            exact++
            val ook = anderen.count { it.second == res }
            val t = mooiste
            if (t == null || ook < t.ook || (ook == t.ook && res.first + res.second > t.uitslag.first + t.uitslag.second)) {
                mooiste = Mooiste(r, m, res, ook)
            }
        }
    }
    val volgorde = freq.keys.toList()
    val fk = volgorde.withIndex().sortedWith(
        compareByDescending<IndexedValue<String>> { freq[it.value]!![0] }.thenByDescending { freq[it.value]!![1] }.thenBy { it.index },
    ).firstOrNull()?.value
    val cl = club.entries.withIndex().filter { it.value.value[0] >= 3 }
        .map { it.index to ClubGem(it.value.key, it.value.value[1].toDouble() / it.value.value[0]) }
        .sortedWith(compareByDescending<Pair<Int, ClubGem>> { it.second.gem }.thenBy { it.first })
        .map { it.second }

    val gg = g ?: geluk()
    val gl = if (gg.gebruikt > 0) {
        val its = gg.spelers[p]?.items.orEmpty().filter { it.r <= tot }
        val groot = its.filter { it.netto != 0 }.sortedWith(compareByDescending<GelukItem> { abs(it.netto) }.thenByDescending { it.r }).firstOrNull()
        SeizoenGeluk(its.sumOf { it.netto }, groot)
    } else {
        null
    }

    val ms = spelers.filter { it != p }.mapNotNull { q ->
        val o = maten[q] ?: return@mapNotNull null
        if (o[0] < 5) null else Maat(q, o[0], o[1], o[2])
    }
    val tweeling = ms.withIndex().sortedWith(
        compareByDescending<IndexedValue<Maat>> { it.value.zelfde }
            .thenByDescending { it.value.zelfde.toDouble() / it.value.n }
            .thenBy { it.index },
    ).firstOrNull()?.value
    val tegenpool = ms.withIndex().filter { it.value.q != tweeling?.q }
        .sortedWith(compareByDescending<IndexedValue<Maat>> { it.value.anders.toDouble() / it.value.n }.thenBy { it.index })
        .firstOrNull()?.value

    return JouwSeizoen(
        p = p, tot = tot, rondes = rs, pts = mijn?.pts ?: 0, plek = mijn?.rank ?: aantal, winsten = mijn?.medals ?: 0,
        pad = pad, beste = beste, top3 = top3, n = n, exact = exact, mooiste = mooiste,
        gemGoals = if (n > 0) goals.toDouble() / n else 0.0, gelijk = gelijk,
        lieveling = fk?.let { Lieveling(it, freq[it]!![0], freq[it]!![1]) },
        lief = cl.firstOrNull(), hekel = if (cl.size > 1) cl.last() else null, geluk = gl,
        tweeling = tweeling, tegenpool = tegenpool,
    )
}

/** `wrTitel`: de eerste titel waarin deze deelnemer (gedeeld) de beste is. */
fun PouleState.seizoenTitel(p: String, tot: Int, g: Geluk? = null): String {
    val gg = g ?: geluk()
    val alle = spelers.associateWith { jouwSeizoen(it, tot, gg) }
    val titels: List<Triple<String, (JouwSeizoen) -> Double?, Boolean>> = listOf(
        Triple("De Koploper", { s -> if (s.plek == 1) 1.0 else 0.0 }, false),
        Triple("Het Orakel", { s -> s.exact.toDouble() }, false),
        Triple("De Rondekoning", { s -> s.winsten.toDouble() }, false),
        Triple("De Gelukzak", { s -> s.geluk?.netto?.toDouble() }, false),
        Triple("De Optimist", { s -> if (s.n > 0) s.gemGoals else null }, false),
        Triple("Het Slot op de Deur", { s -> if (s.n > 0) s.gemGoals else null }, true),
        Triple("De Gelijkspelkoning", { s -> s.gelijk.toDouble() }, false),
        Triple("De Pechvogel", { s -> s.geluk?.netto?.toDouble() }, true),
    )
    val mijn = alle[p] ?: return "De Volhouder"
    for ((titel, f, laag) in titels) {
        val v = f(mijn) ?: continue
        if (!laag && v == 0.0) continue
        val waarden = spelers.mapNotNull { alle[it]?.let(f) }
        val grens = (if (laag) waarden.minOrNull() else waarden.maxOrNull()) ?: continue
        if (v == grens) return titel
    }
    return "De Volhouder"
}

/** `wrClaude`: leukste plaagstoot en mooiste compliment, gekozen door Claude bij de seizoensprijzen. */
fun PouleState.seizoenClaude(p: String, soort: String): Pair<Citaat?, Citaat?> {
    val c = seizoen[prijzenId(soort)]?.get("claude").alsKaart()[p].alsKaart()
    fun citaat(x: Any?): Citaat? {
        val d = x.alsKaart()
        val t = d["t"].alsTekst().takeIf { it.isNotEmpty() } ?: return null
        return Citaat(t, d["r"].alsGetal()?.toInt() ?: 0, d["bron"].alsTekst().ifEmpty { "terugblik" })
    }
    return citaat(c["roast"]) to citaat(c["compliment"])
}

/** `wrZin`: de persoonlijke zin op het slotscherm. */
fun PouleState.seizoenZin(p: String, soort: String): String =
    seizoen[prijzenId(soort)]?.get("zinnen").alsKaart()[p].alsTekst()
