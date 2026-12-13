package nl.tweededivisiepoule.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.ByteArrayOutputStream
import nl.tweededivisiepoule.app.kern.PouleKern
import nl.tweededivisiepoule.app.model.LiveStand
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

@Composable
fun StatusPil(
    tekst: String,
    achtergrond: Color,
    voorgrond: Color,
    modifier: Modifier = Modifier,
    icoon: ImageVector? = null,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = achtergrond,
        contentColor = voorgrond,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icoon != null) {
                Icon(
                    imageVector = icoon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = tekst,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun PuntenPil(
    uitkomst: PouleKern.Uitkomst,
    modifier: Modifier = Modifier,
    toonPlus: Boolean = true,
) {
    val sem = LocalPouleKleuren.current
    val (bg, fg) = when (uitkomst.niveau) {
        PouleKern.Uitkomst.Niveau.EXACT -> sem.exactGoudContainer to sem.exactOpGoudContainer
        PouleKern.Uitkomst.Niveau.GOED -> sem.goedGroenContainer to sem.goedOpGroenContainer
        PouleKern.Uitkomst.Niveau.IETS -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        PouleKern.Uitkomst.Niveau.NIETS -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val tekst = if (toonPlus && uitkomst.pts > 0) "+${uitkomst.pts}" else "${uitkomst.pts}"
    StatusPil(
        tekst = "$tekst pnt",
        achtergrond = bg,
        voorgrond = fg,
        modifier = modifier,
    )
}

@Composable
fun LivePil(
    live: LiveStand,
    modifier: Modifier = Modifier,
) {
    val sem = LocalPouleKleuren.current
    val label = when {
        live.status == "rust" -> "Rust"
        live.status == "klaar" -> "Afgelopen"
        live.minuut.isNotBlank() -> "Live · ${live.minuut}"
        else -> "Live"
    }
    val pulse = rememberInfiniteTransition(label = "liveStip")
    val stipAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "liveAlpha",
    )

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = sem.liveContainer,
        contentColor = sem.liveOpContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (live.status != "klaar") {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(stipAlpha)
                        .clip(CircleShape)
                        .background(sem.liveRood),
                )
            }
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun SpelerAvatar(
    naam: String,
    fotoDataUri: String = "",
    grootte: Dp = 36.dp,
    isIk: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(fotoDataUri) { decodeerFotoBitmap(fotoDataUri) }
    val bg = if (isIk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (isIk) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer

    Box(
        modifier = modifier
            .size(grootte)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Profielfoto van $naam",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(grootte),
            )
        } else {
            Text(
                text = naam.trim().firstOrNull()?.uppercase() ?: "?",
                style = if (grootte >= 44.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
        }
    }
}

/** Clublogo van de website ([ClubLogos]); zolang dat er niet is (of ontbreekt) de beginletters. */
@Composable
fun ClubEmbleem(
    club: String,
    grootte: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val letters = remember(club) { clubBeginletters(club) }
    val logo by produceState(ClubLogos.uitGeheugen(club), club) {
        if (value == null) value = ClubLogos.laad(club)
    }
    val bmp = logo
    if (bmp != null) {
        Image(
            bitmap = remember(bmp) { bmp.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(grootte),
        )
        return
    }
    Box(
        modifier = modifier
            .size(grootte)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letters,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Clubnaam met logo ervoor (thuis) of erachter (uit, rechts uitgelijnd), zoals de webapp bij een
 * wedstrijd. Geef de breedte mee via [modifier], bijv. `Modifier.weight(1f)`.
 */
@Composable
fun ClubMetLogo(
    club: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    uit: Boolean = false,
    maxLines: Int = 2,
    grootte: Dp = 22.dp,
    /** Logo boven de naam (smalle plekken, zoals de invulvakjes), anders ernaast. */
    gestapeld: Boolean = false,
) {
    if (gestapeld) {
        Column(
            modifier = modifier,
            horizontalAlignment = if (uit) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ClubEmbleem(club = club, grootte = grootte)
            Text(
                text = club,
                style = style,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (uit) TextAlign.End else TextAlign.Start,
            )
        }
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (uit) Alignment.End else Alignment.Start),
    ) {
        if (!uit) ClubEmbleem(club = club, grootte = grootte)
        Text(
            text = club,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (uit) TextAlign.End else TextAlign.Start,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (uit) ClubEmbleem(club = club, grootte = grootte)
    }
}

fun clubBeginletters(club: String): String {
    val woorden = club.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    val negeer = setOf("vv", "sv", "fc", "sc", "rksv", "afc", "hvv", "de", "het", "van")
    val kern = woorden.filter { it.lowercase() !in negeer }.ifEmpty { woorden }
    return when {
        kern.isEmpty() -> "?"
        kern.size == 1 -> kern[0].take(2).uppercase()
        else -> "${kern[0].first().uppercase()}${kern[1].first().uppercase()}"
    }
}

@Composable
fun VormBolletjes(
    vorm: List<Char>,
    modifier: Modifier = Modifier,
) {
    val laatste5 = vorm.takeLast(5)
    if (laatste5.isEmpty()) return
    val sem = LocalPouleKleuren.current
    val omschrijving = laatste5.joinToString(", ") {
        when (it) {
            'W' -> "gewonnen"
            'G' -> "gelijk"
            else -> "verloren"
        }
    }
    Row(
        modifier = modifier.semantics { contentDescription = "Vorm: $omschrijving" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        laatste5.forEach { ch ->
            val kleur = when (ch) {
                'W' -> sem.goedGroenContainer
                'V' -> sem.liveContainer
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
            }
            val tekstKleur = when (ch) {
                'W' -> sem.goedOpGroenContainer
                'V' -> sem.liveOpContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(kleur),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tekstKleur,
                )
            }
        }
    }
}

fun decodeerFotoBitmap(dataUri: String): Bitmap? {
    if (dataUri.isBlank()) return null
    val comma = dataUri.indexOf(',')
    val b64 = if (comma >= 0) dataUri.substring(comma + 1) else dataUri
    return runCatching {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

data class VerwerkteProfielFoto(
    val kleinDataUri: String,
    val grootDataUri: String,
    val sleutel: String,
)

/** Controlesleutel voor de grote profielfoto (`fotos/<naam>.k`), gelijk aan `fotoKey` in webapp en iPhone-app. */
fun fotoSleutel(kleinDataUri: String): String = "${kleinDataUri.length}:${kleinDataUri.takeLast(24)}"

/**
 * Verkleint een gekozen profielfoto vierkant naar 240x240 (<= 17.500 tekens, voor `profiles/<naam>.foto`)
 * en 720x720 (<= 148.000 tekens, voor `fotos/<naam>`), met EXIF-rotatie zodat portretfoto's rechtop staan.
 */
fun verwerkProfielFoto(context: Context, uri: Uri): VerwerkteProfielFoto? = runCatching {
    val orientatie = runCatching {
        context.contentResolver.openInputStream(uri)?.use {
            android.media.ExifInterface(it).getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL,
            )
        }
    }.getOrDefault(android.media.ExifInterface.ORIENTATION_NORMAL) ?: android.media.ExifInterface.ORIENTATION_NORMAL

    val ruw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
    val rechtop = draaiOpExif(ruw, orientatie)
    val zijde = minOf(rechtop.width, rechtop.height)
    val x0 = (rechtop.width - zijde) / 2
    val y0 = (rechtop.height - zijde) / 2
    val vierkant = Bitmap.createBitmap(rechtop, x0, y0, zijde, zijde)

    fun schaalEnCodeer(px: Int, maxTekens: Int): String {
        val geschaald = Bitmap.createScaledBitmap(vierkant, px, px, true)
        var kwaliteit = 82
        while (kwaliteit >= 30) {
            val out = ByteArrayOutputStream()
            geschaald.compress(Bitmap.CompressFormat.JPEG, kwaliteit, out)
            val uriTekst = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (uriTekst.length <= maxTekens) return uriTekst
            kwaliteit -= 10
        }
        return ""
    }

    val klein = schaalEnCodeer(240, 17_500)
    if (klein.isEmpty()) return null
    val groot = schaalEnCodeer(720, 148_000)
    VerwerkteProfielFoto(kleinDataUri = klein, grootDataUri = groot, sleutel = fotoSleutel(klein))
}.getOrNull()

private fun draaiOpExif(bmp: Bitmap, orientatie: Int): Bitmap {
    val m = android.graphics.Matrix()
    when (orientatie) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
            m.postRotate(90f)
            m.postScale(-1f, 1f)
        }
        android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
            m.postRotate(270f)
            m.postScale(-1f, 1f)
        }
        else -> return bmp
    }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}
