package nl.tweededivisiepoule.app.kern

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Gegevens die niet in de openbare repository mogen staan (spelersnamen, webadres van Firebase).
 * Bij een echte bouw zet `scripts/instellen.py` het bestand `assets/poule_instellingen.json` klaar.
 * Zonder dat bestand (zoals in proef- en testbouwen) geeft deze klasse lege standaardwaarden terug.
 */
@Serializable
data class PouleInstellingen(
    val spelers: List<String> = emptyList(),
    val webadres: String = "",
) {
    val isIngesteld: Boolean
        get() = spelers.isNotEmpty() && webadres.isNotBlank()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun laad(context: Context): PouleInstellingen = runCatching {
            context.assets.open("poule_instellingen.json").bufferedReader().use {
                json.decodeFromString<PouleInstellingen>(it.readText())
            }
        }.getOrDefault(PouleInstellingen())
    }
}
