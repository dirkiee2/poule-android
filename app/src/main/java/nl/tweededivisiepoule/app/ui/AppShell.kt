package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.ui.theme.LocalPouleKleuren
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand

enum class HoofdTab(
    val titel: String,
    val openIcoon: ImageVector,
    val actiefIcoon: ImageVector,
) {
    THUIS("Thuis", Icons.Outlined.Home, Icons.Rounded.Home),
    RONDE("Ronde", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    STAND("Stand", Icons.Outlined.Leaderboard, Icons.Rounded.Leaderboard),
    COMPETITIE("Competitie", Icons.Outlined.EmojiEvents, Icons.Rounded.EmojiEvents),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    themaStand: PouleThemaStand,
    onThemaStand: (PouleThemaStand) -> Unit,
    accent: PouleAccent,
    onAccent: (PouleAccent) -> Unit,
    kernGezond: Boolean,
    aantalSpelers: Int,
    initieelTab: HoofdTab = HoofdTab.THUIS,
) {
    var actiefTab by rememberSaveable { mutableStateOf(initieelTab) }
    var zoekOpen by rememberSaveable { mutableStateOf(false) }
    var zoekTekst by rememberSaveable { mutableStateOf("") }
    val scrollGedrag = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollGedrag.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                LargeTopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (actiefTab == HoofdTab.THUIS) "Tweede Divisie Poule" else actiefTab.titel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (actiefTab == HoofdTab.THUIS) {
                                Text(
                                    text = "Seizoen 2026/27 · Material You",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { zoekOpen = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Zoeken in de poule",
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    scrollBehavior = scrollGedrag,
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    HoofdTab.entries.forEach { tab ->
                        val gekozen = tab == actiefTab
                        NavigationBarItem(
                            selected = gekozen,
                            onClick = { actiefTab = tab },
                            icon = {
                                if (tab == HoofdTab.RONDE) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("9")
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (gekozen) tab.actiefIcoon else tab.openIcoon,
                                            contentDescription = tab.titel,
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (gekozen) tab.actiefIcoon else tab.openIcoon,
                                        contentDescription = tab.titel,
                                    )
                                }
                            },
                            label = { Text(tab.titel) },
                        )
                    }
                }
            },
        ) { binnenRuimte ->
            when (actiefTab) {
                HoofdTab.THUIS -> ThuisFundering(
                    binnenRuimte = binnenRuimte,
                    themaStand = themaStand,
                    onThemaStand = onThemaStand,
                    accent = accent,
                    onAccent = onAccent,
                    kernGezond = kernGezond,
                    aantalSpelers = aantalSpelers,
                )
                HoofdTab.RONDE -> FaseVolgtScherm(
                    binnenRuimte = binnenRuimte,
                    icoon = Icons.Rounded.CalendarMonth,
                    titel = "Voorspellingen invullen",
                    uitleg = "In fase 1 komen hier alle wedstrijden van de ronde: grote cijfervakjes die vanzelf opslaan, de eerste doelpuntenmakers bij de Wedstrijd van de Dag en na de aftrap de voorspellingen van iedereen.",
                )
                HoofdTab.STAND -> FaseVolgtScherm(
                    binnenRuimte = binnenRuimte,
                    icoon = Icons.Rounded.Leaderboard,
                    titel = "Klassement en statistieken",
                    uitleg = "In fase 1 zie je hier het volledige klassement (live en officieel), punten per ronde, terugkijken naar eerdere rondes en Wat als.",
                )
                HoofdTab.COMPETITIE -> FaseVolgtScherm(
                    binnenRuimte = binnenRuimte,
                    icoon = Icons.Rounded.EmojiEvents,
                    titel = "Tweede Divisie",
                    uitleg = "In fase 1 staan hier de stand van de Tweede Divisie (Totaal, Thuis en Uit met vormbolletjes), de topscorers en de extra voorspellingen.",
                )
            }
        }

        if (zoekOpen) {
            SearchBar(
                inputField = {
                    SearchBarDefaults.InputField(
                        query = zoekTekst,
                        onQueryChange = { zoekTekst = it },
                        onSearch = {},
                        expanded = true,
                        onExpandedChange = { open -> if (!open) zoekOpen = false },
                        placeholder = { Text("Zoek deelnemer, club of ronde") },
                        leadingIcon = {
                            IconButton(onClick = { zoekOpen = false }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Terug",
                                )
                            }
                        },
                        trailingIcon = {
                            if (zoekTekst.isNotEmpty()) {
                                IconButton(onClick = { zoekTekst = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Wissen",
                                    )
                                }
                            }
                        },
                    )
                },
                expanded = true,
                onExpandedChange = { open -> if (!open) zoekOpen = false },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Snel zoeken komt in fase 2",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Hier doorzoek je straks direct deelnemers (ook op bijnaam), clubs, voetballers en rondes — in echte Material 3-stijl.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThuisFundering(
    binnenRuimte: PaddingValues,
    themaStand: PouleThemaStand,
    onThemaStand: (PouleThemaStand) -> Unit,
    accent: PouleAccent,
    onAccent: (PouleAccent) -> Unit,
    kernGezond: Boolean,
    aantalSpelers: Int,
) {
    val semantisch = LocalPouleKleuren.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = binnenRuimte.calculateTopPadding() + 8.dp,
            bottom = binnenRuimte.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Tonale welkomstkaart (primaryContainer)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsSoccer,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hallo poule!",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "De basis van de Android-app staat klaar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            )
                        }
                    }

                    Text(
                        text = "Gebouwd in Google Material You: rustige tonale lagen, grote ronde kaarten en kleuren die op Android 12+ vanzelf meebewegen met je telefoon.",
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPil(
                            tekst = if (kernGezond) "Puntentelling actief" else "Puntentelling laden",
                            achtergrond = MaterialTheme.colorScheme.surface,
                            voorgrond = MaterialTheme.colorScheme.onSurface,
                            icoon = if (kernGezond) Icons.Rounded.Check else null,
                        )
                        StatusPil(
                            tekst = if (aantalSpelers > 0) "$aantalSpelers deelnemers" else "Proefstand",
                            achtergrond = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            voorgrond = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // 2. Voorbeeld van een wedstrijdekaart in Material You-tonale lagen
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Voorbeeld · Wedstrijd van de Dag",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        StatusPil(
                            tekst = "Live · 68'",
                            achtergrond = semantisch.liveContainer,
                            voorgrond = semantisch.liveOpContainer,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Thuisclub",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = "2 – 1",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        Text(
                            text = "Uitclub",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Jouw voorspelling: 2 – 1",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusPil(
                            tekst = "+12 pnt · Exact",
                            achtergrond = semantisch.exactGoudContainer,
                            voorgrond = semantisch.exactOpGoudContainer,
                        )
                    }
                }
            }
        }

        // 3. Thema en Material You-kleur proberen
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Kleur en thema",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Standaard op Telefoonkleuren, of kies één van de 7 poulekleuren",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PouleThemaStand.entries.forEachIndexed { index, stand ->
                            SegmentedButton(
                                selected = stand == themaStand,
                                onClick = { onThemaStand(stand) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = PouleThemaStand.entries.size,
                                ),
                                label = {
                                    Text(
                                        text = stand.naam,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(PouleAccent.entries, key = { it.id }) { keuze ->
                            val gekozen = keuze == accent
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(role = Role.RadioButton) { onAccent(keuze) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .semantics { contentDescription = "Kleur ${keuze.naam}" },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (keuze == PouleAccent.TELEFOON) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                keuze.voorbeeldKleur
                                            },
                                        )
                                        .then(
                                            if (gekozen) {
                                                Modifier.border(
                                                    BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface),
                                                    CircleShape,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (gekozen) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Gekozen",
                                            tint = if (keuze == PouleAccent.TELEFOON) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                androidx.compose.ui.graphics.Color.White // check-material: ignore=hardcoded-color
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else if (keuze == PouleAccent.TELEFOON) {
                                        Icon(
                                            imageVector = Icons.Rounded.Palette,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (keuze == PouleAccent.TELEFOON) "Telefoon" else keuze.naam,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (gekozen) FontWeight.Bold else FontWeight.Medium,
                                    color = if (gekozen) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPil(
    tekst: String,
    achtergrond: androidx.compose.ui.graphics.Color,
    voorgrond: androidx.compose.ui.graphics.Color,
    icoon: ImageVector? = null,
) {
    Surface(
        shape = CircleShape,
        color = achtergrond,
        contentColor = voorgrond,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icoon != null) {
                Icon(
                    imageVector = icoon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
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
private fun FaseVolgtScherm(
    binnenRuimte: PaddingValues,
    icoon: ImageVector,
    titel: String,
    uitleg: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = binnenRuimte.calculateTopPadding() + 24.dp,
                bottom = binnenRuimte.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icoon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Text(
                    text = titel,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = uitleg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPil(
                        tekst = "Fase 0 · Fundering",
                        achtergrond = MaterialTheme.colorScheme.primaryContainer,
                        voorgrond = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Volgende stap: gegevens uit Firebase",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
