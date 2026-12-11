package nl.tweededivisiepoule.app.model

import java.text.Normalizer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Eén wedstrijd uit `rounds/rXX.matches`, met dezelfde velden als in de webapp en iPhone-app. */
data class Wedstrijd(
    val id: String,
    val nr: Int = 0,
    val home: String,
    val away: String,
    val date: String,
    val time: String = "",
    val type: String = "Normaal",
    val result: String = "",
    val scorerHome: String = "",
    val scorerAway: String = "",
    val status: String = "",
    val origDate: String = "",
    val origTime: String = "",
    val lockAt: Long? = null,
) {
    val isWvdD: Boolean get() = type == "WvdD"

    fun alsJsonObject(metAftrap: Long? = null): JsonObject = buildJsonObject {
        put("id", id)
        put("type", type)
        put("result", result)
        put("scorerHome", scorerHome)
        put("scorerAway", scorerAway)
        if (status.isNotEmpty()) put("status", status)
        if (lockAt != null) put("lockAt", lockAt)
        if (metAftrap != null) put("_ko", metAftrap)
    }
}

/** Eén speelronde (`rounds/rXX`). */
data class Ronde(
    val round: Int,
    val matches: List<Wedstrijd>,
    val kickoffs: Map<String, Long> = emptyMap(),
) {
    val docId: String get() = docId(round)

    companion object {
        fun docId(r: Int): String = "r${pad2(r)}"
    }
}

/** Eerste doelpuntenmakers bij een Wedstrijd van de Dag. */
data class Makers(
    val h: String = "",
    val a: String = "",
)

/** Voorspellingen van één deelnemer voor één ronde (samengevoegd uit `preds` en `matchpreds`). */
data class Voorspelling(
    val scores: Map<String, String> = emptyMap(),
    val sc: Map<String, Makers> = emptyMap(),
    val sh: String = "",
    val sa: String = "",
    val heeftSc: Boolean = false,
    val bijgewerkt: Long = 0L,
    val door: String = "",
) {
    fun makers(m: Wedstrijd): Makers =
        if (heeftSc) sc[m.id] ?: Makers() else Makers(h = sh, a = sa)

    fun alsJsonObject(): JsonObject = buildJsonObject {
        put(
            "scores",
            buildJsonObject {
                scores.forEach { (k, v) -> put(k, v) }
            },
        )
        put("sh", sh)
        put("sa", sa)
        if (heeftSc) {
            put(
                "sc",
                buildJsonObject {
                    sc.forEach { (k, mk) ->
                        put(
                            k,
                            buildJsonObject {
                                put("h", mk.h)
                                put("a", mk.a)
                            },
                        )
                    }
                },
            )
        }
    }
}

/** Live stand van één wedstrijd (uit `season/live-fs` of handmatig `live/rXX`). */
data class LiveStand(
    val score: String,
    val minuut: String = "",
    val status: String = "bezig", // "bezig", "rust" of "klaar"
    val sh: String = "",
    val sa: String = "",
)

/** Status van ingevulde wedstrijden uit `predstatus/<rr>_<naam>`. */
data class PredStatus(
    val filled: Set<String> = emptySet(),
    val scOk: Set<String> = emptySet(),
)

/** Eén rij in het pouleklassement (`ranking`). */
data class StandRij(
    val p: String,
    val pts: Int,
    val ex: Int?,
    val medals: Int,
    val rank: Int,
)

/** Wie is klaar met invullen van een ronde (`fillStatus`). */
data class KlaarStatus(
    val p: String,
    val n: Int,
    val totaal: Int,
    val klaar: BoolLike,
    val makersOntbreken: Boolean,
    val alles: Boolean,
)

typealias BoolLike = Boolean

/** Eén rij in de Tweede Divisie-stand (`leagueTable`). */
data class ClubRij(
    val club: String,
    val gs: Int = 0,
    val w: Int = 0,
    val g: Int = 0,
    val v: Int = 0,
    val dv: Int = 0,
    val dt: Int = 0,
    val pts: Int = 0,
    val vorm: List<Char> = emptyList(),
    val live: Boolean = false,
    val pos: Int = 0,
) {
    val saldo: Int get() = dv - dt
}

enum class StandSoort(val label: String) {
    TOTAAL("Totaal"),
    THUIS("Thuis"),
    UIT("Uit"),
}

/** Topscorer uit `season/topscorers`. */
data class Topscorer(
    val naam: String,
    val club: String,
    val goals: Int,
    val assists: Int,
    val plek: Int = 0,
)

/** Extra voorspelling (eindstand + topscorer) uit `extras/<naam>` of `season/final`. */
data class ExtraVoorspelling(
    val standing: List<String> = emptyList(),
    val topscorer: String = "",
)

/** Selectiegroep (Keepers, Verdedigers, Middenvelders, Aanvallers) voor een club. */
data class SelectieGroep(
    val groep: String,
    val namen: List<String>,
)

