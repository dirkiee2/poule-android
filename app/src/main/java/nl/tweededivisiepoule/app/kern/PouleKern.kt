package nl.tweededivisiepoule.app.kern

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.mozilla.javascript.Context as RhinoContext
import org.mozilla.javascript.Function as RhinoFunction
import org.mozilla.javascript.Scriptable

/**
 * De puntentelling van de poule. Rekent met `kern/punten.mjs`: een letterlijke kopie van
 * `scripts/punten.mjs` uit de webapp-repository, uitgevoerd met Mozilla Rhino.
 * Zo rekent Android met precies dezelfde code als de webapp, iPhone-app en meldingentaak.
 */
class PouleKern(bronTekst: String) {

    @Serializable
    data class Uitkomst(
        val pts: Int,
        val base: Int,
        val hitH: Boolean = false,
        val hitA: Boolean = false,
        val perfect: Boolean = false,
        val cat: String = "",
    ) {
        enum class Niveau { EXACT, GOED, IETS, NIETS }

        /** Kleur van het puntenbolletje (`tier` in de webapp). */
        val niveau: Niveau
            get() = when {
                perfect -> Niveau.EXACT
                base >= 5 -> Niveau.GOED
                pts > 0 -> Niveau.IETS
                else -> Niveau.NIETS
            }

        val bonus: Int
            get() = pts - base
    }

    data class Overzicht(
        val rp: Map<Int, Map<String, Int>> = emptyMap(),
        val rpLive: Map<Int, Map<String, Int>> = emptyMap(),
        val winnaars: Map<Int, List<String>> = emptyMap(),
        val extra: Map<String, Int> = emptyMap(),
    )

    private val lock = Any()
    private val bronZonderExport: String = zonderExport(bronTekst)

    private fun <T> metJs(blok: (RhinoContext, Scriptable) -> T): T = synchronized(lock) {
        val ctx = RhinoContext.enter()
        try {
            ctx.languageVersion = RhinoContext.VERSION_ES6
            ctx.isInterpretedMode = true
            val scope = ctx.initSafeStandardObjects()
            ctx.evaluateString(scope, bronZonderExport, "punten.mjs", 1, null)
            ctx.evaluateString(scope, HULP_JS, "hulp.js", 1, null)
            blok(ctx, scope)
        } finally {
            RhinoContext.exit()
        }
    }

    /** Punten voor één wedstrijd (`calc` uit `punten.mjs`). Geen uitslag -> null. */
    fun calcJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? = inSessie {
        calcJson(wedstrijdJson, voorspellingJson)
    }

    /** Punten met categorie en kleur voor de schermen (`__uitlegJson`). */
    fun uitlegJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? = inSessie {
        uitlegJson(wedstrijdJson, voorspellingJson)
    }

    /** Punten per ronde, rondewinnaars en extra punten via `makeScoring` uit `punten.mjs`. */
    fun overzichtJson(officieelJson: String, liveJson: String, nuMs: Long): Overzicht = inSessie {
        overzichtJson(officieelJson, liveJson, nuMs)
    }

    fun zelfdeMaker(a: String, b: String): Boolean = inSessie { zelfdeMaker(a, b) }

    fun isEigenDoelpunt(naam: String): Boolean = inSessie { isEigenDoelpunt(naam) }

    /** Snelle partijverwerking binnen één Rhino-sessie (voor tests en volledige rondes). */
    fun <T> inSessie(blok: Sessie.() -> T): T = metJs { ctx, scope ->
        Sessie(ctx, scope).blok()
    }

