package nl.tweededivisiepoule.app.data

import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.eindstandPunten
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.zelfdeNaam
import java.text.Collator
import java.util.Locale

/** Eén regel van "Als het seizoen nu stopt" (`WatAlsRij` in de iPhone-app). */
data class WatAlsRij(
    val p: String,
    val nu: Int,
    val medals: Int,
    val eindstand: Int,
    val topscorer: Int,
    val rank: Int = 0,
    /** Plek in de vaste stand van nu. */
    val nuPlek: Int = 0,
) {
    val extra: Int get() = eindstand + topscorer
    val pts: Int get() = nu + extra
    /** Plekken omhoog (positief) of omlaag (negatief) door de extra punten. */
    val verschil: Int get() = nuPlek - rank
}

data class WatAls(
    val rijen: List<WatAlsRij>,
    val leiders: List<String>,
    val topGoals: Int,
    val rondesOver: Int,
    val maxOver: Int,
)

/**
 * "Wat als het seizoen nu stopt?" (`watAls` in de webapp en de iPhone-app): de vaste stand plus de extra
 * punten voor eindstand en topscorer, gerekend met de competitiestand en topscorer(s) van nu.
 * null als de kaart niet hoort te staan: echte eindstand al bekend, nog niet gespeeld,
 * of niemand heeft eindstand of topscorer voorspeld.
 */
fun PouleState.watAls(): WatAls? {
    val tabel = competitieStand(liveMee = false)
    val iemandVoorspeld = spelers.any { p ->
        val e = extras[p]
        e != null && (e.standing.any { it.isNotBlank() } || e.topscorer.isNotBlank())
    }
    val heeftDefinitieveStand = finale?.standing?.any { it.isNotBlank() } == true
    if (heeftDefinitieveStand || tabel.none { it.gs > 0 } || !iemandVoorspeld) return null
    val volgorde = tabel.map { it.club }
    val leiders = topscorerLeiders()
    val leiderNamen = leiders.map { it.naam }

    var rondesOver = 0
    var maxOver = 0
    for (r in rondeNummers) {
        val open = wedstrijden(r).filter { parseScore(it.result) == null }
        if (open.any { !Tijd.uitgesteld(it) }) rondesOver++
        for (m in open) if (!Tijd.geenNieuweDatum(m)) maxOver += if (m.isWvdD) 20 else 10
    }

    val basis = stand(tot = laatsteAfgeslotenRonde(), metExtras = false)
    val collator = Collator.getInstance(Locale.forLanguageTag("nl-NL"))
    val ruw = basis.map { x ->
        val e = extras[x.p]
        val st = eindstandPunten(e?.standing.orEmpty(), volgorde)
        val ts = if (leiderNamen.any { voorspeldDoor(it).contains(x.p) }) 30 else 0
        WatAlsRij(p = x.p, nu = x.pts, medals = x.medals, eindstand = st, topscorer = ts, nuPlek = x.rank)
    }.sortedWith { a, b ->
        when {
            a.pts != b.pts -> b.pts.compareTo(a.pts)
            a.medals != b.medals -> b.medals.compareTo(a.medals)
            else -> collator.compare(a.p, b.p)
        }
    }
    var rang = 0
    val rijen = ruw.mapIndexed { i, x ->
        if (i == 0 || x.pts != ruw[i - 1].pts || x.medals != ruw[i - 1].medals) rang = i + 1
        x.copy(rank = rang)
    }
    return WatAls(rijen, leiderNamen, leiders.firstOrNull()?.goals ?: 0, rondesOver, maxOver)
}

/** Zijn er extra punten (eindstand/topscorer) in de stand (`heeftExtraPunten`)? */
val PouleState.heeftExtraPunten: Boolean get() = overzicht().extra.isNotEmpty()
