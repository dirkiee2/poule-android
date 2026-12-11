package nl.tweededivisiepoule.app.data

import nl.tweededivisiepoule.app.model.ExtraVoorspelling
import nl.tweededivisiepoule.app.model.LiveStand
import nl.tweededivisiepoule.app.model.Makers
import nl.tweededivisiepoule.app.model.PredStatus
import nl.tweededivisiepoule.app.model.Ronde
import nl.tweededivisiepoule.app.model.SelectieGroep
import nl.tweededivisiepoule.app.model.SpelerProfiel
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Topscorer
import nl.tweededivisiepoule.app.model.Voorspelling
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.achternaamSleutel
import nl.tweededivisiepoule.app.model.pad2
import nl.tweededivisiepoule.app.model.slug

/**
 * Volledig verzonnen gegevens voor de proefmodus, unit tests en schermafbeeldingen.
 * Geen echte namen, geen echte clubs, geen database.
 */
object Proefdata {
    val spelers = (1..8).map { "Speler $it" }

    val clubs = listOf(
        "FC Duinrand", "SV Polderzon", "VV Kanaalstreek", "SC Meerwijk", "RKSV De Bollen", "FC Lindenhout",
        "VV Zandvoorde", "SV Westerhaven", "Rapid Molenbeek", "AFC Rietland", "HVV Zeezicht", "SC Waterdal",
        "FC Tulpendorp", "VV Stormvogels", "SV Kustwacht", "Excelsior Dijkzicht", "FC Heuvelrand", "VV De Meeuwen",
    )

    private val voornamen = listOf(
        "Daan", "Sem", "Luuk", "Milan", "Jesse", "Thijs", "Bram", "Ruben", "Lars", "Stijn",
        "Niels", "Joris", "Tim", "Koen", "Mats", "Gijs", "Wout", "Jelle", "Rick", "Olaf",
    )
    private val achternamen = listOf(
        "de Vries", "Jansen", "Bakker", "Visser", "Smit", "Meijer", "de Boer", "Mulder",
        "de Groot", "Bos", "Vos", "Peters", "Hendriks", "van Leeuwen", "Dekker", "Brouwer",
        "de Wit", "Dijkstra", "Verhoeven", "Kok", "van Dijk", "Schouten", "Post", "Kuipers",
    )

    data class Snapshot(
        val ik: String,
        val spelers: List<String>,
        val rondes: Map<Int, Ronde>,
        val voorspellingen: Map<String, Voorspelling>,
        val predStatus: Map<String, PredStatus>,
        val selecties: Map<String, List<SelectieGroep>>,
        val liveStanden: Map<String, LiveStand>,
        val profielen: Map<String, SpelerProfiel>,
        val topscorers: List<Topscorer>,
        val topscorersBijgewerkt: String,
        val extras: Map<String, ExtraVoorspelling>,
    )

    fun toeval(s: String): Int {
        var h = 2166136261u
        for (b in s.toByteArray()) {
            h = (h xor b.toUByte().toUInt()) * 16777619u
        }
        return (h % 100_000u).toInt()
    }

    fun selectie(club: String): List<SelectieGroep> {
        val gebruikt = mutableSetOf<String>()
        var i = 0
        fun naam(): String {
            while (true) {
                val t = toeval("$club#$i")
                i++
                val n = "${voornamen[t % voornamen.size]} ${achternamen[(t / 7) % achternamen.size]}"
                if (gebruikt.add(n)) return n
            }
        }
        val groepen = listOf("Keepers" to 2, "Verdedigers" to 5, "Middenvelders" to 5, "Aanvallers" to 4)
        return groepen.map { (g, n) ->
            SelectieGroep(
                groep = g,
                namen = List(n) { naam() }.sortedBy { achternaamSleutel(it) },
            )
        }
    }

    private fun uitslag(sleutel: String): Pair<Int, Int> {
        val t = toeval(sleutel)
        val kansen = intArrayOf(0, 1, 1, 1, 2, 2, 2, 3, 3, 4)
        val thuis = kansen[t % 10]
        val uit1 = kansen[(t / 10) % 10]
        val uit = if (uit1 > 2) kansen[(t / 100) % 10] / 2 else uit1
        return thuis to uit
    }

