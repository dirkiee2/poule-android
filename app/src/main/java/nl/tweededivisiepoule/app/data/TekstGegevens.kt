package nl.tweededivisiepoule.app.data

import com.google.firebase.Timestamp
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.pad2
import nl.tweededivisiepoule.app.model.parseScore

/*
 * Teksten van Claude en wat erbij hoort: terugblik en voorbeschouwing (`season/terugblik-rXX`,
 * `season/voorbeschouwing-rXX`), "Jouw ronde" (`season/jouwronde-rXX`), nieuws (`season/nieuws`) en de
 * seizoensprijzen (`season/prijzen-half`/`-eind`). Zelfde regels als `ThuisGegevens.swift`,
 * `JouwRondeGegevens.swift`, `NieuwsGegevens.swift` en `PrijzenGegevens.swift` in de iPhone-app.
 * Een onbekende soort blok wordt overgeslagen: een nieuwere taak kan blokken kennen die deze app nog niet kent.
 */

/** Tijdstip in milliseconden uit een Firestore-`Timestamp`, een `Date` of een getal. */
fun Any?.alsMs(): Long? = when (this) {
    is Timestamp -> toDate().time
    is Date -> time
    is Number -> toLong().takeIf { it > 0 }
    else -> null
}

fun terugblikId(r: Int): String = "terugblik-r" + pad2(r)
fun voorbeschouwingId(r: Int): String = "voorbeschouwing-r" + pad2(r)
fun jouwrondeId(r: Int): String = "jouwronde-r" + pad2(r)
const val NIEUWS_ID = "nieuws"
fun prijzenId(soort: String): String = "prijzen-$soort"

// MARK: - Terugblik en voorbeschouwing

data class TekstStuk(val titel: String, val tekst: String)

data class Tekst(
    val titel: String,
    val inleiding: List<String>,
    val poule: List<String>,
    val wedstrijden: Map<String, TekstStuk>,
    val at: Long?,
    val blokken: List<TerugblikBlok> = emptyList(),
)

/** Blok tussen de alinea's van de terugblik (`BLOKKEN` in scripts/terugblik.mjs). De cijfers komen van de taak. */
data class TerugblikBlok(
    val id: Int,
    val na: Int,
    val soort: Soort,
    val tekst: String = "",
    val wedstrijd: String = "",
    val club: String = "",
    val exact: List<String> = emptyList(),
    val rijen: List<Rij> = emptyList(),
    val getal: Int? = null,
    val label: String = "",
) {
    enum class Soort { WEDSTRIJD, STAND, KLASSEMENT, VERLOOP, CIJFER }

    data class Rij(
        val plek: Int,
        val naam: String,
        val punten: Int,
        val was: Int?,
        val gespeeld: Int = 0,
        val ronde: Int = 0,
    )

    companion object {
        fun lees(lijst: Any?): List<TerugblikBlok> = lijst.alsKaarten().mapIndexedNotNull { i, b ->
            val soort = when (b["soort"].alsTekst()) {
                "wedstrijd" -> Soort.WEDSTRIJD
                "stand" -> Soort.STAND
                "klassement" -> Soort.KLASSEMENT
                "verloop" -> Soort.VERLOOP
                "cijfer" -> Soort.CIJFER
                else -> return@mapIndexedNotNull null
            }
            TerugblikBlok(
                id = i,
                na = b["na"].alsGetal()?.toInt() ?: 0,
                soort = soort,
                tekst = b["tekst"].alsTekst(),
                wedstrijd = b["wedstrijd"].alsTekst(),
                club = b["club"].alsTekst(),
                exact = (b["exact"] as? List<*>).orEmpty().mapNotNull { it as? String },
                rijen = b["rijen"].alsKaarten().mapNotNull { r ->
                    val plek = r["plek"].alsGetal()?.toInt() ?: return@mapNotNull null
                    val naam = (r["club"] ?: r["naam"]) as? String ?: return@mapNotNull null
                    Rij(
                        plek = plek,
                        naam = naam,
                        punten = r["punten"].alsGetal()?.toInt() ?: 0,
                        was = r["was"].alsGetal()?.toInt(),
                        gespeeld = r["gespeeld"].alsGetal()?.toInt() ?: 0,
                        ronde = r["ronde"].alsGetal()?.toInt() ?: 0,
                    )
                },
                getal = b["getal"].alsGetal()?.toInt(),
                label = b["label"].alsTekst(),
            )
        }
    }
}

