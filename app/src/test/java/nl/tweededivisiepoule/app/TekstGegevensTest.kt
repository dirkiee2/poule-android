package nl.tweededivisiepoule.app

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.data.TerugblikBlok
import nl.tweededivisiepoule.app.data.jouwRonde
import nl.tweededivisiepoule.app.data.liveBalkInfo
import nl.tweededivisiepoule.app.data.nieuws
import nl.tweededivisiepoule.app.data.prijzen
import nl.tweededivisiepoule.app.data.seizoenBeschikbaar
import nl.tweededivisiepoule.app.data.seizoenClaude
import nl.tweededivisiepoule.app.data.seizoenZin
import nl.tweededivisiepoule.app.data.tekst
import nl.tweededivisiepoule.app.data.terugblikId
import nl.tweededivisiepoule.app.data.voorbeschouwingId
import nl.tweededivisiepoule.app.data.wanneer
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.Tijd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Teksten van Claude, nieuws, prijzen en de live-balk lezen (fase 2), met verzonnen gegevens. */
class TekstGegevensTest {

    private fun maakState(): PouleState {
        val prop = System.getProperty("poule.kern.dir")
        val map = if (!prop.isNullOrBlank()) File(prop) else File("kern")
        return PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = PouleKern(File(map, "punten.mjs").readText()),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            nuMsInit = Tijd.ams("2026-10-17", "15:00")!!,
        )
    }

    @Test
    fun terugblikSlaatOnbekendeBlokkenOver() {
        val st = maakState()
        val t = st.tekst(terugblikId(8))
        assertNotNull(t)
        assertEquals(3, t!!.poule.size)
        assertEquals(
            listOf(TerugblikBlok.Soort.WEDSTRIJD, TerugblikBlok.Soort.CIJFER, TerugblikBlok.Soort.KLASSEMENT),
            t.blokken.map { it.soort },
        )
        assertEquals("Speler 3", t.blokken.last().rijen.first().naam)
        assertNotNull(st.tekst(voorbeschouwingId(9)))
    }

    @Test
    fun tekstZonderStatusOkTeltNiet() {
        val st = maakState()
        st.zetSeizoenLokaal(terugblikId(7), mapOf("state" to "bezig", "titel" to "Nog niet klaar"))
        assertNull(st.tekst(terugblikId(7)))
        st.zetSeizoenLokaal(terugblikId(6), mapOf("state" to "ok", "titel" to "Met tekst", "poule" to "Alinea een.\n\nAlinea twee."))
        assertEquals(listOf("Alinea een.", "Alinea twee."), st.tekst(terugblikId(6))!!.poule)
    }

    @Test
    fun jouwRondeEnPrijzenEnNieuws() {
        val st = maakState()
        val jr = st.jouwRonde(8, "Speler 2")
        assertNotNull(jr)
        assertEquals(5, jr!!.blokken.size)
        assertNull(st.jouwRonde(9, "Speler 2"))

        val pz = st.prijzen("half")
        assertNotNull(pz)
        assertEquals("142", pz!!.prijzen.first().waarde)
        assertEquals(listOf("Speler 1", "Speler 5"), pz.prijzen[1].winnaars)

        assertEquals("half" to 7, st.seizoenBeschikbaar())
        assertTrue(st.seizoenZin("Speler 4", "half").startsWith("Speler 4"))
        val (roast, compliment) = st.seizoenClaude("Speler 4", "half")
        assertEquals(6, roast!!.r)
        assertEquals("voorbeschouwing", compliment!!.bron)

        val alle = st.nieuws()
        assertEquals(3, alle.size)
        assertEquals(1, st.nieuws(Proefdata.clubs[0]).size)
        assertTrue(alle.zipWithNext().all { (a, b) -> a.at >= b.at })
    }

    @Test
    fun liveBalkAlleenAlsErIetsLiveIs() {
        val st = maakState()
        val info = st.liveBalkInfo()
        assertNotNull(info)
        assertEquals(9, info!!.ronde)
        assertEquals(2, info.aantal)
    }

    @Test
    fun wanneerInGewoonNederlands() {
        val nu = Tijd.ams("2026-10-17", "15:00")!!
        assertEquals("vandaag 14:05", wanneer(Tijd.ams("2026-10-17", "14:05")!!, nu))
        assertFalse(wanneer(nu - 3L * 86_400_000L, nu).contains("vandaag"))
    }
}
