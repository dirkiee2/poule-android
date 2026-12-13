package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren

/** Kaart met tonaal oppervlak (Material You) en optionele titel. */
@Composable
fun Kaart(
    modifier: Modifier = Modifier,
    titel: String? = null,
    onderTitel: String? = null,
    rechtsBoven: (@Composable RowScope.() -> Unit)? = null,
    inhoud: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (titel != null || rechtsBoven != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (titel != null) Text(titel, style = MaterialTheme.typography.titleMedium)
                        if (onderTitel != null) {
                            Text(
                                onderTitel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    rechtsBoven?.invoke(this)
                }
            }
            inhoud()
        }
    }
}

/** Klein label boven een kop ("Stand · 3e plaats"). */
@Composable
fun Bovenkop(tekst: String) {
    Text(
        text = tekst,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** Tegel met een groot getal en een korte omschrijving eronder. */
@Composable
fun Tegel(waarde: String, onder: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.heightIn(min = 68.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                waarde,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                onder,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** Gewonnen / gelijk / verloren als gekleurd blokje (W, G, V). */
@Composable
fun UitkomstLetter(voor: Int, tegen: Int, modifier: Modifier = Modifier, groot: Boolean = false) {
    val sem = LocalPouleKleuren.current
    val (letter, bg, fg) = when {
        voor > tegen -> Triple("W", sem.goedGroenContainer, sem.goedOpGroenContainer)
        voor < tegen -> Triple("V", sem.liveContainer, sem.liveOpContainer)
        else -> Triple("G", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Box(
        modifier = modifier
            .then(if (groot) Modifier.heightIn(min = 40.dp) else Modifier.size(22.dp))
            .clip(RoundedCornerShape(if (groot) 10.dp else 6.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter,
            style = if (groot) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
    }
}

/** Geel of rood kaartje. */
@Composable
fun KaartjeVorm(rood: Boolean, klein: Boolean = false) {
    val sem = LocalPouleKleuren.current
    Box(
        modifier = Modifier
            .size(width = if (klein) 8.dp else 10.dp, height = if (klein) 11.dp else 14.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (rood) sem.liveRood else sem.goud),
    )
}

/** Rij die je kunt aantikken, met een pijltje rechts. */
@Composable
fun TikRij(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pijl: Boolean = true,
    inhoud: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        inhoud()
        if (pijl) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Clubnaam met letterrondje; tikken opent de clubpagina. */
@Composable
fun ClubKnop(
    club: String,
    modifier: Modifier = Modifier,
    grootte: Dp = 22.dp,
    vet: Boolean = false,
    knop: Boolean = true,
) {
    val nav = LocalNavigatie.current
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .then(if (knop) Modifier.clickable(role = Role.Button) { nav.open(Pagina.Club(club)) } else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ClubEmbleem(club = club, grootte = grootte)
        Text(
            club,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (vet) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Grijze uitlegregel. */
@Composable
fun Uitleg(tekst: String, modifier: Modifier = Modifier) {
    Text(
        tekst,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Klein chipje met tekst (minuten, doelpunten…). */
@Composable
fun MiniChip(
    modifier: Modifier = Modifier,
    achtergrond: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    voorgrond: Color = MaterialTheme.colorScheme.onSurface,
    inhoud: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = achtergrond,
        contentColor = voorgrond,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelMedium,
            ) {
                inhoud()
            }
        }
    }
}

@Composable
fun Tussenruimte(breed: Dp) = Spacer(Modifier.width(breed))
