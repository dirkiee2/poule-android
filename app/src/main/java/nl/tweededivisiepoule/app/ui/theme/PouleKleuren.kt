package nl.tweededivisiepoule.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot

/**
 * Accentkeuze van de speler.
 * Op Android 12+ staat de app standaard op [TELEFOON] (Material You Dynamic Color: kleurt mee met de achtergrond).
 * Daarnaast staan alle 7 accentkleuren uit de webapp/iPhone-app klaar als volledige Material You-paletten.
 */
enum class PouleAccent(
    val id: String,
    val naam: String,
    val bronArgb: Int,
) {
    TELEFOON("telefoon", "Telefoonkleuren", 0xFF0A66E0.toInt()),
    BLAUW("blauw", "Blauw", 0xFF0A66E0.toInt()),
    GROEN("groen", "Groen", 0xFF12804A.toInt()),
    TURQUOISE("turquoise", "Turquoise", 0xFF0B7F87.toInt()),
    PAARS("paars", "Paars", 0xFF6A45DB.toInt()),
    ROZE("roze", "Roze", 0xFFC42A78.toInt()),
    ROOD("rood", "Rood", 0xFFC8202F.toInt()),
    ORANJE("oranje", "Oranje", 0xFFC2500C.toInt());

    val voorbeeldKleur: Color
        get() = Color(bronArgb) // check-material: ignore=hardcoded-color

    companion object {
        fun voorId(id: String?): PouleAccent =
            entries.firstOrNull { it.id == id } ?: TELEFOON
    }
}

enum class PouleThemaStand(val id: String, val naam: String) {
    AUTOMATISCH("auto", "Automatisch"),
    LICHT("light", "Licht"),
    DONKER("dark", "Donker");

    companion object {
        fun voorId(id: String?): PouleThemaStand =
            entries.firstOrNull { it.id == id } ?: AUTOMATISCH
    }
}

/**
 * Vaste betekeniskleuren van de poule (puntenbolletjes, live-status, waarschuwingen).
 * Alle overige kleuren komen altijd uit `MaterialTheme.colorScheme`.
 */
@Immutable
data class PouleSemantischeKleuren(
    val goud: Color,
    val exactGoudContainer: Color,
    val exactOpGoudContainer: Color,
    val goedGroenContainer: Color,
    val goedOpGroenContainer: Color,
    val liveRood: Color,
    val liveContainer: Color,
    val liveOpContainer: Color,
    val waarschuwingContainer: Color,
    val waarschuwingOpContainer: Color,
)

// check-material: ignore-start=hardcoded-color
val LichtSemantisch = PouleSemantischeKleuren(
    goud = Color(0xFFE5B53A),
    exactGoudContainer = Color(0xFFFFE08A),
    exactOpGoudContainer = Color(0xFF3E2C00),
    goedGroenContainer = Color(0xFFC8F3D8),
    goedOpGroenContainer = Color(0xFF00391B),
    liveRood = Color(0xFFC8202F),
    liveContainer = Color(0xFFFFDAD6),
    liveOpContainer = Color(0xFF410002),
    waarschuwingContainer = Color(0xFFFFE2C4),
    waarschuwingOpContainer = Color(0xFF4A2500),
)

val DonkerSemantisch = PouleSemantischeKleuren(
    goud = Color(0xFFFFD54F),
    exactGoudContainer = Color(0xFF5A4300),
    exactOpGoudContainer = Color(0xFFFFDF8E),
    goedGroenContainer = Color(0xFF0A522B),
    goedOpGroenContainer = Color(0xFFA7F0C1),
    liveRood = Color(0xFFFF6B78),
    liveContainer = Color(0xFF690005),
    liveOpContainer = Color(0xFFFFDAD6),
    waarschuwingContainer = Color(0xFF673700),
    waarschuwingOpContainer = Color(0xFFFFDCBA),
)
// check-material: ignore-end

val LocalPouleKleuren = staticCompositionLocalOf { LichtSemantisch }

/**
 * Berekent een volledig Google Material You-kleurschema (inclusief alle tonale oppervlaktelagen)
 * vanuit één bronkleur met Google's HCT-algoritme (`SchemeTonalSpot`).
 */
