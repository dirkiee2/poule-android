package nl.tweededivisiepoule.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.tweededivisiepoule.app.data.SessieBeheer

/**
 * Account verwijderen (zoals `AccountVerwijderen.swift` in de iPhone-app). Wist via poule-hulp
 * (`POST <hulpUrl>/verwijder`) je account, profiel, foto en reacties; met het vinkje ook je voorspellingen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountVerwijderenVenster(
    sessie: SessieBeheer?,
    hulpUrl: String?,
    onSluit: () -> Unit,
    /** Op het koppelscherm is er nog geen naam en dus geen voorspellingen: geen schakelaar. */
    metSchakelaar: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ookVoorspellingen by remember { mutableStateOf(false) }
    var wachtwoord by remember { mutableStateOf("") }
    var bevestig by remember { mutableStateOf(false) }
    val metWachtwoord = sessie?.herinlog == SessieBeheer.Herinlog.WACHTWOORD
    val bezig = sessie?.verwijderBezig == true
    LaunchedEffect(Unit) { sessie?.verwijderFout = null }

    ModalBottomSheet(
        onDismissRequest = { if (!bezig) onSluit() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Account verwijderen", style = MaterialTheme.typography.titleLarge)
            Text("Je account, je profiel, je foto en je reacties worden gewist.", style = MaterialTheme.typography.bodyLarge)
            if (metSchakelaar) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ook mijn voorspellingen wissen", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ookVoorspellingen, onCheckedChange = { ookVoorspellingen = it }, enabled = !bezig)
                }
                Text(
                    "Je verdwijnt dan uit de stand. Zonder dit vinkje blijven je voorspellingen bij je naam staan, " +
                        "zodat de stand van de anderen klopt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (metWachtwoord) {
                OutlinedTextField(
                    value = wachtwoord,
                    onValueChange = { wachtwoord = it },
                    label = { Text("Wachtwoord") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !bezig,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Vul je wachtwoord in om te bevestigen dat jij het bent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            sessie?.verwijderFout?.let { fout ->
                Text(fout, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = { bevestig = true },
                enabled = !bezig && sessie != null && (!metWachtwoord || wachtwoord.isNotEmpty()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (bezig) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    Text("Verwijder mijn account")
                }
            }
            TextButton(onClick = onSluit, enabled = !bezig, modifier = Modifier.fillMaxWidth()) { Text("Annuleer") }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (bevestig) {
        AlertDialog(
            onDismissRequest = { bevestig = false },
            title = { Text("Weet je het zeker? Dit kun je niet terugdraaien.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        bevestig = false
                        val s = sessie ?: return@TextButton
                        scope.launch {
                            if (s.verwijderAccount(context.vindActivity(), hulpUrl, ookVoorspellingen, wachtwoord)) onSluit()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Ja, verwijder mijn account") }
            },
            dismissButton = { TextButton(onClick = { bevestig = false }) { Text("Annuleer") } },
        )
    }
}

private fun Context.vindActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
