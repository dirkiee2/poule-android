package nl.tweededivisiepoule.app.data

import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.pad2
import nl.tweededivisiepoule.app.model.parseScore

/*
 * Wedstrijdverslagen (`season/verslag-rXX`, van VI.nl of als reserve Flashscore), tijdens de wedstrijd het
 * live verloop van Flashscore (`season/live-fs`), video's van Eyecons (`season/video-rXX`) en statistieken
 * (`season/stats-rXX`). Zelfde regels als `vsRep`/`verslagModal`/`statsView` in de webapp en
 * VerslagGegevens.swift in de iPhone-app.
 */

/** Leest een Firestore-waarde als tekst-sleutelkaart. */
@Suppress("UNCHECKED_CAST")
fun Any?.alsKaart(): Map<String, Any?> =
    (this as? Map<*, *>)?.entries?.mapNotNull { (k, v) -> (k as? String)?.let { it to v } }?.toMap().orEmpty()

/** Leest een Firestore-waarde als lijst van kaarten. */
fun Any?.alsKaarten(): List<Map<String, Any?>> =
    (this as? List<*>)?.map { it.alsKaart() }.orEmpty()

/** Getal of tekst als tekst ("7", 7 of 7L -> "7"). */
fun Any?.alsTekst(): String = when (this) {
    null -> ""
    is String -> this
    is Double -> if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()
    is Float -> if (this % 1f == 0f) this.toLong().toString() else this.toString()
    is Number -> this.toString()
    else -> this.toString()
}

fun Any?.alsGetal(): Double? = when (this) {
    is Number -> this.toDouble()
    is String -> this.replace(',', '.').takeWhile { it.isDigit() || it == '.' }.toDoubleOrNull()
    else -> null
}

data class Gebeurtenis(
    val nr: Int,
    /** Minuut zoals "45+2'". */
    val t: String,
    /** goal, pen, eigen, mis, geel, rood, geelrood, wissel */
    val k: String,
    /** "h" of "a" */
    val s: String,
    val p: String,
    /** Assist, of wie eruit ging bij een wissel. */
    val x: String,
) {
    val isDoelpunt: Boolean get() = k == "goal" || k == "pen" || k == "eigen"

    /** Voor welke ploeg telt het doelpunt (een eigen doelpunt telt voor de tegenstander). */
    val voor: String get() = if (k == "eigen") (if (s == "h") "a" else "h") else s

    val minuut: Double get() = minuut(t)

    companion object {
        /** "45+2'" -> 45,02 (`vsMin`). */
        fun minuut(t: String): Double {
            val delen = t.split("+", limit = 2)
            val hoofd = delen.firstOrNull()?.filter { it.isDigit() }?.toDoubleOrNull() ?: 0.0
            val extra = delen.getOrNull(1)?.filter { it.isDigit() }?.toDoubleOrNull() ?: 0.0
            return hoofd + extra / 100.0
        }
    }
}

data class OpstellingSpeler(val n: String, val nr: String, val p: String = "")

data class Opstelling(
    val basis: List<OpstellingSpeler>,
    val bank: List<OpstellingSpeler>,
    val formatie: String,
)

data class Verslag(
    /** klaar, bezig, rust, gepland, uitgesteld, gestaakt */
    val staat: String,
    val score: Pair<Int, Int>?,
    val rust: String,
    val gebeurtenissen: List<Gebeurtenis>,
    val opstelling: Pair<Opstelling, Opstelling>?,
    /** "VI.nl" of "Flashscore" */
    val bron: String,
    val url: String,
    val live: Boolean,
    val minuut: String,
)

/** Regel in het compacte verloop: doelpunten en rode kaarten met tussenstand. */
data class CompactRegel(
    val nr: Int,
    val minuut: String,
    val club: String,
    val speler: String,
    val soort: String,
    val stand: String,
) {
    val isDoelpunt: Boolean get() = soort == "goal" || soort == "pen" || soort == "eigen"
}

data class Video(
    val slug: String,
    val titel: String,
    val soort: String,
    val lang: Boolean,
    val duur: String,
    val thumb: String = "",
) {
    val label: String
        get() = if (soort == "interview") "Interview" else if (lang) "Lange samenvatting" else "Samenvatting"

    /** Webadres van de video bij Eyecons. */
    val url: String
        get() = "https://www.eyecons.com/videos/" + android.net.Uri.encode(slug, "-_.~")

    /** Voorbeeldplaatje op de gewenste breedte. */
    fun plaatje(breed: Int): String? =
        if (thumb.startsWith("https://")) thumb.replace(Regex("""width=\d+"""), "width=$breed") else null
}

data class WedstrijdStat(
    val id: String,
    val label: String,
    val h: String,
    val a: String,
    val hv: Double,
    val av: Double,
)