/** `season/terugblik-rXX` of `season/voorbeschouwing-rXX`, alleen als hij klaar is (`state == "ok"`). */
fun PouleState.tekst(id: String): Tekst? {
    val x = seizoen[id] ?: return null
    if (x["state"] != "ok") return null
    val titel = x["titel"].alsTekst().takeIf { it.isNotBlank() } ?: return null
    val poule = when (val p = x["poule"]) {
        is List<*> -> p.mapNotNull { it as? String }
        is String -> p.split("\n\n")
        else -> emptyList()
    }.map { it.trim() }.filter { it.isNotEmpty() }
    val wedstrijden = x["wedstrijden"].alsKaarten().mapNotNull { w ->
        val wid = w["id"] as? String ?: return@mapNotNull null
        wid to TekstStuk(w["titel"].alsTekst(), w["tekst"].alsTekst())
    }.toMap()
    return Tekst(
        titel = titel,
        inleiding = (x["inleiding"] as? List<*>).orEmpty().mapNotNull { it as? String },
        poule = poule,
        wedstrijden = wedstrijden,
        at = x["at"].alsMs(),
        blokken = TerugblikBlok.lees(x["blokken"]),
    )
}

/** De nieuwste terugblik van de laatste twee rondes met een uitslag. */
fun PouleState.terugblikRonde(): Int? =
    rondeNummers.filter { rondeHeeftUitslag(it) }.takeLast(2).reversed().firstOrNull { tekst(terugblikId(it)) != null }

/** Voorbeschouwing van de open ronde, zolang er nog een wedstrijd open is. */
fun PouleState.voorbeschouwingRonde(): Int? {
    val r = openRonde()
    if (tekst(voorbeschouwingId(r)) == null) return null
    return r.takeIf { wedstrijden(r).any { !Tijd.opSlot(it, tikMs) } }
}

/** Alle documenten die Thuis nodig heeft (`volgTeksten`). */
fun PouleState.volgTeksten() {
    rondeNummers.filter { rondeHeeftUitslag(it) }.takeLast(2).forEach { volgSeizoen(terugblikId(it)) }
    volgSeizoen(voorbeschouwingId(openRonde()))
    laatsteAfgeslotenRonde().takeIf { it > 0 }?.let { volgSeizoen(jouwrondeId(it)) }
    volgSeizoen(NIEUWS_ID)
    volgSeizoen(prijzenId("half"))
    volgSeizoen(prijzenId("eind"))
}

// MARK: - Vorige ronde (`recapData`)

data class RondeSamenvatting(
    val r: Int,
    val punten: List<Pair<String, Int>>,
    val winnaars: List<String>,
    val top: Int,
    val beste: List<Beste>,
) {
    data class Beste(val p: String, val m: Wedstrijd, val pts: Int, val score: String)
}

fun PouleState.samenvatting(r: Int): RondeSamenvatting {
    val rij = spelers.map { it to rondePunten(r, it, liveMee = false) }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
    var beste = mutableListOf<RondeSamenvatting.Beste>()
    val vJs = spelers.associateWith { voorspelling(r, it)?.alsJsonObject()?.toString() }
    metKern {
        for (m in wedstrijden(r)) {
            if (parseScore(m.result) == null) continue
            val mJs = m.alsJsonObject().toString()
            for (p in spelers) {
                val s = voorspelling(r, p)?.scores?.get(m.id) ?: continue
                val c = uitlegJson(mJs, vJs[p]) ?: continue
                val b = RondeSamenvatting.Beste(p, m, c.pts, s)
                when {
                    beste.isEmpty() || c.pts > beste[0].pts -> beste = mutableListOf(b)
                    c.pts == beste[0].pts -> beste += b
                }
            }
        }
    }
    if ((beste.firstOrNull()?.pts ?: 1) <= 0) beste = mutableListOf()
    val top = rij.firstOrNull()?.second ?: 0
    return RondeSamenvatting(
        r = r,
        punten = rij,
        winnaars = rij.filter { it.second == top && it.second > 0 }.map { it.first },
        top = top,
        beste = beste,
    )
}

