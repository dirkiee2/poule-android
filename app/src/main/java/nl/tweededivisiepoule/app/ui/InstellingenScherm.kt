package nl.tweededivisiepoule.app.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.melding.Meldingen
import nl.tweededivisiepoule.app.melding.Registratie
import nl.tweededivisiepoule.app.model.MeldingVoorkeuren
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstellingenScherm(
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
    onTerug: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiel = state.mijnProfiel

    var bijnaam by rememberSaveable(profiel.nick) { mutableStateOf(profiel.nick) }
    var statusBericht by remember { mutableStateOf<String?>(null) }
    var toonClubSheet by remember { mutableStateOf(false) }

    val fotoKiezer = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val verwerkt = withContext(Dispatchers.Default) { verwerkProfielFoto(context, uri) }
                if (verwerkt != null && verwerkt.kleinDataUri.isNotEmpty()) {
                    runCatching {
                        state.slaProfielfotoOp(verwerkt.kleinDataUri, verwerkt.grootDataUri, verwerkt.sleutel)
                    }.onSuccess {
                        statusBericht = "Profielfoto opgeslagen."
                    }.onFailure {
                        statusBericht = "Profielfoto opslaan lukte niet."
                    }
                } else {
                    statusBericht = "Deze afbeelding kon niet worden gelezen."
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = { Text("Instellingen") },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Terug")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = pad.calculateTopPadding() + 8.dp,
                bottom = pad.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            statusBericht?.let { bericht ->
                item(key = "status") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = bericht,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        )
                    }
                }
            }

            // 1. Profiel
            item(key = "profiel") {
                InstellingenKaart(titel = "Profiel") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SpelerAvatar(
                            naam = state.naam(state.ik),
                            fotoDataUri = profiel.foto,
                            grootte = 56.dp,
                            isIk = true,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(state.ik, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        fotoKiezer.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Foto")
                                }
                                if (profiel.foto.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                runCatching { state.verwijderProfielfoto() }
                                                statusBericht = "Profielfoto verwijderd."
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Weg")
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = bijnaam,
                            onValueChange = { bijnaam = it.take(24) },
                            label = { Text("Bijnaam (optioneel)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching { state.slaProfielVeldenOp(mapOf("nick" to bijnaam.trim())) }
                                        .onSuccess { statusBericht = "Bijnaam opgeslagen." }
                                        .onFailure { statusBericht = "Bijnaam opslaan lukte niet." }
                                }
                            },
                            enabled = bijnaam.trim() != profiel.nick.trim(),
                        ) {
                            Text("Bewaar")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toonClubSheet = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Lievelingsclub", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(profiel.fav.ifBlank { "Geen gekozen" }, style = MaterialTheme.typography.bodyLarge)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 2. Uiterlijk (Material You)
            item(key = "uiterlijk") {
                InstellingenKaart(titel = "Uiterlijk (Material You)") {
                    Text(
                        text = "Thema",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PouleThemaStand.entries.forEachIndexed { idx, stand ->
                            SegmentedButton(
                                selected = themaStand == stand,
                                onClick = {
                                    onThemaStand(stand)
                                    scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("theme" to stand.id)) } }
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, PouleThemaStand.entries.size),
                                label = { Text(stand.naam, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }

                    Text(
                        text = "Kleur · standaard op Telefoonkleuren, of kies één van de 7 poulekleuren",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(PouleAccent.entries, key = { it.id }) { keuze ->
                            val gekozen = keuze == accent
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(role = Role.RadioButton) {
                                        onAccent(keuze)
                                        scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("accent" to keuze.id)) } }
                                    }
                                    .padding(4.dp)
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
                                                Color.White // check-material: ignore=hardcoded-color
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
                                    color = if (gekozen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Voorkeuren
            item(key = "voorkeuren") {
                InstellingenKaart(titel = "Voorkeuren") {
                    Text(
                        text = "Starttabblad",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        HoofdTab.entries.forEachIndexed { idx, tab ->
                            SegmentedButton(
                                selected = startTab == tab,
                                onClick = {
                                    onStartTab(tab)
                                    scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("startTab" to tab.id)) } }
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, HoofdTab.entries.size),
                                icon = {},
                                label = {
                                    Text(
                                        text = tab.titel,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }

                    SchakelRij(
                        titel = "Snel invullen",
                        uitleg = "Springt na één cijfer vanzelf naar het volgende vakje",
                        aan = state.snelInvullen,
                        onWijzig = { state.zetSnelInvullen(it) },
                    )
                }
            }

            // 4. Meldingen (`profiles/<naam>.notif`)
            item(key = "meldingen") {
                val n = profiel.notif
                fun updateNotif(nieuw: MeldingVoorkeuren) {
                    scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("notif" to nieuw.alsMap())) } }
                }
                InstellingenKaart(titel = "Meldingen") {
                    MeldingenStatus(proef = state.proef, speler = state.ik)
                    SchakelRij("Herinneringen vóór de aftrap", null, n.herinnering) { updateNotif(n.copy(herinnering = it)) }
                    SchakelRij("Live doelpunten · Wedstrijd van de Dag", null, n.doelpuntenWvdd) { updateNotif(n.copy(doelpuntenWvdd = it)) }
                    SchakelRij("Live doelpunten · Alle wedstrijden", null, n.doelpunten) { updateNotif(n.copy(doelpunten = it)) }
                    SchakelRij("Ronde is klaar (met jouw punten)", null, n.rondeKlaar) { updateNotif(n.copy(rondeKlaar = it)) }
                    SchakelRij("Terugblik en voorbeschouwing", null, n.terugblik) { updateNotif(n.copy(terugblik = it, voorbeschouwing = it)) }
                    SchakelRij("Seizoensprijzen", null, n.prijzen) { updateNotif(n.copy(prijzen = it)) }
                }
            }

            // 5. Privacy
            item(key = "privacy") {
                InstellingenKaart(titel = "Privacy") {
                    SchakelRij(
                        titel = "Claude mag mijn naam gebruiken",
                        uitleg = "Staat dit uit, dan krijg je een schuilnaam in alle teksten die naar Claude gaan.",
                        aan = claudeMagNaam,
                        onWijzig = onClaudeMagNaam,
                    )
                    val links = listOf(
                        "Privacybeleid" to instellingen.paginaUrl("privacy"),
                        "Spelregels en voorwaarden" to instellingen.paginaUrl("voorwaarden"),
                        "Contact" to instellingen.paginaUrl("contact"),
                    ).filter { it.second != null }

                    if (links.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        links.forEach { (label, url) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // 6. Account
            item(key = "account") {
                InstellingenKaart(titel = "Account") {
                    if (state.email.isNotBlank()) {
                        Text(
                            text = "Ingelogd als ${state.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onUitloggen,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.proef) "Voorbeeldmodus stoppen" else "Uitloggen")
                    }
                }
            }
        }
    }

    if (toonClubSheet) {
        ModalBottomSheet(onDismissRequest = { toonClubSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Kies je lievelingsclub", style = MaterialTheme.typography.titleLarge)
                LazyColumn(
                    modifier = Modifier.height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "geen") {
                        ClubOptieRij(
                            naam = "Geen lievelingsclub",
                            gekozen = profiel.fav.isBlank(),
                            onClick = {
                                scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("fav" to "")) } }
                                toonClubSheet = false
                            },
                        )
                    }
                    items(state.clubs, key = { it }) { club ->
                        ClubOptieRij(
                            naam = club,
                            gekozen = profiel.fav == club,
                            onClick = {
                                scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("fav" to club)) } }
                                toonClubSheet = false
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun InstellingenKaart(
    titel: String,
    inhoud: @Composable () -> Unit,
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
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = titel, style = MaterialTheme.typography.titleMedium)
            inhoud()
        }
    }
}

@Composable
private fun SchakelRij(
    titel: String,
    uitleg: String?,
    aan: Boolean,
    onWijzig: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onWijzig(!aan) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = titel, style = MaterialTheme.typography.bodyLarge)
            if (!uitleg.isNullOrBlank()) {
                Text(
                    text = uitleg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = aan, onCheckedChange = onWijzig)
    }
}

@Composable
private fun ClubOptieRij(
    naam: String,
    gekozen: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (gekozen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(naam, style = MaterialTheme.typography.bodyLarge)
            if (gekozen) Icon(Icons.Rounded.Check, contentDescription = "Gekozen")
        }
    }
}

/**
 * Staan meldingen aan op dit toestel? Zo niet: een knop om ze aan te zetten (toestemming vragen, of anders de
 * Android-instellingen van de app openen). Plus de schakelaar voor het live scorebord op het vergrendelscherm.
 */
@Composable
private fun MeldingenStatus(proef: Boolean, speler: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var aan by remember { mutableStateOf(Meldingen.toegestaan(context)) }
    var scorebord by remember { mutableStateOf(Registratie.scorebordAan(context)) }
    LifecycleResumeEffect(Unit) {
        aan = Meldingen.toegestaan(context)
        onPauseOrDispose {}
    }
    val vraag = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        aan = Meldingen.toegestaan(context)
        if (ok && !proef) scope.launch { Registratie.bijwerken(context, speler) }
        if (!ok) openMeldingInstellingen(context)
    }
    if (aan) {
        Text(
            text = "Meldingen staan aan op dit toestel. Wat je hieronder kiest, geldt voor al je toestellen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text(
            text = "Meldingen staan uit op dit toestel. Zet ze aan om herinneringen en doelpunten te krijgen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(onClick = {
            if (Build.VERSION.SDK_INT >= 33) vraag.launch(Manifest.permission.POST_NOTIFICATIONS) else openMeldingInstellingen(context)
        }) { Text("Meldingen aanzetten") }
    }
    SchakelRij(
        "Live scorebord op het vergrendelscherm",
        "Tussenstanden en jouw punten op speeldagen, zonder geluid.",
        scorebord,
    ) { nieuw ->
        scorebord = nieuw
        scope.launch { Registratie.zetScorebord(context, nieuw) }
    }
}

private fun openMeldingInstellingen(context: android.content.Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