sealed interface StatsStaat {
    data object Niet : StatsStaat
    data object Geen : StatsStaat
    data class Wacht(val bezig: Boolean) : StatsStaat
    data class Ok(
        val groepen: List<Pair<String, List<WedstrijdStat>>>,
        val live: Boolean,
        val bijgewerkt: String,
    ) : StatsStaat
}

fun verslagId(r: Int): String = "verslag-r" + pad2(r)
fun videoId(r: Int): String = "video-r" + pad2(r)
fun statsId(r: Int): String = "stats-r" + pad2(r)

fun leesGebeurtenissen(ruw: Any?): List<Gebeurtenis> =
    ruw.alsKaarten().mapIndexed { i, e ->
        Gebeurtenis(
            nr = i,
            t = e["t"].alsTekst(),
            k = e["k"].alsTekst(),
            s = e["s"].alsTekst().ifEmpty { "h" },
            p = e["p"].alsTekst(),
            x = e["x"].alsTekst(),
        )
    }

private fun leesKant(ruw: Any?): Opstelling? {
    if (ruw !is Map<*, *>) return null
    val d = ruw.alsKaart()
    fun spelers(x: Any?) = x.alsKaarten().map { s ->
        OpstellingSpeler(n = s["n"].alsTekst(), nr = s["nr"].alsTekst(), p = s["p"].alsTekst())
    }
    return Opstelling(basis = spelers(d["xi"]), bank = spelers(d["bank"]), formatie = d["f"].alsTekst())
}

private fun leesOpstelling(vi: Map<String, Any?>?): Pair<Opstelling, Opstelling>? {
    val lu = vi?.get("lu").alsKaart()
    val h = leesKant(lu["h"]) ?: return null
    val a = leesKant(lu["a"]) ?: return null
    if (h.basis.isEmpty() && a.basis.isEmpty()) return null
    return h to a
}

/** Ruwe gegevens van één wedstrijd uit `season/verslag-rXX`. */
fun PouleState.verslagRuw(r: Int, m: Wedstrijd): Map<String, Any?>? =
    seizoen[verslagId(r)]?.get("m").alsKaart()[m.id]?.alsKaart()?.takeIf { it.isNotEmpty() }

/** Het verslag van een wedstrijd; tijdens de wedstrijd (live automatisch) het verloop van Flashscore. */
fun PouleState.verslag(r: Int, m: Wedstrijd): Verslag? {
    val ruw = verslagRuw(r, m)
    val vi = if (ruw?.get("state") == "niet gevonden") null else ruw
    val opst = leesOpstelling(vi)
    val f = liveFs[m.id]
    if (!handmatigLive && Tijd.begonnen(m, tikMs) && parseScore(m.result) == null && f != null &&
        f["score"] is String && ((f["st"] as? Number)?.toInt() ?: 0) >= 2 && vi?.get("state") != "klaar"
    ) {
        val st = (f["st"] as? Number)?.toInt() ?: 0
        val stage = (f["stage"] as? Number)?.toInt() ?: 0
        val staat = if (st == 3) "klaar" else if (stage == 38) "rust" else "bezig"
        val ev = leesGebeurtenissen(f["ev"]).map { e ->
            val club = if (e.s == "a") m.away else m.home
            e.copy(
                p = if (e.p.isEmpty()) "" else volledigeNaam(e.p, club),
                x = if (e.x.isEmpty()) "" else volledigeNaam(e.x, club),
            )
        }
        return Verslag(
            staat = staat,
            score = parseScore(f["score"] as? String),
            rust = "",
            gebeurtenissen = ev,
            opstelling = opst,
            bron = "Flashscore",
            url = "",
            live = true,
            minuut = live(m)?.minuut.orEmpty(),
        )
    }
    if (vi == null) return null
    return Verslag(
        staat = vi["state"].alsTekst(),
        score = parseScore((vi["score"] as? String) ?: m.result),
        rust = vi["ht"].alsTekst(),
        gebeurtenissen = leesGebeurtenissen(vi["ev"]),
        opstelling = opst,
        bron = if (vi["src"] == "fs") "Flashscore" else "VI.nl",
        url = vi["url"].alsTekst(),
        live = false,
        minuut = "",
    )
}

/** Samenvattingen en interviews van Eyecons (`season/video-rXX`). */
fun PouleState.videos(r: Int, m: Wedstrijd): List<Video> =
    seizoen[videoId(r)]?.get("m").alsKaart()[m.id].alsKaarten().mapNotNull { v ->
        val slug = v["slug"].alsTekst()
        if (slug.isEmpty()) {
            null
        } else {
            Video(
                slug = slug,
                titel = v["title"].alsTekst(),
                soort = v["cat"].alsTekst(),
                lang = v["lang"] as? Boolean ?: false,
                duur = v["len"].alsTekst(),
                thumb = v["thumb"].alsTekst(),
            )
        }
    }

