package nl.tweededivisiepoule.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.model.Tijd
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand

enum class HoofdTab(
    val id: String,
    val titel: String,
    val openIcoon: ImageVector,
    val actiefIcoon: ImageVector,
) {
    THUIS("thuis", "Thuis", Icons.Outlined.Home, Icons.Rounded.Home),
    RONDE("ronde", "Ronde", Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    STAND("stand", "Stand", Icons.Outlined.Leaderboard, Icons.Rounded.Leaderboard),
    COMPETITIE("competitie", "Competitie", Icons.Outlined.EmojiEvents, Icons.Rounded.EmojiEvents);

    companion object {
        fun voorId(id: String?): HoofdTab = entries.firstOrNull { it.id == id } ?: THUIS
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    state: PouleState,
    instellingen: PouleInstellingen,
    themaStand: PouleThemaStand,
    onThemaStand: (PouleThemaStand) -> Unit,
    accent: PouleAccent,
    onAccent: (PouleAccent) -> Unit,
    startTab: HoofdTab,
    onStartTab: (HoofdTab) -> Unit,
    claudeMagNaam: Boolean,
    onClaudeMagNaam: (Boolean) -> Unit,
    onUitloggen: () -> Unit,
    initieelTab: HoofdTab = startTab,
    initieelInstellingenOpen: Boolean = false,
) {
    var actiefTab by rememberSaveable { mutableStateOf(initieelTab) }
    var gekozenRonde by rememberSaveable(state.geladen) { mutableIntStateOf(state.startRonde()) }
    var instellingenOpen by rememberSaveable { mutableStateOf(initieelInstellingenOpen) }
    var zoekOpen by rememberSaveable { mutableStateOf(false) }
    var zoekTekst by rememberSaveable { mutableStateOf("") }

    if (instellingenOpen) {
        InstellingenScherm(
            state = state,
            instellingen = instellingen,
            themaStand = themaStand,
            onThemaStand = onThemaStand,
            accent = accent,
            onAccent = onAccent,
            startTab = startTab,
            onStartTab = onStartTab,
            claudeMagNaam = claudeMagNaam,
            onClaudeMagNaam = onClaudeMagNaam,
            onUitloggen = {
                instellingenOpen = false
                onUitloggen()
            },
            onTerug = { instellingenOpen = false },
        )
        return
    }

    val openBadge = state.openTeVullenAantal()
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
                                text = if (actiefTab == HoofdTab.THUIS) {
                                    "${Tijd.groet(state.tikMs)}, ${state.naam(state.ik)}"
                                } else {
                                    actiefTab.titel
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (actiefTab == HoofdTab.THUIS) {
                                Text(
                                    text = "Tweede Divisie Poule · ${state.seizoenJaren ?: "2026/27"}",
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
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(CircleShape)
                                .clickable { instellingenOpen = true }
                                .semantics { contentDescription = "Instellingen openen" },
                        ) {
                            SpelerAvatar(
                                naam = state.naam(state.ik),
                                fotoDataUri = state.mijnProfiel.foto,
                                grootte = 36.dp,
                                isIk = true,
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
                                if (tab == HoofdTab.RONDE && openBadge > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge {
                                                Text("$openBadge")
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
                HoofdTab.THUIS -> ThuisScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
                    onOpenRonde = { r ->
                        gekozenRonde = r
                        actiefTab = HoofdTab.RONDE
                    },
                    onOpenStand = { actiefTab = HoofdTab.STAND },
                    onStopProef = if (state.proef) onUitloggen else null,
                )
                HoofdTab.RONDE -> RondeScherm(
                    state = state,
                    ronde = gekozenRonde,
                    onKiesRonde = { gekozenRonde = it },
                    binnenRuimte = binnenRuimte,
                )
                HoofdTab.STAND -> StandScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
                )
                HoofdTab.COMPETITIE -> CompetitieScherm(
                    state = state,
                    binnenRuimte = binnenRuimte,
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
                        text = "Uitgebreid zoeken komt in fase 2",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Hier doorzoek je straks direct deelnemers (ook op bijnaam), clubs, voetballers en wedstrijden per ronde.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
