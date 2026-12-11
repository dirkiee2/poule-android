package nl.tweededivisiepoule.app

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.Proefdata
import nl.tweededivisiepoule.app.data.widgetGegevens
import nl.tweededivisiepoule.app.fout.Foutmelder
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.melding.LinkVerzoek
import nl.tweededivisiepoule.app.melding.LiveScorebord
import nl.tweededivisiepoule.app.melding.Meldingen
import nl.tweededivisiepoule.app.melding.ScorebordStaat
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.widget.hoeLang
import nl.tweededivisiepoule.app.widget.opSlotTekst
import nl.tweededivisiepoule.app.widget.achterTekst
import nl.tweededivisiepoule.app.widget.wvddStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Fase 3: meldingen, links, live scorebord, widgets en de crashmelder (verzonnen gegevens). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FaseDrieTest {
    private lateinit var context: Context

    @Before
    fun zetKlaar() {
        context = ApplicationProvider.getApplicationContext()
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun Notification.samen() = flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun meldingen(): List<Notification> =
        shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    @Test
    fun linksUitMeldingenEnWidgets() {
        val tb = LinkVerzoek.vanLink("./?tab=thuis&tb=9")
        assertEquals("thuis", tb.tab); assertEquals(9, tb.terugblik)
        assertEquals("ronde", LinkVerzoek.vanLink("./?tab=invullen").tab)
        val r = LinkVerzoek.vanLink("./?r=11")
        assertEquals("ronde", r.tab); assertEquals(11, r.ronde)
        assertEquals("half", LinkVerzoek.vanLink("./?tab=thuis&pz=half").prijzen)
        assertNull(LinkVerzoek.vanLink("./?pz=raar").prijzen)
        assertEquals("thuis", LinkVerzoek.vanLink("./").tab)
        assertEquals("thuis", LinkVerzoek.vanLink("./?tab=onzin").tab)
        val w = LinkVerzoek.vanUri(Uri.parse("poule://ronde?r=9"))!!
        assertEquals("ronde", w.tab); assertEquals(9, w.ronde)
        assertEquals("stand", LinkVerzoek.vanUri(Uri.parse("poule://stand"))!!.tab)
        assertEquals(10, LinkVerzoek.vanUri(Uri.parse("https://voorbeeld.web.app/?tab=thuis&vb=10"))!!.voorbeschouwing)
        assertNull(LinkVerzoek.vanUri(Uri.parse("https://voorbeeld.web.app/privacy.html")))
        assertNull(LinkVerzoek.vanUri(Uri.parse("mailto:iemand")))
    }

    @Test
    fun herinneringKrijgtKnoppenEnGroep() {
        Meldingen.toon(
            context,
            mapOf(
                "title" to "Ronde 11 begint over 1 uur", "body" to "Je hebt nog 3 wedstrijden open.", "url" to "./?tab=ronde",
                "tag" to "aftrap-r11", "thread" to "ronde-11", "category" to "invullen", "kanaal" to "herinnering", "voorrang" to "high",
            ),
        )
        val n = meldingen().first { !it.samen() }
        assertEquals("herinnering", n.channelId)
        assertEquals("ronde-11", n.group)
        assertEquals(listOf("Invullen", "Herinner me over 1 uur"), n.actions.map { it.title.toString() })
        assertTrue("groepsmelding erbij", meldingen().any { it.samen() && it.group == "ronde-11" })
        // dezelfde tag vervangt de vorige melding
        Meldingen.toon(context, mapOf("title" to "Nog 30 minuten", "body" to "x", "tag" to "aftrap-r11", "thread" to "ronde-11", "category" to "invullen", "kanaal" to "herinnering"))
        assertEquals(1, meldingen().count { !it.samen() })
        // gewone melding: geen knoppen, kanaal algemeen
        Meldingen.toon(context, mapOf("title" to "Ronde 10 is klaar", "body" to "Je haalde 23 punten.", "tag" to "uitslag-r10", "thread" to "ronde-10", "kanaal" to "algemeen"))
        val klaar = meldingen().first { it.extras.getString(Notification.EXTRA_TITLE) == "Ronde 10 is klaar" }
        assertEquals("algemeen", klaar.channelId); assertEquals(0, klaar.actions?.size ?: 0)
        // lege melding: niets
        val voor = meldingen().size
        Meldingen.toon(context, mapOf("tag" to "leeg"))
        assertEquals(voor, meldingen().size)
    }

    @Test
    fun zonderToestemmingGeenMelding() {
        shadowOf(context as Application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(Meldingen.toegestaan(context))
        Meldingen.toon(context, mapOf("title" to "x", "body" to "y", "tag" to "t"))
        assertTrue(meldingen().isEmpty())
    }

    // Zelfde vorm als rondeStaten in cloudflare/liveact.mjs (poule-app)
    private val staatJson = """
        {"w":[{"id":"10-2","h":"VV Kanaalstreek","a":"SC Meerwijk","st":2,"stage":13,"dd":1792243200,"ko":1792240500,"wvdd":true,"s":"1-0","v":"2-1","p":7},
              {"id":"10-3","h":"RKSV De Bollen","a":"FC Lindenhout","st":4,"stage":0,"dd":0,"ko":1792230000,"wvdd":false,"s":"2-2","v":"2-2","p":10},
              {"id":"10-4","h":"VV Zandvoorde","a":"SV Westerhaven","st":1,"stage":0,"dd":0,"ko":1792252800,"wvdd":false,"v":"0-2"}],
         "pt":17,"pl":2,"n":8,"top":21}
    """.trimIndent()

    @Test
    fun scorebordLeestDeStandVanDeServer() {
        val s = ScorebordStaat.lees(staatJson)!!
        assertEquals(17, s.punten); assertEquals(2, s.plek); assertEquals(8, s.aantal)
        assertEquals("10-2", s.hoofd!!.id)
        assertEquals((1792243200L - 45 * 60) * 1000, s.hoofd!!.klokVanaf)
        assertEquals("VV Kanaalstreek 1–0 SC Meerwijk · jij 2–1 · +7", LiveScorebord.regel(s.wedstrijden[0]))
        assertEquals("RKSV De Bollen 2–2 FC Lindenhout (einde) · jij 2–2 · +10", LiveScorebord.regel(s.wedstrijden[1]))
        assertTrue(LiveScorebord.regel(s.wedstrijden[2]).startsWith("VV Zandvoorde ${Tijd.klok(1792252800L * 1000)} SV Westerhaven"))
        assertEquals("Ronde 10 live · 17 pnt · 2e van 8", LiveScorebord.kop(10, s, klaar = false))
        assertNull(ScorebordStaat.lees("geen json"))

        LiveScorebord.vanServer(context, mapOf("soort" to "scorebord", "event" to "update", "ronde" to "10", "staat" to staatJson))
        val n = meldingen().single()
        assertEquals("scorebord", n.channelId)
        assertTrue("doorlopend", n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals("Ronde 10 live · 17 pnt · 2e van 8", n.extras.getString(Notification.EXTRA_TITLE))
        LiveScorebord.vanServer(context, mapOf("soort" to "scorebord", "event" to "end", "ronde" to "10", "staat" to staatJson))
        val eind = meldingen().single()
        assertTrue("na afloop weg te vegen", eind.flags and Notification.FLAG_ONGOING_EVENT == 0)
    }

    @Test
    fun widgetsKrijgenDeJuisteGegevens() {
        val map = System.getProperty("poule.kern.dir")?.takeIf { it.isNotBlank() }?.let(::File) ?: File("kern")
        val nu = Tijd.ams("2026-10-17", "15:00")!!
        val st = PouleState(
            ik = Proefdata.spelers.first(), spelers = Proefdata.spelers, email = "", proef = true,
            kern = PouleKern(File(map, "punten.mjs").readText()),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), nuMsInit = nu,
        )
        val g = st.widgetGegevens(nu)
        assertNotNull(g); g!!
        assertEquals(9, g.ronde)
        assertNotNull("er komt nog een aftrap", g.volgendeAftrap); assertTrue(g.volgendeAftrap!! > nu)
        assertEquals(8, g.deelnemers); assertTrue(g.plek in 1..8)
        assertTrue(g.live)
        assertEquals(g.ikTotaal, g.wedstrijden); assertTrue(g.ikIngevuld in 0..g.ikTotaal)
        val w = g.wvdd
        assertNotNull(w); w!!
        // Net als de iPhone-widget: eerst een wedstrijd die nu bezig is (Wedstrijd van de Dag eerst)
        val nuLive = st.liveWedstrijden()
        if (nuLive.isEmpty()) {
            assertEquals("09-8", w.id); assertNull("nog niet begonnen", w.stand); assertTrue(w.isWvdd)
        } else {
            val verwacht = nuLive.firstOrNull { it.second.isWvdD } ?: nuLive.first()
            assertEquals(verwacht.second.id, w.id)
        }
        assertEquals("Op slot over 25 min", opSlotTekst(nu + 25 * 60_000L, nu))
        assertEquals("Op slot over 2 dagen", opSlotTekst(nu + 50 * 3_600_000L, nu))
        assertEquals("Koploper", achterTekst(g.copy(plek = 1, achter = 0)))
        assertEquals("12 achter Speler 3", achterTekst(g.copy(plek = 4, achter = 12, koploper = "Speler 3")))
        assertEquals("Rust", wvddStatus(w.copy(status = "rust"), nu))
        assertEquals("za 17:00", wvddStatus(w.copy(status = "", aftrap = nu + 2 * 3_600_000L), nu))

        assertEquals("nog 25 min", hoeLang(nu + 25 * 60_000L, nu))
        assertEquals("nog 3 uur", hoeLang(nu + 3 * 3_600_000L, nu))
        assertEquals("morgen 17:00", hoeLang(nu + 26 * 3_600_000L, nu))
        assertEquals("begonnen", hoeLang(nu - 1, nu))
    }

    @Test
    fun crashmeldingVoorDeBeheerder() {
        Foutmelder.stap("tabblad ronde")
        Foutmelder.stap("venster Verslag(r=8, mid=08-5, tab=0)")
        val fout = IllegalStateException("buiten", IllegalArgumentException("binnen"))
        val o = Json.parseToJsonElement(Foutmelder.melding(fout, nu = 1_700_000_000_000L)).jsonObject
        assertEquals("android", o["bron"]!!.jsonPrimitive.content)
        assertEquals("IllegalArgumentException", o["soort"]!!.jsonPrimitive.content)
        val tekst = o["tekst"]!!.jsonPrimitive.content
        assertTrue(tekst.startsWith("java.lang.IllegalStateException: buiten")); assertTrue(tekst.contains("Oorzaak: java.lang.IllegalArgumentException: binnen"))
        assertTrue(tekst.length <= 6000)
        assertTrue(o["stappen"].toString().contains("tabblad ronde"))
        assertTrue(o["os"]!!.jsonPrimitive.content.startsWith("Android"))
        repeat(30) { Foutmelder.stap("stap $it") }
        assertEquals(20, Foutmelder.stappenNu().size)
    }
}
