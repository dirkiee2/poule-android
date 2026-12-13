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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import nl.tweededivisiepoule.app.BuildConfig
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.SessieBeheer
import nl.tweededivisiepoule.app.data.verberg
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.melding.Meldingen
import nl.tweededivisiepoule.app.melding.Registratie
import nl.tweededivisiepoule.app.model.MeldingVoorkeuren
import nl.tweededivisiepoule.app.ui.theme.PouleAccent
import nl.tweededivisiepoule.app.ui.theme.PouleThemaStand

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InstellingenScherm(
    state: PouleState,
    instellingen: PouleInstellingen,
    themaStand: PouleThemaStand,
    onThemaStand: (PouleThemaStand) -> Unit,
    accent: PouleAccent,
    onAccent: (PouleAccent) -> Unit,
    startKeuze: String,
    onStartKeuze: (String) -> Unit,
    claudeMagNaam: Boolean,
    onClaudeMagNaam: (Boolean) -> Unit,
    onUitloggen: () -> Unit,
    onTerug: () -> Unit,
    sessie: SessieBeheer? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profiel = state.mijnProfiel

    var bijnaam by rememberSaveable(profiel.nick) { mutableStateOf(profiel.nick) }
    var statusBericht by remember { mutableStateOf<String?>(null) }
    var toonClubSheet by remember { mutableStateOf(false) }
    var vraagUitloggen by remember { mutableStateOf(false) }
    var toonVerwijderen by remember { mutableStateOf(false) }
    var toonVerborgen by remember { mutableStateOf(false) }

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
                        statusBericht = "Opgeslagen."
                    }.onFailure {
                        statusBericht = OPSLAAN_MISLUKT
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

            // 1. Account (zoals de iPhone-app: bovenaan)
            item(key = "account") {
                InstellingenKaart(titel = "Account") {
                    InfoRij("Deelnemer", state.ik)
                    if (state.email.isNotBlank()) InfoRij("E-mailadres", state.email)
                    OutlinedButton(
                        onClick = { if (state.proef) onUitloggen() else vraagUitloggen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.proef) "Voorbeeld stoppen" else "Uitloggen")
                    }
                    TextButton(
                        onClick = { toonVerwijderen = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Account verwijderen")
                    }
                }
            }

            // 2. Profielfoto en profiel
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
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        fotoKiezer.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                ) {
                                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (profiel.foto.isNotBlank()) "Andere foto kiezen" else "Foto kiezen")
                                }
                                if (profiel.foto.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                statusBericht = if (runCatching { state.verwijderProfielfoto() }.isSuccess) "Opgeslagen." else OPSLAAN_MISLUKT
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Weghalen")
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
                            onValueChange = { bijnaam = it.take(20) },
                            label = { Text("Bijnaam") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching { state.slaProfielVeldenOp(mapOf("nick" to bijnaam.trim())) }
                                        .onSuccess { statusBericht = "Opgeslagen." }
                                        .onFailure { statusBericht = OPSLAAN_MISLUKT }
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
                                Text(profiel.fav.ifBlank { "Geen" }, style = MaterialTheme.typography.bodyLarge)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    KeuzeRij(
                        label = "Openen op",
                        opties = START_KEUZES,
                        gekozen = startKeuze,
                        onKies = { id ->
                            onStartKeuze(id)
                            scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("startTab" to id)) } }
                        },
                    )
                    Voetnoot(
                        "Je bijnaam (hooguit 20 tekens) zien de anderen in de stand en bij de voorspellingen. " +
                            "De anderen zien je foto in de stand. De foto wordt vierkant uitgesneden.",
                    )
                }
            }

            // 3. Uiterlijk (Material You)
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

            // 4. Invullen
            item(key = "voorkeuren") {
                InstellingenKaart(titel = "Invullen") {
                    SchakelRij(
                        titel = "Snel invullen",
                        uitleg = "Springt na één cijfer vanzelf naar het volgende vakje",
                        aan = state.snelInvullen,
                        onWijzig = { state.zetSnelInvullen(it) },
                    )
                }
            }

            // 5. Meldingen (`profiles/<naam>.notif`)
            item(key = "meldingen") {
                val n = profiel.notif
                fun updateNotif(nieuw: MeldingVoorkeuren) {
                    scope.launch { runCatching { state.slaProfielVeldenOp(mapOf("notif" to nieuw.alsMap())) } }
                }
                InstellingenKaart(titel = "Meldingen") {
                    MeldingenStatus(proef = state.proef, speler = state.ik)
                    MELDING_SOORTEN.forEach { (sleutel, titel, uitleg) ->
                        SchakelRij(titel, uitleg, n.aan(sleutel)) { updateNotif(n.met(sleutel, it)) }
                    }
                    Voetnoot("Deze keuzes gelden ook voor je andere toestellen.")
                }
            }

            // 6. Privacy
            item(key = "privacy") {
                InstellingenKaart(titel = "Privacy") {
                    SchakelRij(
                        titel = "Claude mag mijn naam gebruiken",
                        uitleg = null,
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
                    if (state.verborgen.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { toonVerborgen = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Verborgen deelnemers", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(
                                "${state.verborgen.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Voetnoot(
                        "Zonder naam krijgt Claude alleen \"Deelnemer A\" in plaats van je naam. " +
                            "In de app zie je de teksten gewoon met je eigen naam.",
                    )
                }
            }

            // 7. Over de app
            item(key = "over") {
                InstellingenKaart(titel = "Over de app") {
                    InfoRij("Versie", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                }
            }
        }
    }

    if (vraagUitloggen) {
        AlertDialog(
            onDismissRequest = { vraagUitloggen = false },
            title = { Text("Wil je uitloggen?") },
            confirmButton = {
                TextButton(
                    onClick = { vraagUitloggen = false; onUitloggen() },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Uitloggen") }
            },
            dismissButton = { TextButton(onClick = { vraagUitloggen = false }) { Text("Annuleer") } },
        )
    }

    if (toonVerwijderen) {
        AccountVerwijderenVenster(
            sessie = sessie,
            hulpUrl = state.hulpUrl,
            onSluit = { toonVerwijderen = false },
        )
    }

    if (toonVerborgen) {
        ModalBottomSheet(onDismissRequest = { toonVerborgen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Verborgen deelnemers", style = MaterialTheme.typography.titleLarge)
                state.verborgen.sorted().forEach { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch { state.verberg(p, false)?.let { statusBericht = it } }
                        }) { Text("Toon weer") }
                    }
                }
                if (state.verborgen.isEmpty()) {
                    Text("Je hebt niemand verborgen.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(modifier = Modifier.height(16.dp))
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
            text = "Meldingen staan aan op dit toestel.",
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


private const val OPSLAAN_MISLUKT = "Opslaan lukte niet. Controleer je verbinding en probeer het opnieuw."

/** "Openen op", zoals in de iPhone-app (`last` = het tabblad waar je de vorige keer was). */
val START_KEUZES: List<Pair<String, String>> = listOf(
    "thuis" to "Thuis",
    "last" to "Laatst gebruikte tabblad",
    "ronde" to "Ronde",
    "stand" to "Stand",
    "competitie" to "Competitie",
)

/** Sleutel, naam, uitleg (zoals `NOTIF_TYPES` in de webapp en `MeldingenSectie` in de iPhone-app). */
private val MELDING_SOORTEN: List<Triple<String, String, String>> = listOf(
    Triple("herinnering", "Herinnering om in te vullen", "Als je de volgende ronde nog niet helemaal hebt ingevuld: vrijdagochtend, de avond ervoor en kort voor de aftrap."),
    Triple("uitslag", "Ronde klaar", "Wie de ronde won en jouw plek in het klassement."),
    Triple("terugblik", "Terugblik van de ronde", "Als het verslag van de ronde klaar is."),
    Triple("voorbeschouwing", "Voorbeschouwing", "Een dag of twee voor de ronde."),
    Triple("prijzen", "Seizoensprijzen", "Halverwege en aan het eind van het seizoen."),
    Triple("doelpuntenWvdd", "Live: Wedstrijd van de Dag", "Bij elk doelpunt en het eindsignaal, met hoe jouw voorspelling ervoor staat."),
    Triple("doelpunten", "Live: alle wedstrijden", "Bij elk doelpunt en eindsignaal van álle wedstrijden (op zaterdagmiddag zijn dat er veel)."),
)

private fun MeldingVoorkeuren.aan(k: String): Boolean = when (k) {
    "herinnering" -> herinnering
    "uitslag" -> uitslag
    "terugblik" -> terugblik
    "voorbeschouwing" -> voorbeschouwing
    "prijzen" -> prijzen
    "doelpuntenWvdd" -> doelpuntenWvdd
    "doelpunten" -> doelpunten
    else -> false
}

private fun MeldingVoorkeuren.met(k: String, v: Boolean): MeldingVoorkeuren = when (k) {
    "herinnering" -> copy(herinnering = v)
    "uitslag" -> copy(uitslag = v)
    "terugblik" -> copy(terugblik = v)
    "voorbeschouwing" -> copy(voorbeschouwing = v)
    "prijzen" -> copy(prijzen = v)
    "doelpuntenWvdd" -> copy(doelpuntenWvdd = v)
    "doelpunten" -> copy(doelpunten = v)
    else -> this
}

@Composable
private fun InfoRij(label: String, waarde: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            waarde,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Voetnoot(tekst: String) {
    Text(tekst, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Een rij met de huidige keuze; tikken opent een menu met de opties. */
@Composable
private fun KeuzeRij(label: String, opties: List<Pair<String, String>>, gekozen: String, onKies: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = true },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(opties.firstOrNull { it.first == gekozen }?.second ?: opties.first().second, style = MaterialTheme.typography.bodyLarge)
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            opties.forEach { (id, naam) ->
                DropdownMenuItem(
                    text = { Text(naam) },
                    onClick = { open = false; onKies(id) },
                    trailingIcon = if (id == gekozen) {
                        { Icon(Icons.Rounded.Check, contentDescription = "Gekozen") }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
