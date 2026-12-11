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
    val plek: Int = 0,
    val punten: Int = 0,
    /** Punten achter de koploper (0 = jij bent koploper). */
    val achter: Int = 0,
    val koploper: String = "",
    /** Live tussenstand meegerekend? */
    val live: Boolean = false,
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
)

/** Rekent de widgetgegevens uit voor de ingelogde deelnemer (null zolang de gegevens nog niet geladen zijn). */
fun PouleState.widgetGegevens(nu: Long = tikMs): WidgetGegevens? {
    if (!geladen || rondeNummers.isEmpty()) return null
    val r = openRonde()
    val ms = wedstrijden(r)
    val komend = ms.filter { !Tijd.opSlot(it, nu) && !Tijd.uitgesteld(it) }.map { Tijd.aftrap(it) }
    val status = klaarStatus(r)
    val bezig = rondesBezig().isNotEmpty()
    val st = stand(metExtras = false, liveMee = bezig)
    val mij = st.firstOrNull { it.p == ik }
    val top = st.firstOrNull()

    // Wedstrijd van de Dag: de live of eerstvolgende; anders de laatst gespeelde
    val wvdds = rondeNummers.flatMap { rr -> wedstrijden(rr).filter { it.isWvdD }.map { rr to it } }
    val gekozen = wvdds.firstOrNull { (_, m) -> live(m) != null && parseScore(m.result) == null }
        ?: wvdds.filter { (_, m) -> parseScore(m.result) == null && !Tijd.uitgesteld(m) && Tijd.aftrap(m) > nu - 4 * 3_600_000L }
            .minByOrNull { Tijd.aftrap(it.second) }
        ?: wvdds.filter { (_, m) -> parseScore(m.result) != null }.maxByOrNull { Tijd.aftrap(it.second) }
    val wvdd = gekozen?.let { (rr, m) ->
        val ls = live(m)
        val uitslag = parseScore(m.result)
        val begonnen = Tijd.opSlot(m, nu)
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
            jij = if (begonnen || rr == r) jij else null,
            punten = if (uitslag != null || ls != null) punten(rr, m, ik)?.pts else null,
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
        plek = mij?.rank ?: 0,
        punten = mij?.pts ?: 0,
        achter = if (mij != null && top != null) (top.pts - mij.pts).coerceAtLeast(0) else 0,
        koploper = top?.let { naam(it.p) }.orEmpty(),
        live = bezig,
        wvdd = wvdd,
    )
}