/** Is er iets te laten zien (verslag, live verloop, opstelling of video)? (`vsBtn`) */
fun PouleState.heeftVerslag(r: Int, m: Wedstrijd): Boolean {
    val v = verslag(r, m) ?: return videos(r, m).isNotEmpty()
    return v.live || v.gebeurtenissen.isNotEmpty() || v.score != null || v.opstelling != null || videos(r, m).isNotEmpty()
}

/** Compact wedstrijdverloop (doelpunten en rode kaarten met tussenstand). */
fun compacteRegels(gebeurtenissen: List<Gebeurtenis>, thuis: String, uit: String): List<CompactRegel> {
    var h = 0
    var a = 0
    return buildList {
        for (e in gebeurtenissen) {
            val isKaart = e.k == "rood" || e.k == "geelrood"
            if (!e.isDoelpunt && !isKaart) continue
            val club = if (e.s == "a") uit else thuis
            var stand = ""
            if (e.isDoelpunt) {
                if (e.voor == "h") h++ else a++
                stand = "$h–$a"
            }
            add(CompactRegel(e.nr, e.t, club, e.p, e.k, stand))
        }
    }
}

fun PouleState.compactVerslag(r: Int, m: Wedstrijd): List<CompactRegel> {
    val v = verslag(r, m) ?: return emptyList()
    return compacteRegels(v.gebeurtenissen, m.home, m.away)
}

private val STAT_LABELS: List<Pair<String, List<Pair<String, String>>>> = listOf(
    "Wedstrijd" to listOf(
        "ballPossession" to "Balbezit",
        "totalShots" to "Doelpogingen",
        "shotsOnGoal" to "Schoten op doel",
        "shotsOffGoal" to "Schoten naast",
        "cornerKicks" to "Hoekschoppen",
        "offsides" to "Buitenspel",
    ),
    "Overtredingen en spelhervattingen" to listOf(
        "fouls" to "Overtredingen",
        "yellowCards" to "Gele kaarten",
        "redCards" to "Rode kaarten",
        "freeKicks" to "Vrije trappen",
        "throwIns" to "Ingooien",
    ),
)

/** Statistieken van Flashscore (`statsView`, `season/stats-rXX`). */
fun PouleState.wedstrijdStats(r: Int, m: Wedstrijd): StatsStaat {
    val bezig = tikMs < Tijd.aftrap(m) + 3 * 3_600_000L
    val x = seizoen[statsId(r)]?.get("m").alsKaart()[m.id]?.alsKaart()
        ?.takeIf { it.isNotEmpty() } ?: return StatsStaat.Wacht(bezig)
    val staat = x["state"].alsTekst()
    val items = x["items"].alsKaart()
    if (staat != "ok" || items.isEmpty()) {
        return when (staat) {
            "niet gevonden" -> StatsStaat.Niet
            "geen" -> StatsStaat.Geen
            else -> StatsStaat.Wacht(bezig)
        }
    }
    fun stat(k: String, l: String): WedstrijdStat? {
        val it = items[k]?.alsKaart()?.takeIf { d -> d.isNotEmpty() } ?: return null
        return WedstrijdStat(
            id = k,
            label = l,
            h = it["h"].alsTekst(),
            a = it["a"].alsTekst(),
            hv = (it["hv"] ?: it["h"]).alsGetal() ?: 0.0,
            av = (it["av"] ?: it["a"]).alsGetal() ?: 0.0,
        )
    }
    val groepen = STAT_LABELS.map { (titel, rijen) -> titel to rijen.mapNotNull { (k, l) -> stat(k, l) } }.toMutableList()
    val bekend = STAT_LABELS.flatMap { g -> g.second.map { it.first } }.toSet()
    val extra = items.keys.sorted().filter { it !in bekend }.mapNotNull { k ->
        val l = items[k].alsKaart()["l"].alsTekst()
        if (l.isEmpty()) null else stat(k, l)
    }
    if (extra.isNotEmpty()) groepen += "Meer" to extra
    var bij = ""
    if (x["done"] != true) {
        val at = (x["at"] as? Number)?.toLong()
        if (at != null) bij = "Bijgewerkt om ${Tijd.klok(at)}."
    }
    return StatsStaat.Ok(
        groepen = groepen.filter { it.second.isNotEmpty() },
        live = (x["live"] == true) && bezig,
        bijgewerkt = bij,
    )
}

/** Begin met luisteren naar alles wat het wedstrijdverslag van ronde r nodig heeft. */
fun PouleState.volgVerslag(r: Int) {
    volgSeizoen(verslagId(r))
    volgSeizoen(videoId(r))
    volgSeizoen(statsId(r))
}
