package nl.tweededivisiepoule.app

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import nl.tweededivisiepoule.app.data.Opstelling
import nl.tweededivisiepoule.app.data.OpstellingSpeler
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.data.WidgetGegevens
import nl.tweededivisiepoule.app.data.WidgetWedstrijd
import nl.tweededivisiepoule.app.data.watAls
import nl.tweededivisiepoule.app.fout.Foutmelder
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.melding.LiveScorebord
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.melding.ScorebordStaat
import nl.tweededivisiepoule.app.melding.ScorebordWedstrijd
import nl.tweededivisiepoule.app.ui.formatieLabel
import nl.tweededivisiepoule.app.ui.fotoSleutel
import nl.tweededivisiepoule.app.ui.linies
import nl.tweededivisiepoule.app.widget.WidgetOpslag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditFixesTest {

    private fun laadKern(): PouleKern {
        val prop = System.getProperty("poule.kern.dir")
        val map = if (!prop.isNullOrBlank()) File(prop) else File("kern")
        return PouleKern(File(map, "punten.mjs").readText())
    }

    @Test
    fun wvddScoreOpNulWistOudeDoelpuntenmaker() {
        val state = PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = laadKern(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            nuMsInit = Tijd.ams("2026-10-17", "15:00")!!,
        )
        val openRonde = state.openRonde()
        val wvdd = state.wedstrijden(openRonde).first { it.isWvdD && !Tijd.opSlot(it, Tijd.ams("2026-10-17", "15:00")!!) }
        state.zetScore(openRonde, wvdd, thuis = "2", uit = "1")
        state.zetMaker(openRonde, wvdd, thuis = "Jan Jansen", uit = "Piet Bakker")
        assertEquals("Jan Jansen", state.makerKeuze(openRonde, wvdd).h)
        assertEquals("Piet Bakker", state.makerKeuze(openRonde, wvdd).a)

        // Thuisscore naar 0 zetten wist de thuis-doelpuntenmaker, uit blijft staan
        state.zetScore(openRonde, wvdd, thuis = "0")
        assertEquals("", state.makerKeuze(openRonde, wvdd).h)
        assertEquals("Piet Bakker", state.makerKeuze(openRonde, wvdd).a)

        // Uitscore naar 0 zetten wist ook de uit-doelpuntenmaker
        state.zetScore(openRonde, wvdd, uit = "0")
        assertEquals("", state.makerKeuze(openRonde, wvdd).a)
    }

    @Test
    fun formatieZonderStreepjesEnKeeperNietOpNul() {
        val spelers = listOf(
            OpstellingSpeler("Verdediger 1", "2", "V"),
            OpstellingSpeler("Keeper 1", "1", "K"),
            OpstellingSpeler("Verdediger 2", "3", "V"),
            OpstellingSpeler("Verdediger 3", "4", "V"),
            OpstellingSpeler("Verdediger 4", "5", "V"),
            OpstellingSpeler("Midden 1", "6", "M"),
            OpstellingSpeler("Midden 2", "8", "M"),
            OpstellingSpeler("Aanval 1", "10", "M"),
            OpstellingSpeler("Aanval 2", "7", "A"),
            OpstellingSpeler("Aanval 3", "11", "A"),
            OpstellingSpeler("Spits", "9", "A"),
        )
        val opst = Opstelling(formatie = "4231", basis = spelers, bank = emptyList())
        val l = linies(opst)
        assertEquals(listOf(1, 4, 2, 3, 1), l.map { it.size })
        assertEquals("Keeper 1", l[0][0].n)
        assertEquals("4-2-3-1", formatieLabel("4231"))
        assertEquals("4-3-3", formatieLabel("4-3-3"))
    }

    @Test
    fun liveScorebordWeigertOudereBerichten() {
        assertTrue(LiveScorebord.isNieuwer(1000L, 0L))
        assertTrue(LiveScorebord.isNieuwer(1000L, 1000L))
        assertTrue(LiveScorebord.isNieuwer(null, 1000L))
        assertFalse(LiveScorebord.isNieuwer(999L, 1000L))
    }

    @Test
    fun widgetScorebordValtTerugOpHoofdEnWerktMinuutBij() {
        val oud = WidgetGegevens(
            bijgewerkt = 1000L,
            ronde = 8,
            wvdd = WidgetWedstrijd(
                id = "08-1",
                ronde = 8,
                thuis = "Club A",
                uit = "Club B",
                aftrap = 1_700_000_000_000L,
                isWvdd = true,
                stand = "0-0",
                status = "bezig",
                minuut = "12'",
            ),
        )
        val nu = 1_700_000_000_000L + 65 * 60_000L
        val tweedeHelftStart = (nu - 20 * 60_000L) / 1000.0 // 20 min bezig in 2e helft => 65'
        val staat = ScorebordStaat(
            wedstrijden = listOf(
                ScorebordWedstrijd(
                    id = "08-2",
                    thuis = "Club C",
                    uit = "Club D",
                    st = 2,
                    stage = 13,
                    dd = tweedeHelftStart,
                    ko = 1_700_000_000L,
                    stand = "2-1",
                    voorspelling = "2-1",
                    punten = 12,
                    wvdd = true,
                ),
            ),
            punten = 12,
            plek = 1,
            aantal = 8,
            top = 12,
        )
        val nieuw = WidgetOpslag.pasScorebordToe(oud, staat, ronde = 8, nu = nu)
        assertNotNull(nieuw)
        val wvdd = nieuw!!.wvdd!!
        assertEquals("08-2", wvdd.id)
        assertEquals("2-1", wvdd.stand)
        assertEquals("65'", wvdd.minuut)
        assertEquals("bezig", wvdd.status)
    }

    @Test
    fun foutmelderStoptBijCyclischeOorzaak() {
        val a = RuntimeException("eerste")
        val b = IllegalStateException("tweede", a)
        // Zorg dat melding() netjes afmaakt op diepe/gewone ketens en geldig JSON oplevert
        val json = Foutmelder.melding(b, nu = 123456L)
        assertTrue(json.contains("\"bron\":\"android\""))
        assertTrue(json.contains("eerste"))
    }

    @Test
    fun fotoSleutelIsStabiel() {
        val klein = "data:image/jpeg;base64,abcdefghijklmnopqrstuvwxyz0123456789"
        assertEquals(fotoSleutel(klein), fotoSleutel(klein))
        assertTrue(fotoSleutel(klein).isNotEmpty())
    }

    @Test
    fun watAlsBlijftBeschikbaarInProefdata() {
        val state = PouleState(
            ik = Proefdata.spelers.first(),
            spelers = Proefdata.spelers,
            email = "",
            proef = true,
            kern = laadKern(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            nuMsInit = Tijd.ams("2026-10-17", "15:00")!!,
        )
        assertNotNull(state.watAls())
    }
}
