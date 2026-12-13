package nl.tweededivisiepoule.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddReaction
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.MAX_OPMERKING
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.REACTIE_EMOJI
import nl.tweededivisiepoule.app.data.groteFoto
import nl.tweededivisiepoule.app.data.meld
import nl.tweededivisiepoule.app.data.mijnEmoji
import nl.tweededivisiepoule.app.data.opmerkingen
import nl.tweededivisiepoule.app.data.reactiesOp
import nl.tweededivisiepoule.app.data.verberg
import nl.tweededivisiepoule.app.data.volgReacties
import nl.tweededivisiepoule.app.data.zetEmoji
import nl.tweededivisiepoule.app.data.zetOpmerking
import nl.tweededivisiepoule.app.model.Tijd

/**
 * Reacties bij een begonnen wedstrijd (`rxModal`): per deelnemer de voorspelling met emoji's (niet op je
 * eigen voorspelling) en daaronder de opmerkingen. Een opmerking kun je melden; jouw eigen opmerking pas je aan.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ReactieInhoud(state: PouleState, r: Int, mid: String, focus: String?) {
    LaunchedEffect(r) { state.volgReacties(r) }
    val scope = rememberCoroutineScope()
    val m = state.wedstrijden(r).firstOrNull { it.id == mid }
    if (m == null) {
        Uitleg("Wedstrijd niet gevonden.", Modifier.padding(24.dp))
        return
    }
    var kiezerVoor by remember { mutableStateOf(focus) }
    var melding by remember { mutableStateOf<Pair<String, String>?>(null) }
    val mijn = state.reacties[r]?.get(state.ik)?.c?.get(mid)?.t.orEmpty()
    var concept by rememberSaveable(r, mid) { mutableStateOf(mijn) }
    var bewerkt by rememberSaveable(r, mid) { mutableStateOf(false) }
    LaunchedEffect(mijn) { if (!bewerkt) concept = mijn }

    fun stuurOpmerking() {
        if (concept.trim() == mijn) return
        scope.launch {
            runCatching { state.zetOpmerking(r, mid, concept) }
                .onSuccess { bewerkt = false }
                .onFailure { melding = "Reactie" to "Plaatsen lukte niet. Probeer het later opnieuw." }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Reacties", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Uitleg("Ronde $r · ${m.home} – ${m.away}")
        }
        Kaart(titel = "Voorspellingen") {
            state.spelers.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider()
                val score = state.voorspelling(r, p)?.scores?.get(m.id)
                val uit = state.punten(r, m, p)
                val rx = state.reactiesOp(r, mid, p)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpelerAvatar(state.naam(p), if (p in state.verborgen) "" else state.foto(p), 28.dp, p == state.ik)
                        Text(
                            state.naam(p),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (p == state.ik) FontWeight.Bold else FontWeight.Normal,
                        )
                        Text(score?.replace("-", "–") ?: "–", style = MaterialTheme.typography.labelLarge)
                        if (uit != null) PuntenPil(uit)
                        if (p != state.ik) {
                            IconButton(onClick = { kiezerVoor = if (kiezerVoor == p) null else p }) {
                                Icon(Icons.Rounded.AddReaction, contentDescription = "Reageer op ${state.naam(p)}")
                            }
                        }
                    }
                    if (rx.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rx.forEach { (e, van) ->
                                val mijnKeuze = state.mijnEmoji(r, mid, p) == e
                                val klikMod = if (p != state.ik) {
                                    Modifier.clickable(role = Role.Button) {
                                        scope.launch {
                                            runCatching { state.zetEmoji(r, mid, p, e) }
                                                .onFailure { melding = "Reactie" to "Reageren lukte niet. Probeer het later opnieuw." }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                                MiniChip(
                                    modifier = klikMod,
                                    achtergrond = if (mijnKeuze) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    voorgrond = if (mijnKeuze) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                ) { Text("$e ${van.size}") }
                            }
                        }
                        Uitleg(rx.joinToString(" · ") { (e, van) -> "$e ${van.joinToString(", ") { state.naam(it) }}" })
                    }
                    AnimatedVisibility(visible = kiezerVoor == p && p != state.ik) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            REACTIE_EMOJI.forEach { e ->
                                FilterChip(
                                    selected = state.mijnEmoji(r, mid, p) == e,
                                    onClick = {
                                        scope.launch {
                                            runCatching { state.zetEmoji(r, mid, p, e) }
                                                .onFailure { melding = "Reactie" to "Reageren lukte niet. Probeer het later opnieuw." }
                                            kiezerVoor = null
                                        }
                                    },
                                    label = { Text(e, style = MaterialTheme.typography.titleMedium) },
                                    modifier = Modifier.semantics { contentDescription = "Reageer met $e" },
                                )
                            }
                        }
                    }
                }
            }
        }
        Kaart(titel = "Opmerkingen") {
            val lijst = state.opmerkingen(r, mid)
            if (lijst.isEmpty()) Uitleg("Nog geen opmerkingen. Zeg er iets van!")
            lijst.forEach { (p, t, at) ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpelerAvatar(state.naam(p), if (p in state.verborgen) "" else state.foto(p), 28.dp, p == state.ik)
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(state.naam(p), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            if (at != null) Uitleg("${Tijd.datumKort(Tijd.dag(at))} ${Tijd.klok(at)}")
                        }
                        Text(t, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (p != state.ik) {
                        var menu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Meer") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Opmerking melden") },
                                    onClick = {
                                        menu = false
                                        scope.launch { melding = "Melden en verbergen" to state.meld("opmerking", p, r, mid, t) }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Verberg ${state.naam(p)}") },
                                    onClick = {
                                        menu = false
                                        scope.launch { state.verberg(p, true)?.let { melding = "Melden en verbergen" to it } }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = concept,
                    onValueChange = {
                        bewerkt = true
                        concept = it.take(MAX_OPMERKING)
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(if (mijn.isEmpty()) "Jouw opmerking" else "Pas je opmerking aan") },
                    supportingText = { Text("${concept.length}/$MAX_OPMERKING") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { stuurOpmerking() }),
                    maxLines = 3,
                )
                IconButton(
                    onClick = { stuurOpmerking() },
                    enabled = concept.trim() != mijn,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = if (concept.isBlank()) "Opmerking weghalen" else "Plaatsen")
                }
            }
        }
    }
    melding?.let { (titel, t) ->
        AlertDialog(
            onDismissRequest = { melding = null },
            confirmButton = { TextButton(onClick = { melding = null }) { Text("Oké") } },
            title = { Text(titel) },
            text = { Text(t) },
        )
    }
}

/** Menu op de deelnemerpagina: bijnaam of foto melden, of deze deelnemer verbergen of weer tonen. */
@Composable
fun DeelnemerMenu(state: PouleState, p: String) {
    if (p == state.ik) return
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var melding by remember { mutableStateOf<String?>(null) }
    val verborgen = p in state.verborgen
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Meer") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val bijnaam = state.profielen[p]?.nick?.trim().orEmpty()
            if (bijnaam.isNotEmpty() && !verborgen) {
                DropdownMenuItem(text = { Text("Bijnaam melden") }, onClick = {
                    open = false
                    scope.launch { melding = state.meld("bijnaam", p, tekst = bijnaam) }
                })
            }
            if (state.foto(p).isNotEmpty() && !verborgen) {
                DropdownMenuItem(text = { Text("Foto melden") }, onClick = {
                    open = false
                    scope.launch { melding = state.meld("foto", p) }
                })
            }
            DropdownMenuItem(
                text = { Text(if (verborgen) "Toon ${state.naam(p)} weer" else "Verberg ${state.naam(p)}") },
                onClick = {
                    open = false
                    scope.launch { state.verberg(p, !verborgen)?.let { melding = it } }
                },
            )
        }
    }
    melding?.let { t ->
        AlertDialog(
            onDismissRequest = { melding = null },
            confirmButton = { TextButton(onClick = { melding = null }) { Text("Oké") } },
            title = { Text("Melden en verbergen") },
            text = { Text(t) },
        )
    }
}

/** Profielfoto groot bekijken; laadt de scherpe versie uit `fotos/<naam>` als die er is. */
@Composable
fun FotoVenster(state: PouleState, p: String, sluit: () -> Unit) {
    val klein = state.foto(p)
    var groot by remember(p) { mutableStateOf<String?>(null) }
    LaunchedEffect(p) { groot = state.groteFoto(p) }
    val bitmap = remember(groot, klein) { decodeerFotoBitmap(groot ?: klein) }
    Dialog(onDismissRequest = sluit, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.92f), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().clickable(role = Role.Button, onClick = sluit), contentAlignment = Alignment.Center) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Profielfoto van ${state.naam(p)}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .padding(16.dp)
                            .clip(MaterialTheme.shapes.extraLarge),
                    )
                }
                IconButton(
                    onClick = sluit,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .size(48.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Sluiten")
                }
            }
        }
    }
}
