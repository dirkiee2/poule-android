package nl.tweededivisiepoule.app.kern

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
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

    private val lock = Any()
    private val bronZonderExport: String = zonderExport(bronTekst)

    private fun <T> metJs(blok: (RhinoContext, Scriptable) -> T): T = synchronized(lock) {
        val ctx = RhinoContext.enter()
        try {
            ctx.languageVersion = RhinoContext.VERSION_ES6
            ctx.isInterpretedMode = true
            val scope = ctx.initSafeStandardObjects()
            ctx.evaluateString(scope, bronZonderExport, "punten.mjs", 1, null)
            ctx.evaluateString(scope, UITLEG_JS, "uitleg.js", 1, null)
            blok(ctx, scope)
        } finally {
            RhinoContext.exit()
        }
    }

    /** Punten voor één wedstrijd (`calc` uit `punten.mjs`). Geen uitslag -> null. */
    fun calcJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? = metJs { ctx, scope ->
        val fn = scope.get("__calcJson", scope) as RhinoFunction
        val uit = fn.call(ctx, scope, scope, arrayOf(wedstrijdJson, voorspellingJson ?: "null"))
        val tekst = RhinoContext.toString(uit)
        if (tekst == "null" || tekst == "undefined") return@metJs null
        val obj = json.parseToJsonElement(tekst).jsonObject
        Uitkomst(
            pts = obj.getValue("pts").jsonPrimitive.int,
            base = obj.getValue("base").jsonPrimitive.int,
        )
    }

    /** Punten met categorie en kleur voor de schermen (`__uitleg`). */
    fun uitlegJson(wedstrijdJson: String, voorspellingJson: String?): Uitkomst? = metJs { ctx, scope ->
        val fn = scope.get("__uitlegJson", scope) as RhinoFunction
        val uit = fn.call(ctx, scope, scope, arrayOf(wedstrijdJson, voorspellingJson ?: "null"))
        val tekst = RhinoContext.toString(uit)
        if (tekst == "null" || tekst == "undefined") return@metJs null
        val obj = json.parseToJsonElement(tekst).jsonObject
        Uitkomst(
            pts = obj.getValue("pts").jsonPrimitive.int,
            base = obj.getValue("base").jsonPrimitive.int,
            hitH = obj.getValue("hitH").jsonPrimitive.boolean,
            hitA = obj.getValue("hitA").jsonPrimitive.boolean,
            perfect = obj.getValue("perfect").jsonPrimitive.boolean,
            cat = obj.getValue("cat").jsonPrimitive.content,
        )
    }

    fun zelfdeMaker(a: String, b: String): Boolean = metJs { ctx, scope ->
        val fn = scope.get("sameScorer", scope) as RhinoFunction
        RhinoContext.toBoolean(fn.call(ctx, scope, scope, arrayOf(a, b)))
    }

    fun isEigenDoelpunt(naam: String): Boolean = metJs { ctx, scope ->
        val fn = scope.get("isEd", scope) as RhinoFunction
        RhinoContext.toBoolean(fn.call(ctx, scope, scope, arrayOf(naam)))
    }

    /** Snelle partijverwerking binnen één Rhino-sessie (voor tests en grote rondes). */
    fun <T> inSessie(blok: Sessie.() -> T): T = metJs { ctx, scope ->
        Sessie(ctx, scope).blok()
    }

    class Sessie(
        private val ctx: RhinoContext,
        private val scope: Scriptable,
    ) {
        private val calcFn = scope.get("__calcJson", scope) as RhinoFunction
        private val uitlegFn = scope.get("__uitlegJson", scope) as RhinoFunction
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
            .replace(Regex("""for\s*\(\s*const\s+"""), "for (let ")
            .replace("Math.max(...pts.map(x => x[1]))", "Math.max.apply(null, pts.map(x => x[1]))")

        /**
         * Extra hulpfuncties voor JSON-uitwisseling en categorie/kleur van de weergave.
         * De punten zelf komen altijd rechtstreeks uit `calc` van `punten.mjs`.
         */
        private const val UITLEG_JS = """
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
"""
    }
}
