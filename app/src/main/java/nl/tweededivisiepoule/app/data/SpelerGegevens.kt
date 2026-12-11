package nl.tweededivisiepoule.app.data

import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.slug
import nl.tweededivisiepoule.app.model.zelfdeNaam

/*
 * Wat deed een voetballer in een wedstrijd en in het hele seizoen? Uit de opstellingen en tijdlijnen van VI.nl
 * (of Flashscore), zoals `playerInMatch` en `playerSeason` in de webapp en SpelerGegevens.swift.
 */

data class SpelerInWedstrijd(
    var opstelling: Boolean = false,
    var basis: Boolean = false,
    var bank: Boolean = false,
    var gespeeld: Boolean = false,
    var nr: String = "",
    var goals: Int = 0,
    var pen: Int = 0,
    var assists: Int = 0,
    var geel: Int = 0,
    var rood: Int = 0,
    var erin: Int? = null,
    var eruit: Int? = null,
    var roodMin: Int? = null,
    var minuten: Int = 0,
    var deNul: Boolean = false,
)

data class SpelerSeizoenRij(val r: Int, val m: Wedstrijd, val st: SpelerInWedstrijd?)

data class SpelerSeizoen(
    val rijen: List<SpelerSeizoenRij> = emptyList(),
    val goals: Int = 0,
    val assists: Int = 0,
    val geel: Int = 0,
    val rood: Int = 0,
    val gespeeld: Int = 0,
    val minuten: Int = 0,
    val bekend: Int = 0,
    val basis: Int = 0,
    val opstellingen: Int = 0,
    val deNul: Int = 0,
)

/** Alle wedstrijden van een club, op aftrap (`clubMatches`). */
fun PouleState.clubWedstrijden(club: String): List<Pair<Int, Wedstrijd>> =
    rondeNummers.flatMap { r -> wedstrijden(r).filter { it.home == club || it.away == club }.map { r to it } }
        .sortedBy { Tijd.aftrap(it.second) }

fun PouleState.spelerInWedstrijd(club: String, naam: String, r: Int, m: Wedstrijd): SpelerInWedstrijd? {
    val x = verslagRuw(r, m) ?: return null
    if (x["state"] == "niet gevonden") return null
    val kant = if (m.home == club) "h" else "a"
    val alle = leesGebeurtenissen(x["ev"])
    val ev = alle.filter { it.s == kant }
    val ik: (String) -> Boolean = { zelfdeNaam(it, naam) }
    val st = SpelerInWedstrijd()
    val lu = x["lu"].alsKaart()[kant].alsKaart()
    if (lu.isNotEmpty()) {
        val xi = lu["xi"].alsKaarten()
        val bank = lu["bank"].alsKaarten()
        st.opstelling = xi.isNotEmpty()
        if (st.opstelling) {
            val s0 = xi.firstOrNull { ik(it["n"].alsTekst()) }
            if (s0 != null) {
                st.basis = true
                st.gespeeld = true
                st.nr = s0["nr"].alsTekst()
            } else {
                st.bank = bank.any { ik(it["n"].alsTekst()) }
            }
        }
    }
    for (e in ev) {
        val t = minOf(90, e.minuut.toInt())
        if (e.k == "wissel") {
            if (ik(e.p)) {
                st.erin = t
                st.gespeeld = true
            }
            if (ik(e.x)) {
                st.eruit = t
                st.gespeeld = true
            }
            continue
        }
        if ((e.k == "goal" || e.k == "pen") && ik(e.p)) {
            st.goals++
            if (e.k == "pen") st.pen++
            st.gespeeld = true
        }
        if (e.k == "goal" && ik(e.x)) {
            st.assists++
            st.gespeeld = true
        }
        if (e.k == "geel" && ik(e.p)) {
            st.geel++
            st.gespeeld = true
        }
        if ((e.k == "rood" || e.k == "geelrood") && ik(e.p)) {
            st.rood++
            st.roodMin = t
            st.gespeeld = true
        }
        if ((e.k == "mis" || e.k == "eigen") && ik(e.p)) st.gespeeld = true
    }
    // met opstelling: wie niet in de basis stond en niet inviel, speelde niet
    if (st.opstelling && !st.basis && st.erin == null) st.gespeeld = false
    if (st.gespeeld) {
        val begin = st.erin ?: 0
        val eind = minOf(st.eruit ?: 90, st.roodMin ?: 90)
        st.minuten = maxOf(1, eind - begin)
        // de nul gehouden: minstens 60 minuten gespeeld en geen tegendoelpunt terwijl hij op het veld stond
        val uitslag = parseScore(m.result)
        val tegen0 = uitslag?.let { if (kant == "h") it.second else it.first }
        val tegenGoals = alle.filter { ((it.k == "goal" || it.k == "pen") && it.s != kant) || (it.k == "eigen" && it.s == kant) }
        var tegen = tegen0
        if (tegen0 != null && tegen0 > 0 && tegenGoals.size == tegen0) {
            tegen = tegenGoals.count { it.minuut >= begin && it.minuut <= eind }
        }
        st.deNul = st.minuten >= 60 && tegen == 0
    }
    return st
}

fun PouleState.spelerSeizoen(club: String, naam: String): SpelerSeizoen {
    val rijen = mutableListOf<SpelerSeizoenRij>()
    var goals = 0
    var assists = 0
    var geel = 0
    var rood = 0
    var gespeeld = 0
    var minuten = 0
    var bekend = 0
    var basis = 0
    var opstellingen = 0
    var deNul = 0
    for ((r, m) in clubWedstrijden(club)) {
        if (parseScore(m.result) == null) continue
        val st = spelerInWedstrijd(club, naam, r, m)
        rijen += SpelerSeizoenRij(r, m, st)
        if (st == null) continue
        bekend++
        if (st.deNul) deNul++
        if (st.opstelling) opstellingen++
        if (!st.gespeeld) continue
        gespeeld++
        if (st.basis) basis++
        minuten += st.minuten
        goals += st.goals
        assists += st.assists
        geel += st.geel
        rood += st.rood
    }
    return SpelerSeizoen(rijen, goals, assists, geel, rood, gespeeld, minuten, bekend, basis, opstellingen, deNul)
}

/** In welke groep van de selectie staat deze speler ("Keepers", "Verdedigers", …)? */
fun PouleState.spelerPositie(club: String, naam: String): String =
    selecties[slug(club)].orEmpty().firstOrNull { g -> g.namen.any { zelfdeNaam(it, naam) } }?.groep.orEmpty()

/** Bij welke club speelt deze speler? Selectie eerst, anders de topscorerslijst (`playerTeam`). */
fun PouleState.clubVanSpeler(naam: String): String? {
    for (c in clubs) if (selectie(c).flatMap { it.namen }.any { zelfdeNaam(it, naam) }) return c
    val t = topscorers.firstOrNull { zelfdeNaam(it.naam, naam) }
    return t?.club?.takeIf { it in clubs }
}

/** Volg alle verslagen van rondes met een uitslag (voor club- en spelerpagina's). */
fun PouleState.volgAlleVerslagen() {
    for (r in rondeNummers) if (rondeHeeftUitslag(r)) volgSeizoen(verslagId(r))
}