fun maakMaterialYouSchema(bronArgb: Int, donker: Boolean): ColorScheme {
    val schema = SchemeTonalSpot(
        sourceColorHct = Hct.fromInt(bronArgb),
        isDark = donker,
        contrastLevel = 0.0,
    )
    val c = MaterialDynamicColors()
    fun kleur(argb: Int): Color = Color(argb) // check-material: ignore=hardcoded-color

    return ColorScheme(
        primary = kleur(c.primary().getArgb(schema)),
        onPrimary = kleur(c.onPrimary().getArgb(schema)),
        primaryContainer = kleur(c.primaryContainer().getArgb(schema)),
        onPrimaryContainer = kleur(c.onPrimaryContainer().getArgb(schema)),
        inversePrimary = kleur(c.inversePrimary().getArgb(schema)),
        secondary = kleur(c.secondary().getArgb(schema)),
        onSecondary = kleur(c.onSecondary().getArgb(schema)),
        secondaryContainer = kleur(c.secondaryContainer().getArgb(schema)),
        onSecondaryContainer = kleur(c.onSecondaryContainer().getArgb(schema)),
        tertiary = kleur(c.tertiary().getArgb(schema)),
        onTertiary = kleur(c.onTertiary().getArgb(schema)),
        tertiaryContainer = kleur(c.tertiaryContainer().getArgb(schema)),
        onTertiaryContainer = kleur(c.onTertiaryContainer().getArgb(schema)),
        background = kleur(c.background().getArgb(schema)),
        onBackground = kleur(c.onBackground().getArgb(schema)),
        surface = kleur(c.surface().getArgb(schema)),
        onSurface = kleur(c.onSurface().getArgb(schema)),
        surfaceVariant = kleur(c.surfaceVariant().getArgb(schema)),
        onSurfaceVariant = kleur(c.onSurfaceVariant().getArgb(schema)),
        surfaceTint = kleur(c.primary().getArgb(schema)),
        inverseSurface = kleur(c.inverseSurface().getArgb(schema)),
        inverseOnSurface = kleur(c.inverseOnSurface().getArgb(schema)),
        error = kleur(c.error().getArgb(schema)),
        onError = kleur(c.onError().getArgb(schema)),
        errorContainer = kleur(c.errorContainer().getArgb(schema)),
        onErrorContainer = kleur(c.onErrorContainer().getArgb(schema)),
        outline = kleur(c.outline().getArgb(schema)),
        outlineVariant = kleur(c.outlineVariant().getArgb(schema)),
        scrim = kleur(c.scrim().getArgb(schema)),
        surfaceBright = kleur(c.surfaceBright().getArgb(schema)),
        surfaceContainer = kleur(c.surfaceContainer().getArgb(schema)),
        surfaceContainerHigh = kleur(c.surfaceContainerHigh().getArgb(schema)),
        surfaceContainerHighest = kleur(c.surfaceContainerHighest().getArgb(schema)),
        surfaceContainerLow = kleur(c.surfaceContainerLow().getArgb(schema)),
        surfaceContainerLowest = kleur(c.surfaceContainerLowest().getArgb(schema)),
        surfaceDim = kleur(c.surfaceDim().getArgb(schema)),
        primaryFixed = kleur(c.primaryFixed().getArgb(schema)),
        primaryFixedDim = kleur(c.primaryFixedDim().getArgb(schema)),
        onPrimaryFixed = kleur(c.onPrimaryFixed().getArgb(schema)),
        onPrimaryFixedVariant = kleur(c.onPrimaryFixedVariant().getArgb(schema)),
        secondaryFixed = kleur(c.secondaryFixed().getArgb(schema)),
        secondaryFixedDim = kleur(c.secondaryFixedDim().getArgb(schema)),
        onSecondaryFixed = kleur(c.onSecondaryFixed().getArgb(schema)),
        onSecondaryFixedVariant = kleur(c.onSecondaryFixedVariant().getArgb(schema)),
        tertiaryFixed = kleur(c.tertiaryFixed().getArgb(schema)),
        tertiaryFixedDim = kleur(c.tertiaryFixedDim().getArgb(schema)),
        onTertiaryFixed = kleur(c.onTertiaryFixed().getArgb(schema)),
        onTertiaryFixedVariant = kleur(c.onTertiaryFixedVariant().getArgb(schema)),
    )
}

/**
 * Eigen kleur per deelnemer in grafieken: gelijk verdeeld over de kleurencirkel (HCT), met een toon die past
 * bij licht of donker. Geen vaste kleurcodes: de toon volgt het thema.
 */
@androidx.compose.runtime.Composable
fun spelerKleur(p: String, spelers: List<String>): Color {
    val i = spelers.indexOf(p).coerceAtLeast(0)
    val n = spelers.size.coerceAtLeast(1)
    val donker = androidx.compose.material3.MaterialTheme.colorScheme.surface.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val hue = (i * 360.0 / n + 250.0) % 360.0
    return Color(Hct.from(hue, 62.0, if (donker) 72.0 else 48.0).toInt())
}
