package nl.tweededivisiepoule.app.kern

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Gegevens die niet in de openbare repository mogen staan (spelersnamen, webadres van Firebase,
 * Google Web Client ID). Bij een echte bouw zet `scripts/instellen.py` het bestand
 * `assets/poule_instellingen.json` klaar. Zonder dat bestand (zoals in proef- en testbouwen)
 * geeft deze klasse lege standaardwaarden terug.
 */
@Serializable
data class PouleInstellingen(
    val spelers: List<String> = emptyList(),
    val webadres: String = "",
    val webClientId: String = "",
) {
    val isIngesteld: Boolean
        get() = spelers.isNotEmpty() && webadres.isNotBlank()

    fun paginaUrl(pagina: String): String? =
        if (webadres.isBlank()) null else "${webadres.trimEnd('/')}/$pagina.html"

    fun googleClientId(context: Context): String {
        if (webClientId.isNotBlank()) return webClientId
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (resId != 0) context.getString(resId) else ""
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun laad(context: Context): PouleInstellingen = runCatching {
            context.assets.open("poule_instellingen.json").bufferedReader().use {
                json.decodeFromString<PouleInstellingen>(it.readText())
            }
        }.getOrDefault(PouleInstellingen())

        fun heeftFirebase(context: Context): Boolean {
            val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
            return resId != 0 && context.getString(resId).isNotBlank()
        }
    }
}
