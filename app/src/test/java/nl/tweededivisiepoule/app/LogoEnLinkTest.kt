package nl.tweededivisiepoule.app

import android.net.Uri
import kotlinx.coroutines.runBlocking
import nl.tweededivisiepoule.app.melding.LinkVerzoek
import nl.tweededivisiepoule.app.ui.ClubLogos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LogoEnLinkTest {

    @Test
    fun slugIsGelijkAanDeWebapp() {
        assertEquals("jong-almere-city-fc", ClubLogos.slug("Jong Almere City FC"))
        assertEquals("hhc-hardenberg", ClubLogos.slug("HHC Hardenberg"))
        assertEquals("sc-meerwijk", ClubLogos.slug("  SC Meerwijk "))
        assertEquals("vv-cafe-u", ClubLogos.slug("VV Café Ü"))
        assertEquals("kanaalstreek-08", ClubLogos.slug("Kanaalstreek '08"))
    }

    @Test
    fun zonderWebadresGeenLogoMaarBeginletters() = runBlocking {
        ClubLogos.stel(RuntimeEnvironment.getApplication(), "")
        assertFalse(ClubLogos.aan)
        assertNull(ClubLogos.laad("VV Kanaalstreek"))
    }

    @Test
    fun weblinkOpentHetJuisteScherm() {
        val v = LinkVerzoek.vanUri(Uri.parse("https://poule.invalid/?tab=invullen&r=9"))!!
        assertEquals("ronde", v.tab)
        assertEquals(9, v.ronde)
        val tb = LinkVerzoek.vanUri(Uri.parse("https://poule.invalid/?tab=thuis&tb=8"))!!
        assertEquals(8, tb.terugblik)
        assertNull(LinkVerzoek.vanUri(Uri.parse("https://poule.invalid/")))
    }
}