    class Sessie(
        private val ctx: RhinoContext,
        private val scope: Scriptable,
    ) {
        private val calcFn = scope.get("__calcJson", scope) as RhinoFunction
        private val uitlegFn = scope.get("__uitlegJson", scope) as RhinoFunction
        private val overzichtFn = scope.get("__overzichtJson", scope) as RhinoFunction
        private val sameScorerFn = scope.get("sameScorer", scope) as RhinoFunction
        private val isEdFn = scope.get("isEd", scope) as RhinoFunction

        fun calcJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? {
            val uit = calcFn.call(ctx, scope, scope, arrayOf(wedstrijdJson, voorspellingJson ?: "null"))
            val tekst = RhinoContext.toString(uit)
            if (tekst == "null" || tekst == "undefined") return null
            val obj = json.parseToJsonElement(tekst).jsonObject
            return Uitkomst(
                pts = obj.getValue("pts").jsonPrimitive.int,
                base = obj.getValue("base").jsonPrimitive.int,
            )
        }

        fun uitlegJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? {
            val uit = uitlegFn.call(ctx, scope, scope, arrayOf(wedstrijdJson, voorspellingJson ?: "null"))
            val tekst = RhinoContext.toString(uit)
            if (tekst == "null" || tekst == "undefined") return null
            val obj = json.parseToJsonElement(tekst).jsonObject
            return Uitkomst(
                pts = obj.getValue("pts").jsonPrimitive.int,
                base = obj.getValue("base").jsonPrimitive.int,
                hitH = obj.getValue("hitH").jsonPrimitive.boolean,
                hitA = obj.getValue("hitA").jsonPrimitive.boolean,
                perfect = obj.getValue("perfect").jsonPrimitive.boolean,
                cat = obj.getValue("cat").jsonPrimitive.content,
            )
        }

        fun overzichtJson(officieelJson: String, liveJson: String, nuMs: Long): Overzicht {
            val uit = overzichtFn.call(ctx, scope, scope, arrayOf<Any>(officieelJson, liveJson, nuMs.toDouble()))
            val tekst = RhinoContext.toString(uit)
            val obj = json.parseToJsonElement(tekst).jsonObject

            fun leesPerRonde(veld: String): Map<Int, Map<String, Int>> {
                val per = obj[veld]?.jsonObject ?: return emptyMap()
                return buildMap {
                    for ((k, v) in per) {
                        val r = k.toIntOrNull() ?: continue
                        val sp = v.jsonObject.mapValues { it.value.jsonPrimitive.int }
                        put(r, sp)
                    }
                }
            }

            val winnaars = buildMap<Int, List<String>> {
                val wObj = obj["winnaars"]?.jsonObject ?: return@buildMap
                for ((k, v) in wObj) {
                    val r = k.toIntOrNull() ?: continue
                    put(r, v.jsonArray.map { it.jsonPrimitive.content })
                }
            }

            val extra = buildMap<String, Int> {
                val eObj = obj["ex"]?.jsonObject ?: return@buildMap
                for ((k, v) in eObj) {
                    if (v !is JsonNull) put(k, v.jsonPrimitive.int)
                }
            }

            return Overzicht(
                rp = leesPerRonde("rp"),
                rpLive = leesPerRonde("rpLive"),
                winnaars = winnaars,
                extra = extra,
            )
        }

        fun zelfdeMaker(a: String, b: String): Boolean =
            RhinoContext.toBoolean(sameScorerFn.call(ctx, scope, scope, arrayOf(a, b)))

        fun isEigenDoelpunt(naam: String): Boolean =
            RhinoContext.toBoolean(isEdFn.call(ctx, scope, scope, arrayOf(naam)))
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun laadUitAssets(context: Context): PouleKern {
            val tekst = context.assets.open("punten.mjs").bufferedReader().use { it.readText() }
            return PouleKern(tekst)
        }

        fun zonderExport(tekst: String): String = tekst
            .replace(Regex("(?m)^export\\s+"), "")
            .replace(Regex("""\bconst\s+"""), "let ")
            .replace("Math.max(...pts.map(x => x[1]))", "Math.max.apply(null, pts.map(x => x[1]))")

        /**
         * Hulpfuncties voor JSON-uitwisseling, categorie/kleur en `makeScoring`-overzicht.
         * De punten zelf komen altijd rechtstreeks uit `punten.mjs`.
         */
        private const val HULP_JS = """
function __calcJson(mJson, pJson) {
  var m = JSON.parse(mJson);
  var p = pJson ? JSON.parse(pJson) : null;
  var c = calc(m, p);
  return c ? JSON.stringify(c) : 'null';
}
function __uitlegJson(mJson, pJson) {
  var m = JSON.parse(mJson);
  var p = pJson ? JSON.parse(pJson) : null;
  var c = calc(m, p);
  if (!c) return 'null';
  var r = parseScore(m.result), w = m.type === 'WvdD';
  var ps = p && p.scores ? parseScore(p.scores[m.id]) : null;
  var cat = 'Niet ingevuld';
  if (ps) {
    var sg = function(x) { return Math.sign(x[0] - x[1]); };
    if (ps[0] === r[0] && ps[1] === r[1]) cat = 'Exacte uitslag';
    else if (sg(ps) === sg(r)) cat = sg(r) === 0 ? 'Gelijkspel goed' : (ps[0] === r[0] || ps[1] === r[1]) ? 'Winnaar + goals van één ploeg' : 'Winnaar goed';
    else if (ps[0] === r[0]) cat = 'Goals thuisploeg goed';
    else if (ps[1] === r[1]) cat = 'Goals uitploeg goed';
    else cat = 'Niets goed';
  }
  var hitH = false, hitA = false;
  if (w && p) {
    var sp = scPred(p, m);
    var none = function(x) { return !String(x || '').trim(); };
    hitH = r[0] > 0 ? sameScorer(sp.h, m.scorerHome) : !!ps && none(sp.h);
    hitA = r[1] > 0 ? sameScorer(sp.a, m.scorerAway) : !!ps && none(sp.a);
  }
  var perfect = c.base >= 10 && (!w || ((r[0] === 0 || hitH) && (r[1] === 0 || hitA)));
  return JSON.stringify({ pts: c.pts, base: c.base, hitH: hitH, hitA: hitA, perfect: perfect, cat: cat });
}
function __overzichtJson(offJson, liveJson, now) {
  var D = JSON.parse(offJson);
  var Dlive = JSON.parse(liveJson);
  D.kickoff = function(m) { return m._ko; };
  Dlive.kickoff = function(m) { return m._ko; };
  var s = makeScoring(D), sl = makeScoring(Dlive);
  var rp = {}, rpLive = {}, winnaars = {};
  var rns = s.roundNums();
  for (var i = 0; i < rns.length; i++) {
    var r = rns[i];
    rp[r] = {}; rpLive[r] = {};
    for (var j = 0; j < D.players.length; j++) {
      var p = D.players[j];
      rp[r][p] = s.roundPoints(r, p);
      rpLive[r][p] = sl.roundPoints(r, p);
    }
    winnaars[r] = s.medalWinners(r, now);
  }
  var ex = {};
  var rk = s.ranking(0, true, now);
  for (var k = 0; k < rk.length; k++) {
    ex[rk[k].p] = rk[k].ex;
  }
  return JSON.stringify({ rp: rp, rpLive: rpLive, winnaars: winnaars, ex: ex });
}
"""
    }
}
