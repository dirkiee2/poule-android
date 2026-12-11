package nl.tweededivisiepoule.app.data

import kotlinx.serialization.Serializable
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.parseScore

/**
 * Wat de widgets op het startscherm laten zien (`Volgende ronde`, `Jouw stand`, `Wedstrijd van de Dag`).
 * De app rekent het uit zolang hij open is en bewaart het op het toestel; de widgets lezen alleen dit bestandje.
 * Tijden worden pas in de widget zelf omgezet ("nog 3 uur"), zodat ze kloppen ook als de app dicht is.
 */
@Serializable
data class WidgetGegevens(
    val bijgewerkt: Long,
    val ronde: Int,
    /** Eerste aftrap die nog moet komen in de open ronde (ms), of null als alles begonnen is. */
    val volgendeAftrap: Long? = null,
    /** Wedstrijden die jij nog moet invullen (inclusief ontbrekende doelpuntenmakers). */
    val nogInvullen: Int = 0,
    val wedstrijden: Int = 0,
    /** Hoeveel deelnemers klaar zijn met invullen. */
    val klaar: Int = 0,
    val deelnemers: Int = 0,
    /** Jouw voortgang in de open ronde, zoals de iPhone-widget: "Jij: 6 van 9". */
    val ikIngevuld: Int = 0,
    val ikTotaal: Int = 0,
    val ikKlaar: Boolean = false,
    /** 0 = nog geen stand. */
    val plek: Int = 0,
    val punten: Int = 0,
    /** Punten achter de koploper (0 = jij bent koploper). */
    val achter: Int = 0,
    val koploper: String = "",
    /** Live tussenstand meegerekend? */
    val live: Boolean = false,
    /** Wedstrijd die nu bezig is (Wedstrijd van de Dag eerst), anders de Wedstrijd van de Dag van de ronde. */
    val wvdd: WidgetWedstrijd? = null,
)

@Serializable
data class WidgetWedstrijd(
    val ronde: Int,
    val id: String,
    val thuis: String,
    val uit: String,
    val aftrap: Long,
    /** Stand of uitslag ("2-1"), of null als hij nog niet begonnen is. */
    val stand: String? = null,
    /** `bezig`, `rust`, `klaar` (live) of `uitslag`; leeg = nog niet begonnen. */
    val status: String = "",
    val minuut: String = "",
    val jij: String? = null,
    val punten: Int? = null,
    /** Is dit de Wedstrijd van de Dag (anders een andere wedstrijd die nu bezig is)? */
    val isWvdd: Boolean = true,
)

/** Rekent de widgetgegevens uit voor de ingelogde deelnemer (null zolang de gegevens nog niet geladen zijn). */
fun PouleState.widgetGegevens(nu: Long = tikMs): WidgetGegevens? {
    if (!geladen || rondeNummers.isEmpty()) return null
    val r = openRonde()
    val ms = wedstrijden(r)
    val komend = ms.filter { !Tijd.opSlot(it, nu) && !Tijd.uitgesteld(it) }.map { Tijd.aftrap(it) }
    val status = klaarStatus(r)
    val mijn = status.firstOrNull { it.p == ik }

    // Jouw stand zoals op Thuis: met live standen zolang een ronde bezig is (net als de iPhone-widget)
    val bezig = rondesBezig().isNotEmpty()
    val laatste = laatsteAfgeslotenRonde()
    val st = when {
        bezig -> stand(metExtras = true, liveMee = true)
        laatste > 0 -> stand(tot = laatste, metExtras = true)
        else -> emptyList()
    }
    val mij = st.firstOrNull { it.p == ik }
    val top = st.firstOrNull()

    // Live-widget: een wedstrijd die nu bezig is (Wedstrijd van de Dag eerst), anders de WvdD van de ronde
    val nuLive = liveWedstrijden()
    val gekozen = nuLive.firstOrNull { it.second.isWvdD } ?: nuLive.firstOrNull()
        ?: startRonde().let { sr -> wedstrijden(sr).firstOrNull { it.isWvdD }?.let { sr to it } }
    val wvdd = gekozen?.let { (rr, m) ->
        val ls = live(m)
        val uitslag = parseScore(m.result)
        val jij = voorspelling(rr, ik)?.scores?.get(m.id)?.takeIf { parseScore(it) != null }
        WidgetWedstrijd(
            ronde = rr,
            id = m.id,
            thuis = m.home,
            uit = m.away,
            aftrap = Tijd.aftrap(m),
            stand = when {
                uitslag != null -> "${uitslag.first}-${uitslag.second}"
                ls != null -> ls.score
                else -> null
            },
            status = when {
                uitslag != null -> "uitslag"
                ls != null -> ls.status
                else -> ""
            },
            minuut = ls?.minuut.orEmpty(),
            jij = jij,
            punten = if (uitslag != null || ls != null) punten(rr, m, ik)?.pts else null,
            isWvdd = m.isWvdD,
        )
    }

    return WidgetGegevens(
        bijgewerkt = nu,
        ronde = r,
        volgendeAftrap = komend.minOrNull(),
        nogInvullen = openTeVullenAantal(),
        wedstrijden = ms.size,
        klaar = status.count { it.klaar },
        deelnemers = spelers.size,
        ikIngevuld = mijn?.n ?: 0,
        ikTotaal = mijn?.totaal ?: 0,
        ikKlaar = mijn?.klaar ?: false,
        plek = mij?.rank ?: 0,
        punten = mij?.pts ?: 0,
        achter = if (mij != null && top != null) (top.pts - mij.pts).coerceAtLeast(0) else 0,
        koploper = top?.takeIf { it.p != ik }?.let { naam(it.p) }.orEmpty(),
        live = bezig,
        wvdd = wvdd,
    )
}