/** Plek in het klassement na elke ronde t/m `r` (blokken "stand" en "verloop"). */
fun PouleState.plekken(p: String, tot: Int): List<Pair<Int, Int>> =
    rondeNummers.filter { it <= tot }.mapNotNull { x ->
        stand(tot = x, metExtras = true).firstOrNull { it.p == p }?.let { x to it.rank }
    }

// MARK: - Jouw ronde

data class JouwRonde(val r: Int, val kop: String, val blokken: List<JouwBlok>)

data class JouwBlok(
    val id: Int,
    val soort: Soort,
    val tekst: String,
    val wedstrijd: String,
    val speler: String,
    val getal: Int?,
    val label: String,
    val toon: Toon,
) {
    enum class Soort { TEKST, WEDSTRIJD, CIJFER, STAND, VERLOOP, DUEL, CITAAT }
    enum class Toon { POSITIEF, NEGATIEF, NEUTRAAL }
}

/** De kaart van deelnemer `p` voor ronde `r`, als die er is. */
fun PouleState.jouwRonde(r: Int, p: String): JouwRonde? {
    val x = seizoen[jouwrondeId(r)] ?: return null
    if (x["state"] != "ok") return null
    val k = x["spelers"].alsKaart()[p].alsKaart()
    val kop = k["kop"].alsTekst().takeIf { it.isNotBlank() } ?: return null
    val blokken = k["blokken"].alsKaarten().mapIndexedNotNull { i, b ->
        val soort = runCatching { JouwBlok.Soort.valueOf(b["soort"].alsTekst().uppercase(Locale.ROOT)) }.getOrNull()
            ?: return@mapIndexedNotNull null
        JouwBlok(
            id = i,
            soort = soort,
            tekst = b["tekst"].alsTekst(),
            wedstrijd = b["wedstrijd"].alsTekst(),
            speler = b["speler"].alsTekst(),
            getal = b["getal"].alsGetal()?.toInt(),
            label = b["label"].alsTekst(),
            toon = runCatching { JouwBlok.Toon.valueOf(b["toon"].alsTekst().uppercase(Locale.ROOT)) }.getOrDefault(JouwBlok.Toon.NEUTRAAL),
        )
    }
    return if (blokken.isEmpty()) null else JouwRonde(r, kop, blokken)
}

// MARK: - Nieuws

data class NieuwsBericht(
    val id: String,
    val kop: String,
    val samenvatting: String,
    val bron: String,
    val url: String,
    val at: Long,
    val clubs: List<String>,
)

fun PouleState.nieuws(club: String? = null): List<NieuwsBericht> {
    val lijst = seizoen[NIEUWS_ID]?.get("items").alsKaarten().mapNotNull { x ->
        val id = x["id"] as? String ?: return@mapNotNull null
        val kop = x["kop"].alsTekst().takeIf { it.isNotBlank() } ?: return@mapNotNull null
        NieuwsBericht(
            id = id,
            kop = kop,
            samenvatting = x["sam"].alsTekst(),
            bron = x["bron"].alsTekst(),
            url = x["url"].alsTekst(),
            at = x["at"].alsMs() ?: 0L,
            clubs = (x["clubs"] as? List<*>).orEmpty().mapNotNull { it as? String },
        )
    }
    return if (club == null) lijst else lijst.filter { club in it.clubs }
}

private val nlLocale: Locale = Locale.forLanguageTag("nl-NL")

