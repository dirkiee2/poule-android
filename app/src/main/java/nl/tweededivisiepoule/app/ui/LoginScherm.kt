package nl.tweededivisiepoule.app.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.SessieBeheer

private enum class LoginModus(val titel: String, val knop: String) {
    INLOGGEN("Inloggen", "Inloggen"),
    AANMAKEN("Account aanmaken", "Account aanmaken"),
    HERSTEL("Wachtwoord vergeten", "Stuur herstelmail"),
}

/** Inloggen, account maken of wachtwoord vergeten, zoals in de webapp (`vLogin`) en de iPhone-app. */
@Composable
fun LoginScherm(sessie: SessieBeheer) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity
    var mail by rememberSaveable { mutableStateOf("") }
    var wachtwoord by rememberSaveable { mutableStateOf("") }
    var modus by rememberSaveable { mutableStateOf(LoginModus.INLOGGEN) }

    fun wissel(nieuw: LoginModus) {
        sessie.wisMeldingen()
        modus = nieuw
    }

    fun verstuur() {
        val adres = mail.trim()
        if (adres.isEmpty() || sessie.bezig) return
        scope.launch {
            when (modus) {
                LoginModus.INLOGGEN -> sessie.inloggenMetEmail(adres, wachtwoord)
                LoginModus.AANMAKEN -> sessie.accountMaken(adres, wachtwoord)
                LoginModus.HERSTEL -> sessie.herstelmail(adres)
            }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.surface) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(modus.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.SportsSoccer, contentDescription = null, modifier = Modifier.size(34.dp))
                        }
                    }
                    Text("Tweede Divisie Poule", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        "Log in met hetzelfde account als in de webapp.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                if (!sessie.heeftFirebase) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Proefversie zonder databasekoppeling", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tik hieronder op 'Probeer de app' om alle schermen direct met proefgegevens te bekijken.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                if (modus != LoginModus.HERSTEL && sessie.kanMetGoogle && activity != null) {
                    OutlinedButton(
                        onClick = { scope.launch { sessie.inloggenMetGoogle(activity) } },
                        enabled = !sessie.bezig,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Inloggen met Google", fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(Modifier.weight(1f))
                        Text("of met e-mail", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(Modifier.weight(1f))
                    }
                }

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = mail,
                        onValueChange = {
                            mail = it
                            sessie.wisMeldingen()
                        },
                        label = { Text("E-mailadres") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = if (modus == LoginModus.HERSTEL) ImeAction.Send else ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onSend = { verstuur() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (modus != LoginModus.HERSTEL) {
                        OutlinedTextField(
                            value = wachtwoord,
                            onValueChange = {
                                wachtwoord = it
                                sessie.wisMeldingen()
                            },
                            label = { Text("Wachtwoord") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { verstuur() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                sessie.fout?.let { Bericht(it, Icons.Rounded.Warning, fout = true) }
                sessie.melding?.let { Bericht(it, Icons.Rounded.MarkEmailRead, fout = false) }

                Button(
                    onClick = { verstuur() },
                    enabled = !sessie.bezig && mail.isNotBlank() && (modus == LoginModus.HERSTEL || wachtwoord.isNotEmpty()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (sessie.bezig) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(modus.knop, fontWeight = FontWeight.SemiBold)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (modus == LoginModus.INLOGGEN) {
                        TextButton(onClick = { wissel(LoginModus.AANMAKEN) }) { Text("Nog geen account? Maak er een aan") }
                        TextButton(onClick = { wissel(LoginModus.HERSTEL) }) { Text("Wachtwoord vergeten") }
                    } else {
                        TextButton(onClick = { wissel(LoginModus.INLOGGEN) }) { Text("Terug naar inloggen") }
                    }
                }

                HorizontalDivider()
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { sessie.startProef() }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Probeer de app", fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "Bekijk de app met voorbeeldgegevens, zonder account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Privacybeleid" to "privacy", "Contact" to "contact").forEach { (label, pagina) ->
                            sessie.instellingen.paginaUrl(pagina)?.let { url ->
                                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bericht(tekst: String, icoon: ImageVector, fout: Boolean) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (fout) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (fout) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icoon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(tekst, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** "Wie ben jij?": één keer je naam aan je account koppelen, zoals `vClaim` in de webapp. */
@Composable
fun KoppelScherm(sessie: SessieBeheer) {
    val scope = rememberCoroutineScope()
    var gekozen by remember { mutableStateOf<String?>(null) }
    var verwijderen by remember { mutableStateOf(false) }

    Scaffold(containerColor = MaterialTheme.colorScheme.surface) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "kop") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Wie ben jij?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Kies je naam",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            sessie.fout?.let { tekst -> item(key = "fout") { Bericht(tekst, Icons.Rounded.Warning, fout = true) } }

            if (sessie.spelers.isEmpty()) {
                item(key = "leeg") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Geen namen gevonden", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Deze versie van de app is gebouwd zonder de namenlijst.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            items(sessie.spelers, key = { it }) { naam ->
                Card(
                    onClick = { if (!sessie.bezig) gekozen = naam },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SpelerAvatar(naam = naam, grootte = 40.dp)
                        Text(naam, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (sessie.spelers.isNotEmpty()) {
                item(key = "uitleg") {
                    Text(
                        "Dit koppel je één keer aan je account. Daarna kan alleen jij voor deze naam invullen. " +
                            "Staat je naam al op een ander account, dan kan de beheerder die koppeling losmaken.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            item(key = "acties") {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { sessie.startProef() }, modifier = Modifier.fillMaxWidth()) { Text("Probeer de app") }
                    TextButton(onClick = { verwijderen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Account verwijderen", color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedButton(onClick = { sessie.uitloggen() }, modifier = Modifier.fillMaxWidth()) { Text("Uitloggen") }
                    if (sessie.email.isNotEmpty()) {
                        Text(
                            "Ingelogd als ${sessie.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    gekozen?.let { naam ->
        AlertDialog(
            onDismissRequest = { gekozen = null },
            title = { Text("Ben jij $naam?") },
            text = { Text("Dit kun je daarna niet zelf meer wijzigen.") },
            confirmButton = {
                TextButton(onClick = {
                    gekozen = null
                    scope.launch { sessie.koppelNaam(naam) }
                }) { Text("Ja, ik ben $naam") }
            },
            dismissButton = { TextButton(onClick = { gekozen = null }) { Text("Annuleer") } },
        )
    }
    if (verwijderen) {
        AccountVerwijderenVenster(sessie, hulpUrl = null, onSluit = { verwijderen = false }, metSchakelaar = false)
    }
}
