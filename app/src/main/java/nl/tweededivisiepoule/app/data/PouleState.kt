package nl.tweededivisiepoule.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestoreSettings
import java.text.Collator
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.ClubRij
import nl.tweededivisiepoule.app.model.EIGEN_DOELPUNT
import nl.tweededivisiepoule.app.model.ExtraVoorspelling
import nl.tweededivisiepoule.app.model.KlaarStatus
import nl.tweededivisiepoule.app.model.LiveStand
import nl.tweededivisiepoule.app.model.Makers
import nl.tweededivisiepoule.app.model.MeldingVoorkeuren
import nl.tweededivisiepoule.app.model.PredStatus
import nl.tweededivisiepoule.app.model.Ronde
import nl.tweededivisiepoule.app.model.SelectieGroep
import nl.tweededivisiepoule.app.model.SpelerProfiel
import nl.tweededivisiepoule.app.model.StandRij
import nl.tweededivisiepoule.app.model.StandSoort
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.model.Topscorer
import nl.tweededivisiepoule.app.model.Voorspelling
import nl.tweededivisiepoule.app.model.Wedstrijd
import nl.tweededivisiepoule.app.model.achternaamSleutel
import nl.tweededivisiepoule.app.model.eindstandPunten
import nl.tweededivisiepoule.app.model.norm
import nl.tweededivisiepoule.app.model.pad2
import nl.tweededivisiepoule.app.model.parseScore
import nl.tweededivisiepoule.app.model.slug
import nl.tweededivisiepoule.app.model.zelfdeNaam

sealed interface OpslagStatus {
    data object Rust : OpslagStatus
    data object Bezig : OpslagStatus
    data class Opgeslagen(val tijdMs: Long) : OpslagStatus
    data class Half(val aantal: Int) : OpslagStatus
    data object Offline : OpslagStatus
    data class Fout(val melding: String) : OpslagStatus
}

data class Concept(
    val scores: Map<String, Pair<String, String>> = emptyMap(),
    val makers: Map<String, Makers> = emptyMap(),
)

data class VoorspellingVerschil(
    /** Nieuwe uitslag per wedstrijd; null = verwijderen. */
    val nieuweScores: Map<String, String?> = emptyMap(),
    val sc: Map<String, Makers> = emptyMap(),
    val gewijzigd: Set<String> = emptySet(),
    val half: Int = 0,
    val afgehandeld: Concept = Concept(),
)

/**
 * Centrale gegevensstaat van de poule (zowel echte Firestore-koppeling als Proefmodus).
 * Volgt exact dezelfde lees- en schrijfregels als de webapp en `PouleData.swift`:
 * - offline lokale cache staat altijd aan (`PersistentCacheSettings`);
 * - `matchpreds` van anderen alleen voor de laatste 14 dagen (en vernieuwt bij elke nieuwe aftrap);
 * - opslaan gaat automatisch naar `preds`, `matchpreds` en `predstatus`, nooit met een lege `scores`-map.
 */