    fun bouw(nuMs: Long = System.currentTimeMillis(), ik: String = spelers.first()): Snapshot {
        val kwartier = 15L * 60_000L
        val basis = (nuMs / kwartier) * kwartier
        val uur = 3_600_000L
        val dag = 24L * uur

        val selecties = clubs.associate { slug(it) to selectie(it) }

        fun wedstrijd(r: Int, nr: Int, aftrap: Long, wvdd: Boolean = false, status: String = "", origDate: String = "", origTime: String = ""): Wedstrijd {
            val ploegen = clubs.indices.map { clubs[(it + r * 5) % clubs.size] }
            return Wedstrijd(
                id = "${pad2(r)}-$nr",
                nr = nr,
                home = ploegen[(nr - 1) * 2],
                away = ploegen[(nr - 1) * 2 + 1],
                date = Tijd.dag(aftrap),
                time = Tijd.klok(aftrap),
                type = if (wvdd) "WvdD" else "Normaal",
                status = status,
                origDate = origDate,
                origTime = origTime,
            )
        }

        fun gespeeld(m: Wedstrijd): Wedstrijd {
            val (h, a) = uitslag("uit${m.id}")
            val sh = if (m.isWvdD && h > 0) selecties[slug(m.home)]?.getOrNull(3)?.namen?.firstOrNull().orEmpty() else ""
            val sa = if (m.isWvdD && a > 0) selecties[slug(m.away)]?.getOrNull(2)?.namen?.firstOrNull().orEmpty() else ""
            return m.copy(result = "$h-$a", scorerHome = sh, scorerAway = sa)
        }

        val alle = mutableListOf<Pair<Int, List<Wedstrijd>>>()
        // Ronde 5 t/m 8 gespeeld (met één inhaalwedstrijd in ronde 8 over 3 dagen)
        for (r in 5..8) {
            val weken = (9 - r).toLong() * 7L
            val ms = (1..9).map { nr ->
                if (r == 8 && nr == 9) {
                    val oud = basis - weken * dag
                    val nieuw = basis + 3 * dag
                    wedstrijd(
                        r = r,
                        nr = nr,
                        aftrap = nieuw,
                        status = "uitgesteld",
                        origDate = Tijd.dag(oud),
                        origTime = Tijd.klok(oud),
                    )
                } else {
                    val a = basis - weken * dag - (nr % 3) * 2 * uur
                    gespeeld(wedstrijd(r, nr, aftrap = a, wvdd = nr == 5))
                }
            }
            alle += r to ms
        }

        // Ronde 9: twee gespeeld, twee live, vijf open (waarvan nr 8 Wedstrijd van de Dag)
        val r9 = buildList {
            for (nr in 1..2) add(gespeeld(wedstrijd(9, nr, aftrap = basis - 3 * uur)))
            add(wedstrijd(9, 3, aftrap = basis - 30 * 60_000L))
            add(wedstrijd(9, 4, aftrap = basis - 75 * 60_000L))
            for (nr in 5..6) add(wedstrijd(9, nr, aftrap = basis + 3 * uur))
            for (nr in 7..9) add(wedstrijd(9, nr, aftrap = basis + 26 * uur, wvdd = nr == 8))
        }
        alle += 9 to r9

        // Ronde 10: volgende week
        val r10 = (1..9).map { nr ->
            wedstrijd(10, nr, aftrap = basis + 7 * dag + (nr % 2) * 3 * uur, wvdd = nr == 2)
        }
        alle += 10 to r10

        val rondes = alle.associate { (r, ms) ->
            r to Ronde(round = r, matches = ms, kickoffs = ms.associate { it.id to Tijd.aftrap(it) })
        }

        val m3 = r9[2]
        val m4 = r9[3]
        val maker3 = selecties[slug(m3.home)]?.getOrNull(3)?.namen?.firstOrNull().orEmpty()
        val maker4h = selecties[slug(m4.home)]?.getOrNull(2)?.namen?.firstOrNull().orEmpty()
        val maker4a = selecties[slug(m4.away)]?.getOrNull(3)?.namen?.firstOrNull().orEmpty()
        val liveStanden = mapOf(
            m3.id to LiveStand(score = "1-0", minuut = "31'", status = "bezig", sh = maker3),
            m4.id to LiveStand(score = "1-1", minuut = "", status = "rust", sh = maker4h, sa = maker4a),
        )

        val voorspellingen = mutableMapOf<String, Voorspelling>()
        val predStatus = mutableMapOf<String, PredStatus>()
        for ((r, ms) in alle) {
            for ((i, p) in spelers.withIndex()) {
                val scores = mutableMapOf<String, String>()
                val sc = mutableMapOf<String, Makers>()
                val filled = mutableSetOf<String>()
                val scOk = mutableSetOf<String>()

                for ((j, m) in ms.withIndex()) {
                    if (r == 10 && i % 3 != 1) continue
                    if (p == ik && r == 9 && j >= 6) continue
                    if (p == ik && r == 10) continue
                    val u = uitslag("vs${m.id}$p")
                    val echt = uitslag("uit${m.id}")
                    val (sh, sa) = if (toeval("exact${m.id}$p") % 5 == 0) echt else u
                    scores[m.id] = "$sh-$sa"
                    filled += m.id
                    if (m.isWvdD) {
                        val hSp = selecties[slug(m.home)]?.getOrNull(3)?.namen.orEmpty()
                        val aSp = selecties[slug(m.away)]?.getOrNull(2)?.namen.orEmpty()
                        val mh = if (sh > 0 && hSp.isNotEmpty()) hSp[toeval("mh${m.id}$p") % hSp.size] else ""
                        val ma = if (sa > 0 && aSp.isNotEmpty()) aSp[toeval("ma${m.id}$p") % aSp.size] else ""
                        sc[m.id] = Makers(h = mh, a = ma)
                        if ((sh == 0 || mh.isNotEmpty()) && (sa == 0 || ma.isNotEmpty())) scOk += m.id
                    }
                }
                val key = "${pad2(r)}_$p"
                voorspellingen[key] = Voorspelling(scores = scores, sc = sc, heeftSc = true)
                predStatus[key] = PredStatus(filled = filled, scOk = scOk)
            }
        }

        val profielen = spelers.mapIndexed { i, p ->
            p to SpelerProfiel(
                nick = if (i == 0) "De Kapitein" else "",
                fav = clubs[i % clubs.size],
            )
        }.toMap()

        val topscorers = clubs.take(12).mapIndexed { i, c ->
            val sp = selecties[slug(c)]?.getOrNull(3)?.namen?.firstOrNull() ?: "Spits ${i + 1}"
            val goals = maxOf(3, 12 - i + (if (i % 3 == 0) 1 else 0))
            val assists = (i * 2 + 1) % 6
            Topscorer(naam = sp, club = c, goals = goals, assists = assists)
        }.sortedWith(compareByDescending<Topscorer> { it.goals }.thenByDescending { it.assists }).let { lijst ->
            lijst.mapIndexed { idx, x ->
                val plek = lijst.indexOfFirst { it.goals == x.goals && it.assists == x.assists } + 1
                x.copy(plek = plek)
            }
        }

        val extras = spelers.mapIndexed { i, p ->
            val volgorde = clubs.indices.map { clubs[(it + i) % clubs.size] }
            val top = topscorers[i % topscorers.size].naam
            p to ExtraVoorspelling(standing = volgorde, topscorer = top)
        }.toMap()

        return Snapshot(
            ik = ik,
            spelers = spelers,
            rondes = rondes,
            voorspellingen = voorspellingen,
            predStatus = predStatus,
            selecties = selecties,
            liveStanden = liveStanden,
            profielen = profielen,
            topscorers = topscorers,
            topscorersBijgewerkt = Tijd.dag(basis),
            extras = extras,
        )
    }
}
