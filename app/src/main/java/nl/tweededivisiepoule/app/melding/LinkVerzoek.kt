package nl.tweededivisiepoule.app.melding

import android.net.Uri

/**
 * Wat een aangetikte melding, widget of link moet openen (`?tab=…&r=9&tb=9&vb=10&pz=half`), zoals
 * `LinkVerzoek` in de iPhone-app. De server zet de link in `data.url`, bijv. `./?tab=thuis&tb=9`.
 */
data class LinkVerzoek(
    /** `thuis`, `ronde`, `stand` of `competitie` (`invullen` wordt `ronde`). */
    val tab: String,
    val ronde: Int? = null,
    val terugblik: Int? = null,
    val voorbeschouwing: Int? = null,
    /** Seizoensprijzen: `half` of `eind`. */
    val prijzen: String? = null,
    /** Elke keer een nieuw verzoek, ook als dezelfde melding twee keer wordt aangetikt. */
    val nr: Long = System.nanoTime(),
) {
    companion object {
        private val TABS = setOf("thuis", "ronde", "stand", "competitie")
        private val BEKEND = setOf("tab", "r", "tb", "vb", "pz")

        /** Link uit een melding, bijv. `./?tab=thuis&tb=9`. */
        fun vanLink(link: String?): LinkVerzoek = vanParameters(parameters(link.orEmpty()), standaardTab = null)

        /** `poule://ronde?r=9` (widgets, live-melding) of een webadres met poule-parameters. */
        fun vanUri(uri: Uri?): LinkVerzoek? {
            uri ?: return null
            val schema = uri.scheme?.lowercase() ?: return null
            val p = parameters(uri.toString())
            return when (schema) {
                "poule" -> vanParameters(p, uri.host?.lowercase()?.takeIf { it.isNotEmpty() })
                "https", "http" -> if (p.keys.any { it in BEKEND }) vanParameters(p, null) else null
                else -> null
            }
        }

        private fun parameters(link: String): Map<String, String> {
            val q = link.substringAfter('?', "").substringBefore('#')
            if (q.isEmpty()) return emptyMap()
            return q.split('&').mapNotNull { deel ->
                val k = deel.substringBefore('=').trim()
                if (k.isEmpty()) null else k to Uri.decode(deel.substringAfter('=', ""))
            }.toMap()
        }

        private fun vanParameters(p: Map<String, String>, standaardTab: String?): LinkVerzoek {
            val r = p["r"]?.toIntOrNull()
            val tekst = (p["tab"] ?: standaardTab)?.lowercase()
            val tab = when {
                tekst == "invullen" -> "ronde"
                tekst != null -> if (tekst in TABS) tekst else "thuis"
                r != null -> "ronde"
                else -> "thuis"
            }
            return LinkVerzoek(
                tab = tab,
                ronde = r,
                terugblik = p["tb"]?.toIntOrNull(),
                voorbeschouwing = p["vb"]?.toIntOrNull(),
                prijzen = p["pz"]?.takeIf { it == "half" || it == "eind" },
            )
        }
    }
}
