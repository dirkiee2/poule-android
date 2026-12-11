package nl.tweededivisiepoule.app

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.watAls
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Makers
import nl.tweededivisiepoule.app.model.StandSoort
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Voorspelling
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.eindstandPunten
import nl.tweededivisiepoule.app.model.norm
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.slug
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PouleLogicaTest {

    private fun laadKern(): PouleKern {
        val prop = System.getProperty("poule.kern.dir")
        val map = if (!prop.isNullOrBlank()) File(prop) else File("kern")
        return PouleKern(File(map, "punten.mjs").readText())
    }

    @Test
    fun tijdRegelsVoorNederlandseTijdEnUitgesteldeWedstrijden() {
        // Wintertijd (+01:00): 2026-12-06 14:30 Amsterdam == 13:30 UTC
        val winter = Tijd.ams("2026-12-06", "14:30")
        assertNotNull(winter)
        assertEquals("2026-12-06", Tijd.dag(winter!!))
        assertEquals("14:30", Tijd.klok(winter))

        // Uitgesteld zonder nieuwe datum blijft invulbaar (niet op slot en niet begonnen)
        val zonderDatum = Wedstrijd(
            id = "08-1",
            home = "Club A",
            away = "Club B",
            date = "2026-12-06",
            time = "14:30",
            status = "uitgesteld",
            origDate = "2026-12-06",
            origTime = "14:30",
        )
        assertTrue(Tijd.uitgesteld(zonderDatum))
        assertTrue(Tijd.geenNieuweDatum(zonderDatum))
        assertFalse(Tijd.opSlot(zonderDatum, nuMs = winter + 3_600_000L))
        assertFalse(Tijd.begonnen(zonderDatum, nuMs = winter + 3_600_000L))

        // Gestaakt blijft op slot vanaf lockAt, zelfs als nieuwe inhaaldatum in de toekomst ligt
        val gestaakt = Wedstrijd(
            id = "08-2",
            home = "Club C",
            away = "Club D",
            date = "2026-12-20",
            time = "14:30",
            status = "gestaakt",
            origDate = "2026-12-06",
            origTime = "14:30",
            lockAt = winter,
        )
        assertTrue(Tijd.opSlot(gestaakt, nuMs = winter + 60_000L))
        assertEquals(winter, Tijd.slotMoment(gestaakt))
    }

    @Test
    fun proefdataKlassementEnCompetitieRekenenViaPuntenMjs() {
        val nu = Tijd.ams("2026-10-17", "15:00")!!
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val state = PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = laadKern(),
            scope = scope,
            nuMsInit = nu,
        )

        assertTrue(state.geladen)
        assertEquals("2026/27", state.seizoenJaren)
        assertTrue("Ronde 9 moet live wedstrijden hebben", state.ietsLive())
        assertEquals(2, state.liveWedstrijden().size)
        assertEquals(1, state.inhaalWedstrijden().size)
        assertEquals(8, state.laatsteAfgeslotenRonde())
        assertEquals(9, state.openRonde())

        val officieel = state.stand(tot = 8, metExtras = false, liveMee = false)
        val live = state.stand(tot = 9, metExtras = false, liveMee = true)
        assertEquals(8, officieel.size)
        assertEquals(1, officieel.first().rank)
        assertTrue(officieel.first().pts > 0)
        assertTrue(live.first().pts >= officieel.first().pts)

        val watAls = requireNotNull(state.watAls())
        assertEquals(8, watAls.rijen.size)
        assertTrue(watAls.rijen.all { it.extra >= 0 && it.pts == it.nu + it.extra })

        val comp = state.competitieStand(liveMee = false, soort = StandSoort.TOTAAL)
        assertEquals(18, comp.size)
        assertEquals(1, comp.first().pos)
        assertTrue(comp.first().pts >= comp.last().pts)
    }

    @Test
    fun verschilBerekeningSlaatAlleenVolledigeEnOpenWedstrijdenOp() {
        val nu = Tijd.ams("2026-10-17", "15:00")!!
        val openM = Wedstrijd(id = "10-1", home = "A", away = "B", date = "2026-10-18", time = "14:30", type = "WvdD")
        val dichtM = Wedstrijd(id = "10-2", home = "C", away = "D", date = "2026-10-17", time = "14:00")
        val halfM = Wedstrijd(id = "10-3", home = "E", away = "F", date = "2026-10-18", time = "16:00")
        val cur = Voorspelling(scores = mapOf("10-1" to "1-0", "10-2" to "2-0"))

        val v = PouleState.berekenVerschil(
            huidig = cur,
            wedstrijden = listOf(openM, dichtM, halfM),
            scores = mapOf(
                "10-1" to ("2" to "1"),
                "10-2" to ("9" to "9"), // al op slot: mag niet opgeslagen worden
                "10-3" to ("1" to ""),  // half ingevuld: telt als half
            ),
            makers = mapOf("10-1" to Makers(h = "Jan Jansen", a = "")),
            nuMs = nu,
        )

        assertEquals(mapOf("10-1" to "2-1"), v.nieuweScores)
        assertEquals(Makers(h = "Jan Jansen", a = ""), v.sc["10-1"])
        assertEquals(setOf("10-1"), v.gewijzigd)
        assertEquals(1, v.half)
    }

    @Test
    fun hulpfunctiesVoorScoreSlugEnEindstand() {
        assertEquals(2 to 1, parseScore(" 2 - 1 "))
        assertNull(parseScore("2-"))
        assertEquals("vv-katwijk", slug("VV Katwijk"))
        assertEquals("emile dupre", norm("  Émile   Dupré "))
        assertEquals(
            30 + 10 + 6 + 2,
            eindstandPunten(
                voorspeld = listOf("A", "B", "D", "F", "C"),
                volgorde = listOf("A", "B", "C", "D"),
            ),
        )
    }
}
