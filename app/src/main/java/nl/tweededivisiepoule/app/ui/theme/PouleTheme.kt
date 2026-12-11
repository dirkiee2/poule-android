package nl.tweededivisiepoule.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Het centrale Material You / Material 3-thema van de Tweede Divisie Poule.
 *
 * - Bij [PouleAccent.TELEFOON] op Android 12+ gebruikt de app Google Dynamic Color (kleuren van de achtergrond).
 * - Bij één van de 7 poule-accentkleuren (of op Android 10–11) berekent de app een volledig Material You-palet.
 */
@Composable
fun PouleTheme(
    themaStand: PouleThemaStand = PouleThemaStand.AUTOMATISCH,
    accent: PouleAccent = PouleAccent.TELEFOON,
    forceerDynamicUit: Boolean = false,
    content: @Composable () -> Unit,
) {
    val donker = when (themaStand) {
        PouleThemaStand.AUTOMATISCH -> isSystemInDarkTheme()
        PouleThemaStand.LICHT -> false
        PouleThemaStand.DONKER -> true
    }

    val context = LocalContext.current
    val gebruikDynamic = !forceerDynamicUit &&
        accent == PouleAccent.TELEFOON &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = if (gebruikDynamic) {
        if (donker) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        remember(accent, donker) {
            maakMaterialYouSchema(accent.bronArgb, donker)
        }
    }

    val semantisch = if (donker) DonkerSemantisch else LichtSemantisch

    CompositionLocalProvider(LocalPouleKleuren provides semantisch) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = PouleVormen,
            typography = PouleTypografie,
            content = content,
        )
    }
}