class PouleState(
    val ik: String,
    val spelers: List<String>,
    val email: String,
    val proef: Boolean,
    private val kern: PouleKern,
    private val scope: CoroutineScope,
    private val prefs: SharedPreferences? = null,
    nuMsInit: Long = System.currentTimeMillis(),
) {
    var rondes by mutableStateOf<Map<Int, Ronde>>(emptyMap())
        private set
    var geladen by mutableStateOf(false)
        private set
    var laadFout by mutableStateOf<String?>(null)
        private set
    var voorspellingen by mutableStateOf<Map<String, Voorspelling>>(emptyMap())
        private set
    var predStatus by mutableStateOf<Map<String, PredStatus>>(emptyMap())
        private set
    var selecties by mutableStateOf<Map<String, List<SelectieGroep>>>(emptyMap())
        private set
    var profielen by mutableStateOf<Map<String, SpelerProfiel>>(emptyMap())
        private set
    var liveStanden by mutableStateOf<Map<String, LiveStand>>(emptyMap())
        private set
    var topscorers by mutableStateOf<List<Topscorer>>(emptyList())
        private set
    var topscorersBijgewerkt by mutableStateOf("")
        private set
    var extras by mutableStateOf<Map<String, ExtraVoorspelling>>(emptyMap())
        private set
    var finale by mutableStateOf<ExtraVoorspelling?>(null)
        private set
    var handmatigLive by mutableStateOf(false)
        private set
    var hulpUrl by mutableStateOf<String?>(null)
        private set
    var concepten by mutableStateOf<Map<Int, Concept>>(emptyMap())
        private set
    var opslag by mutableStateOf<OpslagStatus>(OpslagStatus.Rust)
        private set
    var tikMs by mutableLongStateOf(nuMsInit)
        private set
    var snelInvullen by mutableStateOf(prefs?.getBoolean(PREF_SNEL_INVULLEN, true) ?: true)
        private set

    /**
     * Losse documenten uit `season/` (verslagen, terugblik, voorbeschouwing, nieuws, …), pas geladen als een
     * scherm erom vraagt (`volgSeizoen`). Zelfde aanpak als de iPhone-app: zo blijft het aantal leesacties klein.
     */
    var seizoen by mutableStateOf<Map<String, Map<String, Any?>>>(emptyMap())
        private set
    private val seizoenVolg = mutableMapOf<String, ListenerRegistration>()

    /** Reacties per ronde en deelnemer (`reacties/09_Dirk`), zie ReactieGegevens.kt. */
    var reacties by mutableStateOf<Map<Int, Map<String, Reactie>>>(emptyMap())
        internal set
    internal val reactieVolg = mutableMapOf<Int, List<ListenerRegistration>>()

    /** Verborgen deelnemers (hooguit 20): hun bijnaam, foto en reacties zie je niet (`users/<uid>.verborgen`). */
    var verborgen by mutableStateOf(leesVerborgenLokaal())
        internal set

    internal fun huidigUid(): String? =
        if (proef) null else runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    private fun leesVerborgenLokaal(): Set<String> {
        val uid = huidigUid() ?: return emptySet()
        return prefs?.getStringSet("$PREF_VERBORGEN.$uid", emptySet())?.toSet() ?: emptySet()
    }

    internal fun bewaarVerborgenLokaal(v: Set<String>, gezet: Boolean? = null) {
        verborgen = v
        val uid = huidigUid() ?: return
        val ed = prefs?.edit()?.putStringSet("$PREF_VERBORGEN.$uid", v)
        if (gezet != null) ed?.putBoolean("$PREF_VERBORGEN.gezet.$uid", gezet)
        ed?.apply()
    }

    internal fun db(): FirebaseFirestore = firestoreDb()

    /** Live verloop van Flashscore per wedstrijd (`season/live-fs.m`), voor het wedstrijdverslag. */
    var liveFs by mutableStateOf<Map<String, Map<String, Any?>>>(emptyMap())
        private set

    private var ruwPreds: Map<String, Voorspelling> = emptyMap()
    private var mpEigen: Map<String, Map<String, Any?>> = emptyMap()
    private var mpBegonnen: Map<String, Map<String, Any?>> = emptyMap()
    private var liveFsRuw: Map<String, Map<String, Any?>> = emptyMap()
    internal var handmatigRuw: Map<String, Map<String, Map<String, Any?>>> = emptyMap()
        private set
    private var aftrapTs: Map<Int, Map<String, Timestamp>> = emptyMap()

    private var luisteraars = mutableListOf<ListenerRegistration>()
    private var begonnenLuisteraar: ListenerRegistration? = null
    private var begonnenSleutel: Long = 0L
    private var klokJob: Job? = null
    private var debounceJob: Job? = null
    private var opslaanJob: Job? = null
    private var opnieuwOpslaan = false
    private var opslagNr = 0

    private var overzichtCacheSleutel: Int = 0
    private var overzichtCacheWaarde: PouleKern.Overzicht? = null
    private val puntenCache = object : LinkedHashMap<String, PouleKern.Uitkomst?>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PouleKern.Uitkomst?>?): Boolean = size > 512
    }

    init {
        if (proef) {
            vulUitProef(Proefdata.bouw(nuMs = tikMs, ik = ik))
        } else {
            startFirestore()
            startKlok()
        }
    }

    fun vulUitProef(snap: Proefdata.Snapshot) {
        rondes = snap.rondes
        voorspellingen = snap.voorspellingen
        predStatus = snap.predStatus
        selecties = snap.selecties
        liveStanden = snap.liveStanden
        profielen = snap.profielen
        topscorers = snap.topscorers
        topscorersBijgewerkt = snap.topscorersBijgewerkt
        extras = snap.extras
        seizoen = snap.seizoen
        liveFs = snap.liveFs
        reacties = snap.reacties
        geladen = true
        overzichtCacheWaarde = null
        synchronized(puntenCache) { puntenCache.clear() }
    }

    fun stop() {
        luisteraars.forEach { it.remove() }
        luisteraars.clear()
        begonnenLuisteraar?.remove()
        begonnenLuisteraar = null
        klokJob?.cancel()
        debounceJob?.cancel()
        opslaanJob?.cancel()
        seizoenVolg.values.forEach { it.remove() }
        seizoenVolg.clear()
        reactieVolg.values.forEach { l -> l.forEach { it.remove() } }
        reactieVolg.clear()
    }

    /** Begin met luisteren naar `season/<id>` (één keer); de inhoud komt in [seizoen]. */
    fun volgSeizoen(id: String) {
        if (proef || seizoenVolg.containsKey(id)) return
        seizoenVolg[id] = firestoreDb().collection("season").document(id).addSnapshotListener { snap, _ ->
            if (snap == null) return@addSnapshotListener
            seizoen = seizoen + (id to (snap.data ?: emptyMap()))
        }
    }

    /** Proefmodus en tests: een seizoensdocument op het toestel zetten. */
    fun zetSeizoenLokaal(id: String, data: Map<String, Any?>) {
        seizoen = seizoen + (id to data)
    }

    /** Werk de klok bij (bijv. zodra de app terugkomt uit de achtergrond). */
    fun verversTijd() {
        if (proef) return
        tikMs = System.currentTimeMillis()
        herbouwLiveStanden()
        syncBegonnen()
    }

    private fun nuTijdMs(): Long = if (proef) tikMs else System.currentTimeMillis()

    private fun startKlok() {
        klokJob = scope.launch {
            while (true) {
                delay(30_000L)
                verversTijd()
            }
        }
    }

    // ---------- Namen, profiel & helpers ----------

    val rondeNummers: List<Int>
        get() = rondes.keys.sorted()

    val mijnProfiel: SpelerProfiel
        get() = profielen[ik] ?: SpelerProfiel()

    fun naam(p: String): String {
        if (p in verborgen) return p
        val nick = profielen[p]?.nick?.trim().orEmpty()
        return nick.ifEmpty { p }
    }

    /** Kleine profielfoto; leeg voor wie je hebt verborgen. */
    fun foto(p: String): String = if (p in verborgen) "" else profielen[p]?.foto.orEmpty()

    fun wedstrijden(r: Int): List<Wedstrijd> =
        (rondes[r]?.matches ?: emptyList()).sortedWith(
            compareBy<Wedstrijd> { it.date + it.time.ifEmpty { Tijd.STANDAARD_AFTRAP } }.thenBy { it.nr },
        )

    fun voorspelling(r: Int, p: String): Voorspelling? = voorspellingen[sleutel(r, p)]

    fun selectie(club: String): List<SelectieGroep> = selecties[slug(club)].orEmpty()

    val seizoenJaren: String?
        get() {
            val eersteDatum = rondeNummers.firstOrNull()?.let { wedstrijden(it).firstOrNull()?.date } ?: return null
            val jaar = eersteDatum.take(4).toIntOrNull() ?: return null
            val maand = eersteDatum.drop(5).take(2).toIntOrNull() ?: return null
            val begin = if (maand < 7) jaar - 1 else jaar
            return "$begin/${pad2((begin + 1) % 100)}"
        }

    // ---------- Live standen & puntentelling (via kern/punten.mjs) ----------

    fun live(m: Wedstrijd): LiveStand? {
        if (parseScore(m.result) != null || !Tijd.begonnen(m, tikMs)) return null
        return liveStanden[m.id]
    }

    fun metLive(m: Wedstrijd): Pair<Wedstrijd, Boolean> {
        val l = live(m) ?: return m to false
        return m.copy(
            result = l.score,
            scorerHome = if (m.isWvdD) l.sh else "",
            scorerAway = if (m.isWvdD) l.sa else "",
        ) to true
    }

    /** Veel punten in één keer uitrekenen (één Rhino-sessie). */
    internal fun <T> metKern(blok: PouleKern.Sessie.() -> T): T = kern.inSessie(blok)

    fun punten(r: Int, m: Wedstrijd, p: String, liveMee: Boolean = true): PouleKern.Uitkomst? {
        val mm = if (liveMee) metLive(m).first else m
        if (parseScore(mm.result) == null) return null
        val pred = voorspelling(r, p)
        val mk = if (mm.isWvdD && pred != null) pred.makers(mm) else null
        val sleutel = "${mm.id}|${mm.type}|${mm.result}|${mm.scorerHome}|${mm.scorerAway}|${pred?.scores?.get(mm.id)}|${mk?.h}|${mk?.a}"
        synchronized(puntenCache) {
            if (puntenCache.containsKey(sleutel)) return puntenCache[sleutel]
        }
        val uit = kern.uitlegJson(mm.alsJsonObject().toString(), pred?.alsJsonObject()?.toString())
        synchronized(puntenCache) { puntenCache[sleutel] = uit }
        return uit
    }

    fun overzicht(): PouleKern.Overzicht {
        val sleutel = listOf(rondes, voorspellingen, liveStanden, extras, finale, tikMs / 60_000L).hashCode()
        overzichtCacheWaarde?.let { if (sleutel == overzichtCacheSleutel) return it }
        val o = kern.overzichtJson(
            officieelJson = scoringJson(liveMee = false),
            liveJson = scoringJson(liveMee = true),
            nuMs = tikMs,
        )
        overzichtCacheSleutel = sleutel
        overzichtCacheWaarde = o
        return o
    }

    private fun scoringJson(liveMee: Boolean): String = buildJsonObject {
        put(
            "rounds",
            buildJsonObject {
                for ((r, ronde) in rondes) {
                    put(
                        Ronde.docId(r),
                        buildJsonObject {
                            put("round", r)
                            put(
                                "matches",
                                buildJsonArray {
                                    for (m0 in ronde.matches) {
                                        val m = if (liveMee) metLive(m0).first else m0
                                        add(m.alsJsonObject(metAftrap = Tijd.aftrap(m0)))
                                    }
                                },
                            )
                        },
                    )
                }
            },
        )
        put(
            "preds",
            buildJsonObject {
                for ((k, v) in voorspellingen) put(k, v.alsJsonObject())
            },
        )
        put("players", JsonArray(spelers.map { JsonPrimitive(it) }))
        put(
            "extras",
            buildJsonObject {
                for ((p, e) in extras) {
                    put(
                        p,
                        buildJsonObject {
                            put("standing", JsonArray(e.standing.map { JsonPrimitive(it) }))
                            put("topscorer", e.topscorer)
                        },
                    )
                }
            },
        )
        finale?.let { f ->
            put(
                "final",
                buildJsonObject {
                    put("standing", JsonArray(f.standing.map { JsonPrimitive(it) }))
                    put("topscorer", f.topscorer)
                },
            )
        }
    }.toString()

    fun rondePunten(r: Int, p: String, liveMee: Boolean = true): Int {
        val o = overzicht()
        return (if (liveMee) o.rpLive else o.rp)[r]?.get(p) ?: 0
    }

    fun rondeWinnaars(r: Int): List<String> = overzicht().winnaars[r].orEmpty()

    fun rondeHeeftUitslag(r: Int): Boolean = wedstrijden(r).any { parseScore(it.result) != null }

    fun rondeHeeftLive(r: Int): Boolean = wedstrijden(r).any { metLive(it).second }

    fun ietsLive(): Boolean = rondeNummers.any { rondeHeeftLive(it) }

    fun rondeAf(r: Int): Boolean {
        val ms = wedstrijden(r)
        val klaar = ms.filter { parseScore(it.result) != null }
        if (klaar.isEmpty()) return false
        if (klaar.size == ms.size) return true
        val laatste = klaar.maxOfOrNull { Tijd.aftrap(it) } ?: 0L
        val drieDagen = 3L * 86_400_000L
        return ms.all { m ->
            parseScore(m.result) != null || Tijd.uitgesteld(m) || Tijd.aftrap(m) > laatste + drieDagen
        }
    }

    fun laatsteAfgeslotenRonde(): Int = rondeNummers.lastOrNull { rondeAf(it) } ?: 0

    fun laatsteRondeMetUitslag(): Int = rondeNummers.lastOrNull { rondeHeeftUitslag(it) } ?: 0

    fun rondesBezig(): List<Int> {
        val lc = laatsteAfgeslotenRonde()
        return rondeNummers.filter { r ->
            if (r > lc) rondeHeeftUitslag(r) || rondeHeeftLive(r) else rondeHeeftLive(r)
        }
    }

    fun stand(tot: Int = rondeNummers.lastOrNull() ?: 0, metExtras: Boolean = true, liveMee: Boolean = false): List<StandRij> {
        val o = overzicht()
        val rp = if (liveMee) o.rpLive else o.rp
        val collator = Collator.getInstance(Locale.forLanguageTag("nl-NL"))
        val ruw = spelers.map { p ->
            var pts = 0
            var medals = 0
            for (r in rondeNummers) {
                if (r > tot) continue
                pts += rp[r]?.get(p) ?: 0
                if (o.winnaars[r]?.contains(p) == true) medals++
            }
            val ex = if (metExtras) o.extra[p] else null
            StandRij(p = p, pts = pts + (ex ?: 0), ex = ex, medals = medals, rank = 0)
        }.sortedWith { a, b ->
            when {
                a.pts != b.pts -> b.pts.compareTo(a.pts)
                a.medals != b.medals -> b.medals.compareTo(a.medals)
                else -> collator.compare(a.p, b.p)
            }
        }
        var rang = 0
        return ruw.mapIndexed { i, x ->
            if (i == 0 || x.pts != ruw[i - 1].pts || x.medals != ruw[i - 1].medals) rang = i + 1
            x.copy(rank = rang)
        }
    }

    // ---------- Thuis & Ronde helpers ----------

    fun openRonde(): Int {
        var beste: Int? = null
        var bk = Long.MAX_VALUE
        for (r in rondeNummers) {
            for (m in wedstrijden(r)) {
                if (!Tijd.opSlot(m, tikMs) && !Tijd.uitgesteld(m)) {
                    val k = Tijd.aftrap(m)
                    if (k < bk) {
                        bk = k
                        beste = r
                    }
                }
            }
        }
        return beste ?: rondeNummers.lastOrNull() ?: 1
    }

    fun startRonde(): Int {
        val o = openRonde()
        if (wedstrijden(o).any { Tijd.opSlot(it, tikMs) }) return o
        val rs = rondeNummers
        val idx = rs.indexOf(o)
        if (idx > 0) {
            val vorige = rs[idx - 1]
            val vandaag = Tijd.dag(tikMs)
            val bezig = wedstrijden(vorige).any { m ->
                val k = Tijd.aftrap(m)
                k <= tikMs && (Tijd.dag(k) == vandaag || tikMs - k < 14_400_000L)
            }
            if (bezig) return vorige
        }
        return o
    }

    fun liveWedstrijden(): List<Pair<Int, Wedstrijd>> {
        val vierUur = 4L * 3_600_000L
        return buildList {
            for (r in rondeNummers) {
                for (m in wedstrijden(r)) {
                    if (Tijd.begonnen(m, tikMs) && parseScore(m.result) == null && tikMs - Tijd.aftrap(m) <= vierUur) {
                        add(r to m)
                    }
                }
            }
        }
    }

    fun inhaalWedstrijden(): List<Pair<Int, Wedstrijd>> {
        val week = 7L * 86_400_000L
        return buildList {
            for (r in rondeNummers) {
                for (m in wedstrijden(r)) {
                    if (Tijd.uitgesteld(m) && !Tijd.begonnen(m, tikMs) && !Tijd.geenNieuweDatum(m)) {
                        if (Tijd.aftrap(m) - tikMs <= week) add(r to m)
                    }
                }
            }
        }.sortedBy { Tijd.aftrap(it.second) }
    }

    fun klaarStatus(r: Int): List<KlaarStatus> {
        val ms = wedstrijden(r)
        val wvs = ms.filter { it.isWvdD }
        val open = ms.filter { !Tijd.opSlot(it, tikMs) }
        return spelers.map { p ->
            val v = voorspelling(r, p)
            val st = predStatus[sleutel(r, p)]
            fun heeftScore(m: Wedstrijd): Boolean =
                parseScore(v?.scores?.get(m.id)) != null || (st?.filled?.contains(m.id) == true)

            fun heeftMakers(m: Wedstrijd): Boolean {
                val ps = parseScore(v?.scores?.get(m.id))
                if (ps != null && v != null) {
                    val mk = v.makers(m)
                    return (ps.first == 0 || mk.h.isNotBlank()) && (ps.second == 0 || mk.a.isNotBlank())
                }
                return st?.scOk?.contains(m.id) == true
            }

            val n = ms.count(::heeftScore)
            val makersOk = wvs.all { heeftScore(it) && heeftMakers(it) }
            val klaar = ms.isNotEmpty() && open.all { heeftScore(it) && (!it.isWvdD || heeftMakers(it)) }
            KlaarStatus(
                p = p,
                n = n,
                totaal = ms.size,
                klaar = klaar,
                makersOntbreken = wvs.isNotEmpty() && n > 0 && !makersOk,
                alles = n == ms.size && makersOk,
            )
        }
    }

    fun openTeVullenAantal(): Int {
        if (!geladen) return 0
        val r = openRonde()
        val open = wedstrijden(r).filter { !Tijd.opSlot(it, tikMs) && !Tijd.uitgesteld(it) }
        if (open.isEmpty()) return 0
        return open.count { m ->
            val (sh, sa) = vakjes(r, m)
            val hi = sh.toIntOrNull()
            val ai = sa.toIntOrNull()
            if (hi == null || ai == null) {
                true
            } else if (m.isWvdD) {
                val mk = makerKeuze(r, m)
                (hi > 0 && mk.h.isBlank()) || (ai > 0 && mk.a.isBlank())
            } else {
                false
            }
        }
    }

    // ---------- Competitie, Topscorers & Extra ----------

    val clubs: List<String>
        get() = rondes.values.flatMap { it.matches }.flatMap { listOf(it.home, it.away) }.distinct().sorted()

    fun competitieStand(liveMee: Boolean, soort: StandSoort = StandSoort.TOTAAL): List<ClubRij> {
        val t = clubs.associateWith { ClubRij(club = it) }.toMutableMap()
        data class Item(val ko: Long, val m: Wedstrijd, val h: Int, val a: Int, val isLive: Boolean)

        val alle = buildList {
            for (r in rondeNummers) {
                for (m0 in wedstrijden(r)) {
                    val (m, isLive) = if (liveMee) metLive(m0) else (m0 to false)
                    val s = parseScore(m.result)
                    if (s != null) add(Item(Tijd.aftrap(m0), m, s.first, s.second, isLive))
                }
            }
        }.sortedBy { it.ko }

        fun tel(club: String, voor: Int, tegen: Int, isLive: Boolean) {
            val x = t[club] ?: ClubRij(club = club)
            val vormChar = when {
                voor > tegen -> 'W'
                voor < tegen -> 'V'
                else -> 'G'
            }
            t[club] = x.copy(
                gs = x.gs + 1,
                w = x.w + if (voor > tegen) 1 else 0,
                g = x.g + if (voor == tegen) 1 else 0,
                v = x.v + if (voor < tegen) 1 else 0,
                dv = x.dv + voor,
                dt = x.dt + tegen,
                pts = x.pts + when {
                    voor > tegen -> 3
                    voor == tegen -> 1
                    else -> 0
                },
                vorm = x.vorm + vormChar,
                live = x.live || isLive,
            )
        }

        for (item in alle) {
            if (soort != StandSoort.UIT) tel(item.m.home, item.h, item.a, item.isLive)
            if (soort != StandSoort.THUIS) tel(item.m.away, item.a, item.h, item.isLive)
        }

        return t.values.sortedWith(
            compareByDescending<ClubRij> { it.pts }
                .thenBy { it.gs }
                .thenByDescending { it.saldo }
                .thenByDescending { it.dv }
                .thenBy { it.club },
        ).mapIndexed { i, rij -> rij.copy(pos = i + 1) }
    }

    fun voorspeldDoor(spelerNaam: String): List<String> {
        val achter: (String) -> String = { norm(it.trim().split(Regex("""\s+""")).lastOrNull().orEmpty()) }
        return spelers.filter { p ->
            val t = extras[p]?.topscorer?.trim().orEmpty()
            t.isNotEmpty() && (zelfdeNaam(t, spelerNaam) || (!t.contains(" ") && achter(t) == achter(spelerNaam)))
        }
    }

    val heeftEindstand: Boolean
        get() = finale?.let { f -> f.standing.any { it.isNotBlank() } || f.topscorer.isNotBlank() } == true

    fun extraVergelijkVolgorde(): List<String> = when {
        heeftEindstand -> finale?.standing.orEmpty()
        laatsteRondeMetUitslag() > 0 -> competitieStand(liveMee = false).map { it.club }
        else -> emptyList()
    }

    fun topscorerLeiders(): List<Topscorer> {
        val maxG = topscorers.maxOfOrNull { it.goals } ?: 0
        return if (maxG > 0) topscorers.filter { it.goals == maxG } else emptyList()
    }

    fun extraProjectie(p: String): Int {
        val e = extras[p] ?: return 0
        var t = eindstandPunten(e.standing, extraVergelijkVolgorde())
        if (heeftEindstand) {
            val echt = finale?.topscorer.orEmpty()
            if (echt.isNotBlank() && zelfdeNaam(e.topscorer, echt)) t += 30
        } else if (topscorerLeiders().any { voorspeldDoor(it.naam).contains(p) }) {
            t += 30
        }
        return t
    }

    // ---------- Invullen & automatisch opslaan ----------

    fun vakjes(r: Int, m: Wedstrijd): Pair<String, String> {
        concepten[r]?.scores?.get(m.id)?.let { return it }
        val s = parseScore(voorspelling(r, ik)?.scores?.get(m.id))
        return if (s != null) s.first.toString() to s.second.toString() else "" to ""
    }

    fun makerKeuze(r: Int, m: Wedstrijd): Makers =
        concepten[r]?.makers?.get(m.id) ?: voorspelling(r, ik)?.makers(m) ?: Makers()

    fun zetScore(r: Int, m: Wedstrijd, thuis: String? = null, uit: String? = null) {
        if (Tijd.opSlot(m, nuTijdMs())) return
        val (h0, a0) = vakjes(r, m)
        val h = thuis?.filter { it.isDigit() }?.take(2) ?: h0
        val a = uit?.filter { it.isDigit() }?.take(2) ?: a0
        val cur = concepten[r] ?: Concept()
        var nieuweMakers = cur.makers
        if (m.isWvdD) {
            val k0 = makerKeuze(r, m)
            val kh = if (h.toIntOrNull() == 0) "" else k0.h
            val ka = if (a.toIntOrNull() == 0) "" else k0.a
            if (kh != k0.h || ka != k0.a) {
                nieuweMakers = nieuweMakers + (m.id to Makers(h = kh, a = ka))
            }
        }
        concepten = concepten + (r to cur.copy(scores = cur.scores + (m.id to (h to a)), makers = nieuweMakers))
        planOpslaan(direct = false)
    }

    fun zetMaker(r: Int, m: Wedstrijd, thuis: String? = null, uit: String? = null) {
        if (Tijd.opSlot(m, nuTijdMs())) return
        val k0 = makerKeuze(r, m)
        val k = Makers(h = thuis ?: k0.h, a = uit ?: k0.a)
        val cur = concepten[r] ?: Concept()
        concepten = concepten + (r to cur.copy(makers = cur.makers + (m.id to k)))
        planOpslaan(direct = true)
    }

    fun planOpslaan(direct: Boolean = false) {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            if (!direct) delay(900L)
            startOpslaan()
        }
    }

    private fun startOpslaan() {
        if (opslaanJob?.isActive == true) {
            opnieuwOpslaan = true
            return
        }
        opslaanJob = scope.launch {
            do {
                opnieuwOpslaan = false
                slaAllesOp()
            } while (opnieuwOpslaan)
        }
    }

    suspend fun slaAllesOp() {
        val snapshot = concepten.toMap()
        for ((r, concept) in snapshot) {
            slaRondeOp(r, concept)
        }
    }

    private suspend fun slaRondeOp(r: Int, concept: Concept) {
        val ms = wedstrijden(r)
        val cur = voorspelling(r, ik) ?: Voorspelling()
        val v = berekenVerschil(cur, ms, concept.scores, concept.makers, nuMs = nuTijdMs())

        if (v.nieuweScores.isEmpty() && v.sc.isEmpty()) {
            wisConcept(r, v.afgehandeld)
            opslag = when {
                v.half > 0 -> OpslagStatus.Half(v.half)
                cur.scores.isEmpty() -> OpslagStatus.Rust
                else -> OpslagStatus.Opgeslagen(System.currentTimeMillis())
            }
            return
        }

        if (proef) {
            zetLokaal(r, ik, cur, v)
            wisConcept(r, v.afgehandeld)
            opslag = if (v.half > 0) OpslagStatus.Half(v.half) else OpslagStatus.Opgeslagen(System.currentTimeMillis())
            return
        }

        opslag = OpslagStatus.Bezig
        wisConcept(r, v.afgehandeld)
        val nr = ++opslagNr
        val offlineTimer = scope.launch {
            delay(5_000L)
            if (opslagNr == nr && opslag == OpslagStatus.Bezig) opslag = OpslagStatus.Offline
        }

        try {
            schrijfVoorspellingNaarFirestore(r, ms, cur, v)
            offlineTimer.cancel()
            if (opslagNr == nr) {
                opslag = if (v.half > 0) OpslagStatus.Half(v.half) else OpslagStatus.Opgeslagen(System.currentTimeMillis())
            }
        } catch (e: Exception) {
            offlineTimer.cancel()
            if (e is CancellationException) throw e
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                opslag = OpslagStatus.Offline
            } else {
                // Concept terugzetten zodat "Opnieuw proberen" direct werkt
                val bestaand = concepten[r] ?: Concept()
                val hersteld = Concept(
                    scores = concept.scores + bestaand.scores,
                    makers = concept.makers + bestaand.makers,
                )
                concepten = concepten + (r to hersteld)
                opslag = OpslagStatus.Fout(e.localizedMessage ?: "Opslaan lukte niet.")
            }
        }
    }

    private fun zetLokaal(r: Int, p: String, cur: Voorspelling, v: VoorspellingVerschil) {
        val nieuweScores = cur.scores.toMutableMap()
        for ((mid, s) in v.nieuweScores) {
            if (s == null) nieuweScores.remove(mid) else nieuweScores[mid] = s
        }
        val nieuweSc = cur.sc.toMutableMap().apply { putAll(v.sc) }
        val key = sleutel(r, p)
        voorspellingen = voorspellingen + (
            key to cur.copy(
                scores = nieuweScores,
                sc = nieuweSc,
                heeftSc = cur.heeftSc || v.sc.isNotEmpty(),
            )
        )
        val ms = wedstrijden(r)
        val filled = ms.mapNotNull { m -> if (parseScore(nieuweScores[m.id]) != null) m.id else null }.toSet()
        val scOk = ms.mapNotNull { m ->
            val pr = parseScore(nieuweScores[m.id]) ?: return@mapNotNull null
            if (!m.isWvdD) return@mapNotNull null
            val mk = nieuweSc[m.id] ?: cur.makers(m)
            if ((pr.first == 0 || mk.h.isNotBlank()) && (pr.second == 0 || mk.a.isNotBlank())) m.id else null
        }.toSet()
        predStatus = predStatus + (key to PredStatus(filled = filled, scOk = scOk))
    }

    private fun wisConcept(r: Int, afgehandeld: Concept) {
        val c = concepten[r] ?: return
        val restScores = c.scores.filter { (k, v) -> afgehandeld.scores[k] != v }
        val restMakers = c.makers.filter { (k, v) -> afgehandeld.makers[k] != v }
        concepten = if (restScores.isEmpty() && restMakers.isEmpty()) {
            concepten - r
        } else {
            concepten + (r to Concept(restScores, restMakers))
        }
    }

    // ---------- Profiel & voorkeuren opslaan ----------

    fun zetSnelInvullen(aan: Boolean) {
        snelInvullen = aan
        prefs?.edit()?.putBoolean(PREF_SNEL_INVULLEN, aan)?.apply()
        scope.launch { runCatching { slaProfielVeldenOp(mapOf("quick" to aan)) } }
    }

    suspend fun slaProfielVeldenOp(velden: Map<String, Any>) {
        val oud = mijnProfiel
        val nieuw = oud.copy(
            nick = (velden["nick"] as? String) ?: oud.nick,
            fav = (velden["fav"] as? String) ?: oud.fav,
            foto = when {
                velden["foto"] is String -> velden["foto"] as String
                velden.containsKey("foto") -> ""
                else -> oud.foto
            },
            theme = (velden["theme"] as? String) ?: oud.theme,
            accent = (velden["accent"] as? String) ?: oud.accent,
            startTab = (velden["startTab"] as? String) ?: oud.startTab,
            fastFill = (velden["quick"] as? Boolean) ?: (velden["fastFill"] as? Boolean) ?: oud.fastFill,
            notif = (velden["notif"] as? Map<*, *>)?.let { MeldingVoorkeuren.uitMap(it) } ?: oud.notif,
        )
        profielen = profielen + (ik to nieuw)
        if (proef) return
        val db = firestoreDb()
        val data = velden.toMutableMap()
        data["updatedAt"] = FieldValue.serverTimestamp()
        db.collection("profiles").document(ik).set(data, SetOptions.merge()).await()
    }

    suspend fun slaProfielfotoOp(kleinDataUri: String, grootDataUri: String, fotoSleutel: String) {
        slaProfielVeldenOp(mapOf("foto" to kleinDataUri))
        if (proef) return
        if (grootDataUri.isNotEmpty() && grootDataUri.length <= 150_000) {
            runCatching {
                firestoreDb().collection("fotos").document(ik).set(
                    mapOf("f" to grootDataUri, "k" to fotoSleutel),
                ).await()
            }
        }
    }

    suspend fun verwijderProfielfoto() {
        val oud = mijnProfiel
        profielen = profielen + (ik to oud.copy(foto = ""))
        if (proef) return
        val db = firestoreDb()
        db.collection("profiles").document(ik).set(
            mapOf("foto" to FieldValue.delete(), "updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        ).await()
        runCatching { db.collection("fotos").document(ik).delete().await() }
    }

    // ---------- Firestore lezen & schrijven ----------

    private fun firestoreDb(): FirebaseFirestore {
        val db = FirebaseFirestore.getInstance()
        runCatching {
            db.firestoreSettings = firestoreSettings {
                setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            }
        }
        return db
    }

    private suspend fun schrijfVoorspellingNaarFirestore(
        r: Int,
        ms: List<Wedstrijd>,
        cur: Voorspelling,
        v: VoorspellingVerschil,
    ) {
        val db = firestoreDb()
        val wvs = ms.filter { it.isWvdD }
        val eerste = wvs.firstOrNull()
        val fsc = eerste?.let { v.sc[it.id] ?: cur.makers(it) } ?: Makers()

        val docData = mutableMapOf<String, Any>(
            "rk" to pad2(r),
            "round" to r,
            "player" to ik,
            "sh" to fsc.h,
            "sa" to fsc.a,
            "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to email.ifBlank { ik },
        )
        // Nooit een lege map meesturen voor scores (anders wist merge bestaande uitslagen)
        if (v.nieuweScores.isNotEmpty()) {
            docData["scores"] = v.nieuweScores.mapValues { (_, s) -> s ?: FieldValue.delete() }
        }
        if (v.sc.isNotEmpty()) {
            docData["sc"] = v.sc.mapValues { (_, mk) -> mapOf("h" to mk.h, "a" to mk.a) }
        }

        val samenScores = cur.scores.toMutableMap()
        for ((mid, s) in v.nieuweScores) {
            if (s == null) samenScores.remove(mid) else samenScores[mid] = s
        }
        val samenSc = wvs.associate { m -> m.id to (v.sc[m.id] ?: cur.makers(m)) }

        // Losse schrijfacties voor matchpreds + predstatus (net als in de webapp en iOS-app)
        for (mid in v.gewijzigd) {
            val m = ms.firstOrNull { it.id == mid } ?: continue
            val ko = aftrapTs[r]?.get(mid) ?: Timestamp(Date(Tijd.slotMoment(m)))
            val s = samenScores[mid].orEmpty()
            val mk = if (m.isWvdD) (samenSc[mid] ?: Makers()) else Makers()
            val ref = db.collection("matchpreds").document("${mid}_$ik")
            if (s.isEmpty() && mk.h.isEmpty() && mk.a.isEmpty()) {
                ref.delete()
            } else {
                val d = mutableMapOf<String, Any>(
                    "round" to r,
                    "rk" to pad2(r),
                    "matchId" to mid,
                    "player" to ik,
                    "kickoff" to ko,
                    "score" to s,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (m.isWvdD) {
                    d["scH"] = mk.h
                    d["scA"] = mk.a
                }
                ref.set(d, SetOptions.merge())
            }
        }

        val filled = mutableListOf<String>()
        val scOk = mutableListOf<String>()
        for (m in ms) {
            val pr = parseScore(samenScores[m.id]) ?: continue
            filled += m.id
            if (m.isWvdD) {
                val mk = samenSc[m.id] ?: Makers()
                if ((pr.first == 0 || mk.h.isNotBlank()) && (pr.second == 0 || mk.a.isNotBlank())) {
                    scOk += m.id
                }
            }
        }
        db.collection("predstatus").document(sleutel(r, ik)).set(
            mapOf(
                "round" to r,
                "rk" to pad2(r),
                "player" to ik,
                "filled" to filled,
                "scOk" to scOk,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        )

        db.collection("preds").document(sleutel(r, ik)).set(docData, SetOptions.merge()).await()
    }

    private fun startFirestore() {
        val db = firestoreDb()

        luisteraars += db.collection("rounds").addSnapshotListener { snap, err ->
            if (err != null) {
                verwerkFout(err)
                return@addSnapshotListener
            }
            if (snap == null || (snap.metadata.isFromCache && snap.isEmpty)) return@addSnapshotListener
            val nieuw = mutableMapOf<Int, Ronde>()
            val nieuwTs = mutableMapOf<Int, Map<String, Timestamp>>()
            for (doc in snap.documents) {
                val r = (doc.get("round") as? Number)?.toInt() ?: continue
                val ruwMs = (doc.get("matches") as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                val ms = ruwMs.mapIndexedNotNull { idx, map ->
                    val id = map["id"] as? String ?: return@mapIndexedNotNull null
                    Wedstrijd(
                        id = id,
                        nr = (map["nr"] as? Number)?.toInt()?.takeIf { it > 0 } ?: (idx + 1),
                        home = map["home"] as? String ?: "",
                        away = map["away"] as? String ?: "",
                        date = map["date"] as? String ?: "",
                        time = map["time"] as? String ?: "",
                        type = map["type"] as? String ?: "Normaal",
                        result = map["result"] as? String ?: "",
                        scorerHome = map["scorerHome"] as? String ?: "",
                        scorerAway = map["scorerAway"] as? String ?: "",
                        status = map["status"] as? String ?: "",
                        origDate = map["origDate"] as? String ?: "",
                        origTime = map["origTime"] as? String ?: "",
                        lockAt = (map["lockAt"] as? Number)?.toLong(),
                    )
                }
                val ko = mutableMapOf<String, Long>()
                val ts = mutableMapOf<String, Timestamp>()
                val ruwKo = doc.get("kickoffs") as? Map<*, *>
                ruwKo?.forEach { (k, v) ->
                    val key = k as? String ?: return@forEach
                    val t = v as? Timestamp ?: return@forEach
                    ko[key] = t.toDate().time
                    ts[key] = t
                }
                nieuw[r] = Ronde(round = r, matches = ms, kickoffs = ko)
                nieuwTs[r] = ts
            }
            rondes = nieuw
            aftrapTs = nieuwTs
            geladen = true
            herbouwLiveStanden()
            syncBegonnen()
        }

        luisteraars += db.collection("preds").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            ruwPreds = snap.documents.associate { doc ->
                doc.id to leesPreds(doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
            voegSamen()
        }

        luisteraars += db.collection("predstatus").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            predStatus = snap.documents.associate { doc ->
                val filled = (doc.get("filled") as? List<*>)?.mapNotNull { it as? String }.orEmpty().toSet()
                val scOk = (doc.get("scOk") as? List<*>)?.mapNotNull { it as? String }.orEmpty().toSet()
                doc.id to PredStatus(filled = filled, scOk = scOk)
            }
        }

        luisteraars += db.collection("profiles").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            val nieuw = snap.documents.associate { doc ->
                val d = doc.data.orEmpty()
                val foto = (d["foto"] as? String)?.takeIf { it.startsWith("data:image/") && it.length <= 20_000 }.orEmpty()
                doc.id to SpelerProfiel(
                    nick = d["nick"] as? String ?: "",
                    fav = d["fav"] as? String ?: "",
                    foto = foto,
                    theme = d["theme"] as? String ?: "auto",
                    accent = d["accent"] as? String ?: "telefoon",
                    startTab = d["startTab"] as? String ?: "thuis",
                    fastFill = (d["quick"] as? Boolean) ?: (d["fastFill"] as? Boolean) ?: true,
                    notif = MeldingVoorkeuren.uitMap(d["notif"] as? Map<*, *>),
                )
            }
            profielen = nieuw
            nieuw[ik]?.let { mijn ->
                snelInvullen = mijn.fastFill
                prefs?.edit()?.putBoolean(PREF_SNEL_INVULLEN, mijn.fastFill)?.apply()
            }
        }

        luisteraars += db.collection("squads").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            selecties = snap.documents.associate { doc -> doc.id to leesSelectie(doc.data.orEmpty()) }
            herbouwLiveStanden()
        }

        luisteraars += db.collection("live").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            handmatigRuw = snap.documents.associate { doc ->
                val sc = (doc.get("scores") as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                    val mid = k as? String ?: return@mapNotNull null
                    val m = v as? Map<*, *> ?: return@mapNotNull null
                    mid to m.entries.mapNotNull { (mk, mv) -> (mk as? String)?.let { it to mv } }.toMap()
                }.toMap()
                doc.id to sc
            }
            herbouwLiveStanden()
        }

        luisteraars += db.collection("season").document("live-fs").addSnapshotListener { snap, _ ->
            val m = (snap?.get("m") as? Map<*, *>).orEmpty()
            liveFsRuw = m.entries.mapNotNull { (k, v) ->
                val mid = k as? String ?: return@mapNotNull null
                val inner = v as? Map<*, *> ?: return@mapNotNull null
                mid to inner.entries.mapNotNull { (ik2, iv) -> (ik2 as? String)?.let { it to iv } }.toMap()
            }.toMap()
            liveFs = liveFsRuw
            herbouwLiveStanden()
        }

        luisteraars += db.collection("season").document("topscorers").addSnapshotListener { snap, _ ->
            val lijst = (snap?.get("list") as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
            val uit = lijst.map { item ->
                Topscorer(
                    naam = item["name"] as? String ?: "",
                    club = item["club"] as? String ?: "",
                    goals = (item["goals"] as? Number)?.toInt() ?: 0,
                    assists = (item["assists"] as? Number)?.toInt() ?: 0,
                )
            }
            topscorers = uit.mapIndexed { idx, x ->
                val plek = uit.indexOfFirst { it.goals == x.goals && it.assists == x.assists }.takeIf { it >= 0 } ?: idx
                x.copy(plek = plek + 1)
            }
            topscorersBijgewerkt = snap?.get("asOf") as? String ?: ""
        }

        luisteraars += db.collection("extras").addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            extras = snap.documents.associate { doc ->
                doc.id to ExtraVoorspelling(
                    standing = (doc.get("standing") as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                    topscorer = doc.get("topscorer") as? String ?: "",
                )
            }
        }

        luisteraars += db.collection("season").document("final").addSnapshotListener { snap, _ ->
            finale = snap?.data?.let { d ->
                ExtraVoorspelling(
                    standing = (d["standing"] as? List<*>)?.mapNotNull { it as? String }.orEmpty(),
                    topscorer = d["topscorer"] as? String ?: "",
                )
            }
        }

        luisteraars += db.collection("season").document("app").addSnapshotListener { snap, _ ->
            handmatigLive = (snap?.get("manualLive") as? Boolean) ?: false
            hulpUrl = snap?.get("hulpUrl") as? String
            herbouwLiveStanden()
        }

        // verborgen deelnemers van dit account (`users/<uid>.verborgen`), inclusief offline-herstel
        huidigUid()?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                val lokaalGezet = prefs?.getBoolean("$PREF_VERBORGEN.gezet.$uid", false) == true
                if (lokaalGezet) {
                    val lokaal = verborgen.toList()
                    db.collection("users").document(uid)
                        .set(mapOf("verborgen" to lokaal), SetOptions.merge())
                        .addOnSuccessListener { prefs.edit().putBoolean("$PREF_VERBORGEN.gezet.$uid", false).apply() }
                } else {
                    val lijst = (doc.get("verborgen") as? List<*>)?.mapNotNull { it as? String }
                    bewaarVerborgenLokaal(lijst?.take(20)?.toSet() ?: emptySet(), gezet = false)
                }
            }
        }

        luisteraars += db.collection("matchpreds").whereEqualTo("player", ik).addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            mpEigen = snap.documents.associate {
                it.id to (it.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: emptyMap<String, Any?>())
            }
            voegSamen()
        }
    }

    /** Begonnen wedstrijden van anderen (laatste 14 dagen, tot 2 min geleden); vernieuwt bij elke aftrap. */
    private fun syncBegonnen() {
        if (proef || !geladen) return
        val nu = System.currentTimeMillis()
        val grens = nu - MP_VERTRAGING_MS
        var laatste = 0L
        for (r in rondeNummers) {
            for (m in wedstrijden(r)) {
                val k = Tijd.slotMoment(m)
                if (k in (laatste + 1)..grens) laatste = k
            }
        }
        if (laatste == begonnenSleutel && begonnenLuisteraar != null) return
        begonnenSleutel = laatste
        val oud = begonnenLuisteraar
        val van = Timestamp(Date(nu - MP_DAGEN_MS))
        val tot = Timestamp(Date(grens))
        begonnenLuisteraar = firestoreDb().collection("matchpreds")
            .whereGreaterThanOrEqualTo("kickoff", van)
            .whereLessThanOrEqualTo("kickoff", tot)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                mpBegonnen = snap.documents.associate {
                    it.id to (it.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: emptyMap<String, Any?>())
                }
                voegSamen()
            }
        oud?.remove()
    }

    private fun voegSamen() {
        val uit = ruwPreds.toMutableMap()
        val mp = mpBegonnen + mpEigen
        for (d in mp.values) {
            val mid = d["matchId"] as? String ?: continue
            val p = d["player"] as? String ?: continue
            val r = (d["round"] as? Number)?.toInt() ?: continue
            val key = "${(d["rk"] as? String) ?: pad2(r)}_$p"
            val mpTs = (d["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
            val cur = uit[key] ?: Voorspelling()
            if (cur.scores[mid] != null && cur.bijgewerkt > 0 && mpTs > 0 && cur.bijgewerkt > mpTs) continue
            val s = d["score"] as? String ?: ""
            val scores = cur.scores.toMutableMap()
            if (s.isEmpty()) scores.remove(mid) else scores[mid] = s
            var heeftSc = cur.heeftSc
            val sc = cur.sc.toMutableMap()
            if (d.containsKey("scH") || d.containsKey("scA")) {
                heeftSc = true
                sc[mid] = Makers(h = d["scH"] as? String ?: "", a = d["scA"] as? String ?: "")
            }
            uit[key] = cur.copy(
                scores = scores,
                sc = sc,
                heeftSc = heeftSc,
                bijgewerkt = maxOf(cur.bijgewerkt, mpTs),
            )
        }
        voorspellingen = uit
    }

    private fun herbouwLiveStanden() {
        val uit = mutableMapOf<String, LiveStand>()
        for ((r, ronde) in rondes) {
            for (m in ronde.matches) {
                if (parseScore(m.result) != null || !Tijd.begonnen(m, tikMs)) continue
                if (handmatigLive) {
                    val l = handmatigRuw[Ronde.docId(r)]?.get(m.id) ?: continue
                    val score = l["score"] as? String ?: continue
                    if (parseScore(score) == null) continue
                    val at = (l["at"] as? Timestamp)?.toDate()?.time
                    if (at != null && at < Tijd.aftrap(m) - 60_000L) continue
                    uit[m.id] = LiveStand(
                        score = score,
                        status = "bezig",
                        sh = l["sh"] as? String ?: "",
                        sa = l["sa"] as? String ?: "",
                    )
                } else {
                    val f = liveFsRuw[m.id] ?: continue
                    val score = f["score"] as? String ?: continue
                    if (parseScore(score) == null) continue
                    val st = (f["st"] as? Number)?.toInt() ?: continue
                    if (st < 2) continue
                    val stage = (f["stage"] as? Number)?.toInt() ?: 0
                    val status = when {
                        st == 3 -> "klaar"
                        stage == 38 -> "rust"
                        else -> "bezig"
                    }
                    var minuut = ""
                    if (st == 2 && (stage == 12 || stage == 13)) {
                        val dd = (f["dd"] as? Number)?.toDouble()
                        if (dd != null) {
                            val sec = tikMs / 1000.0 - dd
                            val el = maxOf(0, (sec / 60.0).toInt()) + 1
                            val basis = if (stage == 13) 45 else 0
                            val cap = if (stage == 13) 90 else 45
                            val tot = basis + el
                            minuut = if (tot > cap) "$cap+'" else "$tot'"
                        }
                    }
                    val ev = (f["ev"] as? List<*>)?.mapNotNull { it as? Map<*, *> }.orEmpty()
                    val (sh, sa) = eersteMakers(ev, m)
                    uit[m.id] = LiveStand(score = score, minuut = minuut, status = status, sh = sh, sa = sa)
                }
            }
        }
        liveStanden = uit
    }

    private fun eersteMakers(ev: List<Map<*, *>>, m: Wedstrijd): Pair<String, String> {
        var h = ""
        var a = ""
        for (e in ev) {
            val k = e["k"] as? String ?: ""
            val s = e["s"] as? String ?: ""
            if (k != "goal" && k != "pen" && k != "eigen") continue
            val voor = if (k == "eigen") (if (s == "h") "a" else "h") else s
            if (voor == "h" && h.isNotEmpty()) continue
            if (voor == "a" && a.isNotEmpty()) continue
            val naam = if (k == "eigen") {
                EIGEN_DOELPUNT
            } else {
                volledigeNaam(e["p"] as? String ?: "", club = if (s == "a") m.away else m.home)
            }
            if (voor == "h") h = naam else if (voor == "a") a = naam
        }
        return h to a
    }

    internal fun volledigeNaam(n: String, club: String): String {
        val t = n.trim()
        val hit = FS_NAAM_RE.matchEntire(t) ?: return t
        val achter = norm(hit.groupValues[1])
        val ini = norm(hit.groupValues[2]).firstOrNull { it.isLetter() }?.toString().orEmpty()
        val spelersClub = selectie(club).flatMap { it.namen }
        val kandidaten = spelersClub.filter { x ->
            val w = norm(x)
            w.endsWith(" $achter") && (ini.isEmpty() || w.startsWith(ini))
        }
        return if (kandidaten.size == 1) kandidaten.first() else "${hit.groupValues[2]} ${hit.groupValues[1]}"
    }

    private fun verwerkFout(e: FirebaseFirestoreException) {
        laadFout = when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Geen toegang tot de database."
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> "Het dagelijkse maximum van de database is bereikt."
            else -> e.localizedMessage ?: "Gegevens ophalen lukte niet."
        }
    }

    companion object {
        private const val MP_DAGEN_MS = 14L * 86_400_000L
        private const val MP_VERTRAGING_MS = 2L * 60_000L
        private const val PREF_SNEL_INVULLEN = "poule.snelInvullen"
        private const val PREF_VERBORGEN = "poule.verborgen"
        private val FS_NAAM_RE = Regex("""^(.*\S)\s+((?:[A-Z][a-z]?\.-?)+)$""")

        fun sleutel(r: Int, p: String): String = "${pad2(r)}_$p"

        fun leesPreds(x: Map<String, Any?>?): Voorspelling {
            if (x == null) return Voorspelling()
            val scores = (x["scores"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val mk = k as? String ?: return@mapNotNull null
                val mv = v as? String ?: return@mapNotNull null
                mk to mv
            }.toMap()
            val scMap = x["sc"] as? Map<*, *>
            val sc = scMap.orEmpty().entries.mapNotNull { (k, v) ->
                val mk = k as? String ?: return@mapNotNull null
                val inner = v as? Map<*, *> ?: return@mapNotNull null
                mk to Makers(h = inner["h"] as? String ?: "", a = inner["a"] as? String ?: "")
            }.toMap()
            return Voorspelling(
                scores = scores,
                sc = sc,
                sh = x["sh"] as? String ?: "",
                sa = x["sa"] as? String ?: "",
                heeftSc = scMap != null,
                bijgewerkt = (x["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L,
                door = x["updatedBy"] as? String ?: "",
            )
        }

        fun leesSelectie(d: Map<String, Any?>): List<SelectieGroep> {
            val pos = d["pos"] as? Map<*, *>
            if (pos != null) {
                return listOf("K" to "Keepers", "V" to "Verdedigers", "M" to "Middenvelders", "A" to "Aanvallers")
                    .mapNotNull { (k, label) ->
                        val namen = (pos[k] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                            .sortedBy { achternaamSleutel(it) }
                        if (namen.isEmpty()) null else SelectieGroep(label, namen)
                    }
            }
            val los = (d["players"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                .sortedBy { achternaamSleutel(it) }
            return if (los.isEmpty()) emptyList() else listOf(SelectieGroep("Spelers", los))
        }

        /** Pure verschilberekening voor opslaan (`verschil` uit `PouleData.swift`). */
        fun berekenVerschil(
            huidig: Voorspelling,
            wedstrijden: List<Wedstrijd>,
            scores: Map<String, Pair<String, String>>,
            makers: Map<String, Makers>,
            nuMs: Long = System.currentTimeMillis(),
        ): VoorspellingVerschil {
            val nieuweScores = mutableMapOf<String, String?>()
            val sc = mutableMapOf<String, Makers>()
            val gewijzigd = mutableSetOf<String>()
            val afgehandeldScores = mutableMapOf<String, Pair<String, String>>()
            var half = 0

            for (m in wedstrijden) {
                if (Tijd.opSlot(m, nuMs)) continue
                val paar = scores[m.id] ?: continue
                val (h, a) = paar
                if (h.isEmpty() && a.isEmpty()) {
                    afgehandeldScores[m.id] = paar
                    if (huidig.scores.containsKey(m.id)) {
                        nieuweScores[m.id] = null
                        gewijzigd += m.id
                    }
                    continue
                }
                val hi = h.toIntOrNull()
                val ai = a.toIntOrNull()
                if (hi == null || ai == null) {
                    half++
                    continue
                }
                afgehandeldScores[m.id] = paar
                val s = "$hi-$ai"
                if (huidig.scores[m.id] != s) {
                    nieuweScores[m.id] = s
                    gewijzigd += m.id
                }
            }

            val wvs = wedstrijden.filter { it.isWvdD }
            for (m in wvs) {
                if (Tijd.opSlot(m, nuMs)) continue
                val k = makers[m.id] ?: continue
                val nv = Makers(h = k.h.trim(), a = k.a.trim())
                val ov = huidig.makers(m)
                if (nv.h != ov.h.trim() || nv.a != ov.a.trim()) {
                    sc[m.id] = nv
                    gewijzigd += m.id
                }
            }
            if (sc.isNotEmpty() && !huidig.heeftSc) {
                for (m in wvs) {
                    if (!sc.containsKey(m.id)) sc[m.id] = huidig.makers(m)
                }
            }

            return VoorspellingVerschil(
                nieuweScores = nieuweScores,
                sc = sc,
                gewijzigd = gewijzigd,
                half = half,
                afgehandeld = Concept(scores = afgehandeldScores, makers = makers),
            )
        }
    }
}
