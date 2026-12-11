package nl.tweededivisiepoule.app.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Alle tijden in de poule zijn Nederlandse tijd (`Europe/Amsterdam`), ook als de telefoon
 * in een andere tijdzone staat. Zelfde regels als `Tijd.swift` en `amsTime`/`kickoff`/`isLocked`
 * in de webapp.
 */
object Tijd {
    val zone: ZoneId = ZoneId.of("Europe/Amsterdam")
    const val STANDAARD_AFTRAP = "14:30"
    private val nlLocale = Locale.forLanguageTag("nl-NL")
    private val kortFormatter = DateTimeFormatter.ofPattern("EEE d MMM", nlLocale)
    private val langFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", nlLocale)
    private val dagFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val klokFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    /** "2026-12-06" + "14:30" -> epoch ms (Nederlandse tijd). */
    fun ams(datum: String, tijd: String): Long? = runCatching {
        val d = LocalDate.parse(datum.trim())
        val t = LocalTime.parse(tijd.trim().ifEmpty { STANDAARD_AFTRAP })
        ZonedDateTime.of(d, t, zone).toInstant().toEpochMilli()
    }.getOrNull()

    fun aftrap(m: Wedstrijd): Long =
        ams(m.date, m.time.ifEmpty { STANDAARD_AFTRAP }) ?: Long.MAX_VALUE

    /** Uitgesteld of gestaakt en nog niet (opnieuw) gespeeld. */
    fun uitgesteld(m: Wedstrijd): Boolean =
        m.status.isNotEmpty() && parseScore(m.result) == null

    /** Uitgesteld, maar nog zonder nieuwe datum. */
    fun geenNieuweDatum(m: Wedstrijd): Boolean =
        uitgesteld(m) &&
            m.origDate.isNotEmpty() &&
            m.date == m.origDate &&
            m.time.ifEmpty { STANDAARD_AFTRAP } == m.origTime.ifEmpty { STANDAARD_AFTRAP }

    /** Op slot: voorspelling mag niet meer worden aangepast. */
    fun opSlot(m: Wedstrijd, nuMs: Long = System.currentTimeMillis()): Boolean {
        if (geenNieuweDatum(m)) return false
        return nuMs >= aftrap(m) || (m.status == "gestaakt" && m.lockAt != null && nuMs >= m.lockAt)
    }

    /** Echt begonnen (voor live standen). */
    fun begonnen(m: Wedstrijd, nuMs: Long = System.currentTimeMillis()): Boolean =
        nuMs >= aftrap(m) && !geenNieuweDatum(m)

    /** Moment waarop de databaseregels de wedstrijd op slot zetten (`matchLockMs`). */
    fun slotMoment(m: Wedstrijd): Long =
        if (m.status == "gestaakt" && m.lockAt != null) m.lockAt else aftrap(m)

    /** Kalenderdag in Nederland ("2026-12-06"). */
    fun dag(ms: Long): String {
        if (ms == Long.MAX_VALUE) return ""
        return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().format(dagFormatter)
    }

    /** Kloktijd in Nederland ("14:30"). */
    fun klok(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().format(klokFormatter)

    fun datumKort(datum: String): String = runCatching {
        LocalDate.parse(datum).format(kortFormatter)
    }.getOrDefault(datum)

    fun datumLang(datum: String): String = runCatching {
        val s = LocalDate.parse(datum).format(langFormatter)
        s.replaceFirstChar { it.titlecase(nlLocale) }
    }.getOrDefault(datum)

    /** "nog 2 dagen", "nog 3 uur 10 min", zoals `untilText` in de webapp. */
    fun nogTekst(verschilMs: Long): String {
        val min = maxOf(1L, verschilMs / 60_000L)
        val uur = min / 60L
        val dag = uur / 24L
        return when {
            dag >= 2 -> "nog $dag dagen"
            dag == 1L -> if (uur - 24 > 0) "nog 1 dag ${uur - 24} uur" else "nog 1 dag"
            uur >= 1 -> if (min % 60 > 0) "nog $uur uur ${min % 60} min" else "nog $uur uur"
            else -> "nog $min min"
        }
    }

    fun groet(nuMs: Long = System.currentTimeMillis()): String {
        val uur = Instant.ofEpochMilli(nuMs).atZone(zone).hour
        return when {
            uur < 6 -> "Goedenacht"
            uur < 12 -> "Goedemorgen"
            uur < 18 -> "Goedemiddag"
            else -> "Goedenavond"
        }
    }
}
