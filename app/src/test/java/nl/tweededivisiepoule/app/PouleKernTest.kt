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

    @Test
    fun overzichtMetMakeScoringTeltWedstrijdenMedaillesEnExtraExactOp() {
        val kern = PouleKern(File(kernMap(), "punten.mjs").readText())
        val off = """
            {
              "rounds": {
                "r09": {
                  "round": 9,
                  "matches": [
                    {"id":"09-1","type":"Normaal","result":"2-1","_ko":1000},
                    {"id":"09-2","type":"Normaal","result":"1-1","_ko":1000},
                    {"id":"09-3","type":"Normaal","result":"","_ko":2000}
                  ]
                }
              },
              "preds": {
                "09_Speler 1": {"scores":{"09-1":"2-1","09-2":"0-2","09-3":"2-1"}},
                "09_Speler 2": {"scores":{"09-1":"0-0","09-2":"1-1","09-3":"1-0"}}
              },
              "players": ["Speler 1", "Speler 2"],
              "extras": {
                "Speler 1": {"standing":["Club A","Club B"],"topscorer":"Jan Jansen"},
                "Speler 2": {"standing":["Club B","Club A"],"topscorer":"Piet Pietersen"}
              },
              "final": {"standing":["Club A","Club B"],"topscorer":"Jan Jansen"}
            }
        """.trimIndent()
        val live = off.replace("""{"id":"09-3","type":"Normaal","result":"","_ko":2000}""", """{"id":"09-3","type":"Normaal","result":"1-0","_ko":2000}""")

        val o = kern.overzichtJson(off, live, nuMs = 5000L)
        // Officieel: Speler 1 heeft 10 + 0 = 10; Speler 2 heeft 0 + 10 = 10
        assertEquals(10, o.rp[9]?.get("Speler 1"))
        assertEquals(10, o.rp[9]?.get("Speler 2"))
        // Live (met 09-3 = 1-0): Speler 1 krijgt +5 (winnaar goed) -> 15; Speler 2 krijgt +10 (exact) -> 20
        assertEquals(15, o.rpLive[9]?.get("Speler 1"))
        assertEquals(20, o.rpLive[9]?.get("Speler 2"))
        // Medaille nog leeg omdat 09-3 officieel geen uitslag heeft
        assertEquals(emptyList<String>(), o.winnaars[9])
        // Extra punten: Speler 1 = 30 (kampioen) + 10 (plek 2) + 30 (topscorer) = 70; Speler 2 = 6 + 6 = 12
        assertEquals(70, o.extra["Speler 1"])
        assertEquals(12, o.extra["Speler 2"])
    }
}