/** "vandaag 14:05", "gisteren 09:30", "di 14:05" of "3 dec" (`whenShort`). */
fun wanneer(ms: Long, nuMs: Long = System.currentTimeMillis()): String {
    val d = Instant.ofEpochMilli(ms).atZone(Tijd.zone)
    val nu = Instant.ofEpochMilli(nuMs).atZone(Tijd.zone)
    val dagen = ChronoUnit.DAYS.between(d.toLocalDate(), nu.toLocalDate())
    val klok = Tijd.klok(ms)
    return when {
        dagen == 0L -> "vandaag $klok"
        dagen == 1L -> "gisteren $klok"
        dagen in 2..6 -> "${d.format(DateTimeFormatter.ofPattern("EEE", nlLocale))} $klok"
        d.year == nu.year -> d.format(DateTimeFormatter.ofPattern("d MMM", nlLocale))
        else -> d.format(DateTimeFormatter.ofPattern("d MMM yyyy", nlLocale))
    }
}

// MARK: - Seizoensprijzen

data class Prijs(
    val naam: String,
    val uitleg: String,
    val winnaars: List<String>,
    val waarde: String,
    val tekst: String,
)

data class Prijzen(
    val soort: String,
    val titel: String,
    val inleiding: List<String>,
    val upto: Int,
    val at: Long?,
    val prijzen: List<Prijs>,
) {
    val naam: String get() = if (soort == "eind") "Eindprijzen van het seizoen" else "Prijzen van de eerste seizoenshelft"
}

fun PouleState.prijzen(soort: String): Prijzen? {
    val x = seizoen[prijzenId(soort)] ?: return null
    if (x["state"] != "ok") return null
    val titel = x["titel"].alsTekst().takeIf { it.isNotBlank() } ?: return null
    return Prijzen(
        soort = soort,
        titel = titel,
        inleiding = (x["inleiding"] as? List<*>).orEmpty().mapNotNull { it as? String },
        upto = x["upto"].alsGetal()?.toInt() ?: 0,
        at = x["at"].alsMs(),
        prijzen = x["prijzen"].alsKaarten().map { z ->
            val w = z["waarde"]
            Prijs(
                naam = z["naam"].alsTekst(),
                uitleg = z["uitleg"].alsTekst(),
                winnaars = (z["winnaars"] as? List<*>).orEmpty().mapNotNull { it as? String },
                waarde = when (w) {
                    is String -> w
                    is Number -> if (w.toDouble() % 1.0 == 0.0) w.toLong().toString() else w.toString()
                    else -> ""
                },
                tekst = z["tekst"].alsTekst(),
            )
        },
    )
}

/** Op Thuis: de nieuwste prijzen, de eerste 14 dagen na het schrijven (`homePrijzen`). */
fun PouleState.prijzenVoorThuis(): Prijzen? =
    listOf("eind", "half").firstNotNullOfOrNull { k ->
        prijzen(k)?.takeIf { pz -> pz.at != null && tikMs - pz.at < 14 * 86_400_000L }
    }

// MARK: - Zwevende live-balk

data class LiveBalkInfo(val ronde: Int, val aantal: Int, val kop: String, val punten: String, val sub: String)

/** Samenvatting voor de zwevende live-balk boven de tabbalk; null als er niets live is. */
fun PouleState.liveBalkInfo(): LiveBalkInfo? {
    val rijen = liveWedstrijden()
    if (rijen.isEmpty()) return null
    val (r, m) = rijen.firstOrNull { it.second.isWvdD } ?: rijen[0]
    val punten = "+${rondePunten(r, ik, liveMee = true)} pnt"
    val l = live(m)
    val stand = l?.score?.replace("-", "–").orEmpty()
    val status = when (l?.status) {
        null -> ""
        "rust" -> "Rust"
        "klaar" -> "Afgelopen"
        else -> l.minuut
    }
    val kop = if (rijen.size == 1) "${m.home} – ${m.away}" else "${rijen.size} wedstrijden live"
    val sub = when {
        stand.isEmpty() -> "Ronde $r bezig"
        rijen.size == 1 -> if (status.isNotEmpty()) "$stand · $status" else stand
        else -> "${m.home} – ${m.away} $stand"
    }
    return LiveBalkInfo(r, rijen.size, kop, punten, sub)
}
