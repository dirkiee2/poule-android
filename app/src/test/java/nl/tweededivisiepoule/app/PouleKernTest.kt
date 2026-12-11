package nl.tweededivisiepoule.app

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import nl.tweededivisiepoule.app.kern.PouleKern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PouleKernTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun kernMap(): File {
        val prop = System.getProperty("poule.kern.dir")
        if (!prop.isNullOrBlank()) return File(prop)
        val lokaal = File("kern")
        return if (lokaal.exists()) lokaal else File("../kern")
    }

    @Test
    fun goldenTestgevallenKomenPreciesOvereenMetPuntenMjs() {
        val map = kernMap()
        val bron = File(map, "punten.mjs").readText()
        val golden = json.parseToJsonElement(File(map, "fixtures/golden.json").readText()).jsonObject
        val kern = PouleKern(bron)

        kern.inSessie {
            val gevallen = golden.getValue("gevallen").jsonArray
            assertTrue("Minstens 200 testgevallen verwacht", gevallen.size >= 200)
            gevallen.forEachIndexed { idx, el ->
                val obj = el.jsonObject
                val mJson = obj.getValue("m").toString()
                val pEl = obj.getValue("p")
                val pJson = if (pEl is JsonNull) null else pEl.toString()
                val uitEl = obj.getValue("uit")
                val echt = calcJson(mJson, pJson)

                if (uitEl is JsonNull) {
                    assertNull("Geval #$idx had null moeten zijn", echt)
                } else {
                    assertNotNull("Geval #$idx had een uitkomst moeten geven", echt)
                    val uitObj = uitEl.jsonObject
                    assertEquals("Geval #$idx pts", uitObj.getValue("pts").jsonPrimitive.int, echt!!.pts)
                    assertEquals("Geval #$idx base", uitObj.getValue("base").jsonPrimitive.int, echt.base)
                }
            }

            val namen = golden.getValue("namen").jsonArray
            namen.forEach { el ->
                val obj = el.jsonObject
                val a = obj.getValue("a").jsonPrimitive.content
                val b = obj.getValue("b").jsonPrimitive.content
                val verwacht = obj.getValue("gelijk").jsonPrimitive.boolean
                assertEquals("sameScorer('$a', '$b')", verwacht, zelfdeMaker(a, b))
            }

            val ed = golden.getValue("ed").jsonArray
            ed.forEach { el ->
                val obj = el.jsonObject
                val x = obj.getValue("x").jsonPrimitive.content
                val verwacht = obj.getValue("ed").jsonPrimitive.boolean
                assertEquals("isEd('$x')", verwacht, isEigenDoelpunt(x))
            }
        }
    }

    @Test
    fun uitlegGeeftJuisteNiveauEnCategorie() {
        val kern = PouleKern(File(kernMap(), "punten.mjs").readText())
        val exact = kern.uitlegJson(
            """{"id":"09-1","type":"WvdD","result":"2-1","scorerHome":"Jan Jansen","scorerAway":"Eigen doelpunt"}""",
            """{"scores":{"09-1":"2-1"},"sc":{"09-1":{"h":"jan  jansen","a":"e.d."}}}""",
        )
        assertNotNull(exact)
        assertEquals(20, exact!!.pts)
        assertEquals(12, exact.base)
        assertEquals(8, exact.bonus)
        assertTrue(exact.perfect)
        assertEquals(PouleKern.Uitkomst.Niveau.EXACT, exact.niveau)
        assertEquals("Exacte uitslag", exact.cat)

        val nulUitslag = kern.uitlegJson(
            """{"id":"09-2","type":"Normaal","result":""}""",
            """{"scores":{"09-2":"1-0"}}""",
        )
        assertNull(nulUitslag)
    }
}
