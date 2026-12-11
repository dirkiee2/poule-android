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
import nl.tweededivisiepoule.app.model.parseScore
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
        val seizoen: Map<String, Map<String, Any?>> = emptyMap(),
        val liveFs: Map<String, Map<String, Any?>> = emptyMap(),
        val reacties: Map<Int, Map<String, Reactie>> = emptyMap(),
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

        val liveFs = mapOf<String, Map<String, Any?>>(
            m3.id to mapOf(
                "score" to "1-0", "st" to 2, "stage" to 12, "dd" to (basis - 30 * 60_000L) / 1000.0,
                "ev" to listOf(mapOf("t" to "22'", "k" to "goal", "s" to "h", "p" to maker3, "x" to "")),
            ),
            m4.id to mapOf(
                "score" to "1-1", "st" to 2, "stage" to 38,
                "ev" to listOf(
                    mapOf("t" to "12'", "k" to "goal", "s" to "h", "p" to maker4h, "x" to ""),
                    mapOf("t" to "30'", "k" to "geel", "s" to "a", "p" to (selecties[slug(m4.away)]?.getOrNull(1)?.namen?.firstOrNull().orEmpty())),
                    mapOf("t" to "41'", "k" to "goal", "s" to "a", "p" to maker4a, "x" to ""),
                ),
            ),
        )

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
            seizoen = seizoenDocs(rondes, selecties, basis),
            liveFs = liveFs,
            reacties = proefReacties(rondes),
        )
    }

    /** Een paar verzonnen reacties bij de laatst gespeelde wedstrijden. */
    private fun proefReacties(rondes: Map<Int, Ronde>): Map<Int, Map<String, Reactie>> {
        val uit = mutableMapOf<Int, Map<String, Reactie>>()
        for (r in listOf(8, 9)) {
            val ms = rondes[r]?.matches.orEmpty().filter { parseScore(it.result) != null }.take(2)
            if (ms.isEmpty()) continue
            val per = mutableMapOf<String, Reactie>()
            spelers.drop(1).take(4).forEachIndexed { i, p ->
                val m = ms[i % ms.size]
                val emoji = REACTIE_EMOJI[toeval("rx$r$p") % REACTIE_EMOJI.size]
                val naar = spelers[(i + 2) % spelers.size]
                val opm = listOf("Wat een wedstrijd!", "Die had ik moeten zien aankomen…", "Zuur, één doelpunt te weinig.", "Precies goed, eindelijk!")
                per[p] = Reactie(
                    e = mapOf("${m.id}|$naar" to emoji),
                    c = if (i % 2 == 0) mapOf(m.id to Opmerking(opm[i % opm.size], 1_700_000_000_000L + i * 60_000L)) else emptyMap(),
                )
            }
            uit[r] = per
        }
        return uit
    }

    /** Verzonnen wedstrijdverslagen, statistieken en video's voor alle gespeelde wedstrijden. */
    private fun seizoenDocs(
        rondes: Map<Int, Ronde>,
        selecties: Map<String, List<SelectieGroep>>,
        nu: Long,
    ): Map<String, Map<String, Any?>> {
        val uit = mutableMapOf<String, Map<String, Any?>>()
        for ((r, ronde) in rondes) {
            val verslagen = mutableMapOf<String, Any?>()
            val stats = mutableMapOf<String, Any?>()
            val videos = mutableMapOf<String, Any?>()
            for (m in ronde.matches) {
                val (h, a) = parseScore(m.result) ?: continue
                val hs = selecties[slug(m.home)].orEmpty()
                val aws = selecties[slug(m.away)].orEmpty()
                fun xi(g: List<SelectieGroep>): List<Map<String, Any?>> {
                    val k = g.getOrNull(0)?.namen.orEmpty().take(1)
                    val v = g.getOrNull(1)?.namen.orEmpty().take(4)
                    val mi = g.getOrNull(2)?.namen.orEmpty().take(4)
                    val at = g.getOrNull(3)?.namen.orEmpty().take(2)
                    val pos = k.map { it to "K" } + v.map { it to "V" } + mi.map { it to "M" } + at.map { it to "A" }
                    return pos.mapIndexed { i, (n, p) -> mapOf("n" to n, "nr" to (i + 1), "p" to p) }
                }
                fun bank(g: List<SelectieGroep>): List<Map<String, Any?>> {
                    val alle = g.flatMap { it.namen }
                    val basisNamen = xi(g).map { it["n"] }.toSet()
                    return alle.filter { it !in basisNamen }.mapIndexed { i, n -> mapOf("n" to n, "nr" to (12 + i)) }
                }
                val ev = mutableListOf<Map<String, Any?>>()
                fun goals(n: Int, kant: String, g: List<SelectieGroep>, eerste: String) {
                    val namen = g.getOrNull(3)?.namen.orEmpty() + g.getOrNull(2)?.namen.orEmpty()
                    for (i in 0 until n) {
                        val minuut = 8 + (toeval("min${m.id}$kant$i") % 20) + i * 22
                        val maker = if (i == 0 && eerste.isNotEmpty()) eerste else namen.getOrNull((toeval("gm${m.id}$kant$i") % maxOf(1, namen.size))).orEmpty()
                        val assist = g.getOrNull(2)?.namen?.getOrNull(1 + i % 3).orEmpty().takeIf { it != maker }.orEmpty()
                        ev += mapOf("t" to "${minOf(90, minuut)}'", "k" to if (i == 1 && n > 2) "pen" else "goal", "s" to kant, "p" to maker, "x" to assist)
                    }
                }
                val eersteH = if (m.isWvdD) m.scorerHome else hs.getOrNull(3)?.namen?.firstOrNull().orEmpty()
                val eersteA = if (m.isWvdD) m.scorerAway else aws.getOrNull(2)?.namen?.firstOrNull().orEmpty()
                goals(h, "h", hs, eersteH)
                goals(a, "a", aws, eersteA)
                ev += mapOf("t" to "${35 + toeval("geel${m.id}") % 40}'", "k" to "geel", "s" to "a", "p" to aws.getOrNull(1)?.namen?.getOrNull(2).orEmpty())
                ev += mapOf("t" to "66'", "k" to "wissel", "s" to "h", "p" to hs.getOrNull(3)?.namen?.getOrNull(3).orEmpty(), "x" to hs.getOrNull(3)?.namen?.getOrNull(1).orEmpty())
                ev.sortBy { Gebeurtenis.minuut(it["t"] as String) }
                val rustH = ev.count { (it["k"] == "goal" || it["k"] == "pen") && it["s"] == "h" && Gebeurtenis.minuut(it["t"] as String) <= 45 }
                val rustA = ev.count { (it["k"] == "goal" || it["k"] == "pen") && it["s"] == "a" && Gebeurtenis.minuut(it["t"] as String) <= 45 }
                verslagen[m.id] = mapOf(
                    "state" to "klaar",
                    "score" to "$h-$a",
                    "ht" to "$rustH-$rustA",
                    "ev" to ev,
                    "lu" to mapOf(
                        "h" to mapOf("xi" to xi(hs), "bank" to bank(hs), "f" to "4-4-2"),
                        "a" to mapOf("xi" to xi(aws), "bank" to bank(aws), "f" to "4-3-3"),
                    ),
                    "url" to "",
                )
                val bal = 40 + toeval("bal${m.id}") % 21
                fun item(hv: Int, av: Int) = mapOf("h" to hv, "a" to av)
                stats[m.id] = mapOf(
                    "state" to "ok",
                    "done" to true,
                    "items" to mapOf(
                        "ballPossession" to mapOf("h" to "$bal%", "a" to "${100 - bal}%", "hv" to bal, "av" to 100 - bal),
                        "totalShots" to item(h * 3 + 4, a * 3 + 5),
                        "shotsOnGoal" to item(h + 2, a + 1),
                        "cornerKicks" to item(3 + toeval("c${m.id}") % 6, 2 + toeval("d${m.id}") % 5),
                        "fouls" to item(9 + toeval("f${m.id}") % 7, 10 + toeval("g${m.id}") % 6),
                        "yellowCards" to item(0, 1),
                    ),
                )
                if (m.isWvdD) {
                    videos[m.id] = listOf(
                        mapOf("slug" to "samenvatting-${m.id}", "title" to "${m.home} - ${m.away}", "cat" to "samenvatting", "lang" to false, "len" to "4:12"),
                    )
                }
            }
            if (verslagen.isNotEmpty()) uit[verslagId(r)] = mapOf("m" to verslagen)
            if (stats.isNotEmpty()) uit[statsId(r)] = mapOf("m" to stats)
            if (videos.isNotEmpty()) uit[videoId(r)] = mapOf("m" to videos)
        }
        uit += tekstDocs(rondes, nu)
        return uit
    }

    /** Verzonnen teksten van "Claude": terugblik, voorbeschouwing, jouw ronde, nieuws en prijzen. */
    private fun tekstDocs(rondes: Map<Int, Ronde>, nu: Long): Map<String, Map<String, Any?>> {
        val uur = 3_600_000L
        val r8 = rondes[8]?.matches.orEmpty().filter { parseScore(it.result) != null }
        val r9 = rondes[9]?.matches.orEmpty()
        val w8 = r8.firstOrNull { it.isWvdD } ?: r8.firstOrNull()
        val uit = mutableMapOf<String, Map<String, Any?>>()
        if (w8 != null) {
            uit[terugblikId(8)] = mapOf(
                "state" to "ok",
                "at" to nu - 5 * 24 * uur,
                "titel" to "Speler 3 slaat toe in een middag vol doelpunten",
                "inleiding" to listOf("Een ronde met veel doelpunten en weinig exacte uitslagen."),
                "poule" to listOf(
                    "Speler 3 was de grote winnaar van de ronde. Twee exacte uitslagen en een goede gok op de doelpuntenmaker leverden de meeste punten op.",
                    "Speler 1 bleef dicht in de buurt, maar liet bij ${w8.home} - ${w8.away} punten liggen.",
                    "Onderaan blijft het spannend: drie deelnemers staan binnen vijf punten van elkaar.",
                ),
                "wedstrijden" to listOf(
                    mapOf("id" to w8.id, "titel" to "${w8.home} wint het topduel", "tekst" to "Een vroeg doelpunt bepaalde het verloop. Daarna hield de thuisploeg het rustig."),
                ),
                "blokken" to listOf(
                    mapOf("na" to 0, "soort" to "wedstrijd", "wedstrijd" to w8.id, "exact" to listOf("Speler 3")),
                    mapOf("na" to 1, "soort" to "cijfer", "getal" to 2, "label" to "exacte uitslagen deze ronde"),
                    mapOf("na" to 2, "soort" to "klassement", "rijen" to listOf(
                        mapOf("plek" to 1, "naam" to "Speler 3", "punten" to 142, "was" to 2, "ronde" to 31),
                        mapOf("plek" to 2, "naam" to "Speler 1", "punten" to 139, "was" to 1, "ronde" to 22),
                        mapOf("plek" to 3, "naam" to "Speler 5", "punten" to 128, "was" to 3, "ronde" to 18),
                    )),
                    mapOf("na" to 3, "soort" to "onbekend"),
                ),
            )
            uit[jouwrondeId(8)] = mapOf(
                "state" to "ok",
                "spelers" to spelers.associateWith { p ->
                    mapOf(
                        "kop" to "Een ronde om snel te vergeten",
                        "blokken" to listOf(
                            mapOf("soort" to "tekst", "tekst" to "$p had de goede richting, maar de doelpunten vielen net verkeerd."),
                            mapOf("soort" to "wedstrijd", "wedstrijd" to w8.id, "tekst" to "Hier lagen de punten voor het oprapen.", "toon" to "negatief"),
                            mapOf("soort" to "cijfer", "getal" to 3, "label" to "goede winnaars", "toon" to "positief"),
                            mapOf("soort" to "duel", "speler" to spelers[(spelers.indexOf(p) + 1) % spelers.size], "tekst" to "Nipt verloren van je buurman in de stand."),
                            mapOf("soort" to "citaat", "tekst" to "Volgende week beter.", "speler" to p),
                        ),
                    )
                },
            )
        }
        if (r9.isNotEmpty()) {
            val open = r9.last()
            uit[voorbeschouwingId(9)] = mapOf(
                "state" to "ok",
                "at" to nu - 30 * uur,
                "titel" to "Alles nog mogelijk in ronde 9",
                "inleiding" to listOf("De top staat dicht op elkaar en er staat een mooie Wedstrijd van de Dag op het programma."),
                "poule" to listOf("Speler 1 wil de koppositie terug. Speler 3 heeft genoeg aan een rustige ronde."),
                "wedstrijden" to listOf(
                    mapOf("id" to open.id, "titel" to "${open.home} tegen ${open.away}", "tekst" to "Twee ploegen in vorm. Een gelijkspel ligt voor de hand."),
                ),
            )
        }
        val clubsNieuws = listOf(clubs[0], clubs[1], clubs[4])
        uit[NIEUWS_ID] = mapOf(
            "items" to clubsNieuws.mapIndexed { i, c ->
                mapOf(
                    "id" to "proef-$i",
                    "kop" to listOf("$c haalt nieuwe spits", "Trainer van $c blijft langer", "$c wint oefenduel ruim")[i],
                    "sam" to "Verzonnen nieuwsbericht voor de proefmodus. Er staat geen echt nieuws in.",
                    "bron" to "Proefkrant",
                    "url" to "https://example.com/nieuws/$i",
                    "at" to nu - (i * 20 + 2) * uur,
                    "clubs" to listOf(c),
                )
            },
        )
        uit[prijzenId("half")] = mapOf(
            "state" to "ok",
            "at" to nu - 2 * 24 * uur,
            "upto" to 7,
            "titel" to "De prijzen van de eerste seizoenshelft",
            "inleiding" to listOf("Halverwege het seizoen is het tijd voor de eerste prijzen."),
            "prijzen" to listOf(
                mapOf("naam" to "Herfstkampioen", "uitleg" to "Meeste punten na de eerste helft", "winnaars" to listOf("Speler 3"), "waarde" to 142, "tekst" to "Speler 3 staat bovenaan, maar de rest zit dichtbij."),
                mapOf("naam" to "Scherpschutter", "uitleg" to "Meeste exacte uitslagen", "winnaars" to listOf("Speler 1", "Speler 5"), "waarde" to 6, "tekst" to "Twee deelnemers delen deze prijs."),
            ),
            "zinnen" to spelers.associateWith { p -> "$p, de tweede helft wordt jouw helft." },
            "claude" to spelers.associateWith { p ->
                mapOf(
                    "roast" to mapOf("t" to "$p koos weer voor de thuisploeg, en weer ging dat mis.", "r" to 6, "bron" to "terugblik"),
                    "compliment" to mapOf("t" to "$p zag als enige de verrassing aankomen.", "r" to 7, "bron" to "voorbeschouwing"),
                )
            },
        )
        return uit
    }
}