/** Meldingsschakelaars van een speler (`profiles/<naam>.notif`). */
data class MeldingVoorkeuren(
    val herinnering: Boolean = true,
    val doelpuntenWvdd: Boolean = true,
    val doelpunten: Boolean = false,
    /** "Ronde klaar"; in de database heet dit `uitslag` (zoals `NOTIF_TYPES` in de webapp). */
    val uitslag: Boolean = true,
    val terugblik: Boolean = true,
    val voorbeschouwing: Boolean = true,
    val prijzen: Boolean = true,
) {
    fun alsMap(): Map<String, Any> = mapOf(
        "herinnering" to herinnering,
        "doelpuntenWvdd" to doelpuntenWvdd,
        "doelpunten" to doelpunten,
        "uitslag" to uitslag,
        "terugblik" to terugblik,
        "voorbeschouwing" to voorbeschouwing,
        "prijzen" to prijzen,
    )

    companion object {
        /** Zelfde standaarden als `notifPrefs` in de webapp: alles aan behalve live doelpunten van alle wedstrijden. */
        fun uitMap(map: Map<*, *>?): MeldingVoorkeuren {
            if (map == null) return MeldingVoorkeuren()
            fun aan(k: String, standaard: Boolean): Boolean = (map[k] as? Boolean) ?: standaard
            // oude profielen hadden drie losse herinneringen (avond, aftrap, vrijdag)
            val herinnering = (map["herinnering"] as? Boolean)
                ?: !listOf("avond", "aftrap", "vrijdag").all { map[it] == false }
            return MeldingVoorkeuren(
                herinnering = herinnering,
                doelpuntenWvdd = aan("doelpuntenWvdd", true),
                doelpunten = map["doelpunten"] == true,
                uitslag = aan("uitslag", true),
                terugblik = aan("terugblik", true),
                voorbeschouwing = aan("voorbeschouwing", true),
                prijzen = aan("prijzen", true),
            )
        }
    }
}

/** Profiel van een deelnemer (`profiles/<naam>`). */
data class SpelerProfiel(
    val nick: String = "",
    val fav: String = "",
    val foto: String = "",
    val theme: String = "auto",
    val accent: String = "telefoon",
    val startTab: String = "thuis",
    val fastFill: Boolean = true,
    val notif: MeldingVoorkeuren = MeldingVoorkeuren(),
)

const val EIGEN_DOELPUNT = "Eigen doelpunt"

fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

private val SCORE_RE = Regex("""^\s*(\d{1,2})\s*-\s*(\d{1,2})\s*$""")

/** Leest "2-1" of "2 - 1" naar (2, 1), precies zoals `parseScore` in punten.mjs. */
fun parseScore(s: String?): Pair<Int, Int>? {
    if (s.isNullOrBlank()) return null
    val m = SCORE_RE.matchEntire(s) ?: return null
    return m.groupValues[1].toInt() to m.groupValues[2].toInt()
}

private val DIACRITICS_RE = Regex("""\p{Mn}+""")

/** Normaliseert een naam zonder accenten, hoofdletters en dubbele spaties (`norm`). */
fun norm(s: String?): String {
    if (s.isNullOrBlank()) return ""
    val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
    return DIACRITICS_RE.replace(nfd, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .lowercase()
}

fun zelfdeNaam(a: String?, b: String?): Boolean {
    val x = norm(a)
    val y = norm(b)
    return x.isNotEmpty() && x == y
}

/** Clubnaam -> documentnaam van de selectie (`squads/<slug>`), gelijk aan `slug` in de webapp. */
fun slug(t: String): String {
    val schoon = norm(t)
    val sb = StringBuilder()
    var streep = false
    for (ch in schoon) {
        if ((ch in 'a'..'z') || (ch in '0'..'9')) {
            sb.append(ch)
            streep = false
        } else if (!streep && sb.isNotEmpty()) {
            sb.append('-')
            streep = true
        }
    }
    return sb.toString().trimEnd('-')
}

private val TUSSENVOEGSELS = setOf(
    "van", "de", "der", "den", "ten", "ter", "te", "het", "t",
    "la", "le", "da", "di", "dos", "du", "el", "al", "op", "in",
)

/** Sorteren op achternaam zonder tussenvoegsel (`surnameKey`). */
fun achternaamSleutel(naam: String): String {
    val w = naam.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (w.isEmpty()) return ""
    var i = 1
    while (i < w.size - 1 && w[i].lowercase() in TUSSENVOEGSELS) i++
    val achter = if (w.size > 1) w.subList(i, w.size).joinToString(" ") else w.joinToString(" ")
    return norm("$achter ${w[0]}")
}

/** Extra punten voor één regel van de eindstand (`rowPts`): kampioen 30, plek goed 10, 1 ernaast 6, 2 ernaast 2. */
fun regelPunten(voorspeld: List<String>, volgorde: List<String>, index: Int): Int? {
    if (index !in voorspeld.indices || voorspeld[index].isBlank()) return null
    val q = volgorde.indexOf(voorspeld[index])
    if (q < 0) return null
    return when (kotlin.math.abs(q - index)) {
        0 -> if (q == 0) 30 else 10
        1 -> 6
        2 -> 2
        else -> 0
    }
}

/** Punten voor de volledige eindstand (`standingPts`). */
fun eindstandPunten(voorspeld: List<String>, volgorde: List<String>): Int {
    var t = 0
    volgorde.forEachIndexed { i, club ->
        if (club.isBlank()) return@forEachIndexed
        val q = voorspeld.indexOf(club)
        if (q < 0) return@forEachIndexed
        when (kotlin.math.abs(q - i)) {
            0 -> t += if (i == 0) 30 else 10
            1 -> t += 6
            2 -> t += 2
        }
    }
    return t
}

/** "Eigen doelpunt" en varianten (`isEd` in punten.mjs). */
private val ED_PATROON = Regex("""^\s*(eigen\s*(doelpunt|goal)|e\.?\s*d\.?|own\s*goal)\s*$""", RegexOption.IGNORE_CASE)

fun isEigenDoelpunt(n: String?): Boolean = ED_PATROON.matches(n.orEmpty())
