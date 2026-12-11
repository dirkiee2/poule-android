package nl.tweededivisiepoule.app.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import nl.tweededivisiepoule.app.kern.PouleInstellingen
import nl.tweededivisiepoule.app.melding.Registratie

sealed interface SessieFase {
    data object Laden : SessieFase
    data object Uitgelogd : SessieFase
    data object Koppelen : SessieFase
    data class Ingelogd(val naam: String, val proef: Boolean) : SessieFase
}

/**
 * Beheert inloggen (Google via Credential Manager + e-mail/wachtwoord), eenmalig naam koppelen
 * (`players/<naam>` + `users/<uid>`), privacykeuze voor Claude (`users/<uid>.ai`) en de proefmodus.
 */
class SessieBeheer(
    private val context: Context,
    val instellingen: PouleInstellingen,
    private val scope: CoroutineScope,
    private val prefs: SharedPreferences,
) {
    var fase by mutableStateOf<SessieFase>(SessieFase.Laden)
        private set
    var email by mutableStateOf("")
        private set
    var bezig by mutableStateOf(false)
        private set
    var fout by mutableStateOf<String?>(null)
        private set
    var melding by mutableStateOf<String?>(null)
        private set
    var claudeMagNaam by mutableStateOf(true)
        private set
    var spelers by mutableStateOf(instellingen.spelers)
        private set

    val heeftFirebase: Boolean = PouleInstellingen.heeftFirebase(context)
    val kanMetGoogle: Boolean = heeftFirebase && instellingen.googleClientId(context).isNotBlank()

    private var serverAi: Boolean? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null

    init {
        if (!heeftFirebase || !instellingen.isIngesteld) {
            // Proef- of debugbouw zonder google-services.json: toon het inlogscherm met Proefmodus-knop
            spelers = Proefdata.spelers
            fase = SessieFase.Uitgelogd
        } else {
            runCatching {
                if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context)
            }
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { fa ->
                val user = fa.currentUser
                if ((fase as? SessieFase.Ingelogd)?.proef == true) return@AuthStateListener
                scope.launch { accountVeranderd(user?.uid, user?.email.orEmpty()) }
            }
            authListener = listener
            auth.addAuthStateListener(listener)
        }
    }

    fun stop() {
        authListener?.let {
            if (heeftFirebase) runCatching { FirebaseAuth.getInstance().removeAuthStateListener(it) }
        }
        authListener = null
    }

    fun wisMeldingen() {
        fout = null
        melding = null
    }

    fun startProef() {
        fout = null
        melding = null
        spelers = Proefdata.spelers
        email = ""
        claudeMagNaam = prefs.getBoolean(PREF_PROEF_AI, true)
        fase = SessieFase.Ingelogd(naam = Proefdata.spelers.first(), proef = true)
    }

    fun stopProef() {
        fout = null
        melding = null
        spelers = if (instellingen.isIngesteld) instellingen.spelers else Proefdata.spelers
        if (heeftFirebase && instellingen.isIngesteld) {
            val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            if (user != null) {
                scope.launch { accountVeranderd(user.uid, user.email.orEmpty()) }
                return
            }
        }
        fase = SessieFase.Uitgelogd
    }

    private suspend fun accountVeranderd(uid: String?, mail: String) {
        email = mail
        if (uid == null) {
            serverAi = null
            fase = SessieFase.Uitgelogd
            return
        }
        fase = SessieFase.Laden
        try {
            val snap = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
            val naam = snap.getString("player").orEmpty()
            if (naam.isNotBlank()) {
                val aiServer = snap.getBoolean("ai")
                serverAi = aiServer
                val lokaalKey = "poule.ai.$uid"
                claudeMagNaam = aiServer ?: if (prefs.contains(lokaalKey)) prefs.getBoolean(lokaalKey, true) else true
                fase = SessieFase.Ingelogd(naam = naam, proef = false)
            } else {
                fase = SessieFase.Koppelen
            }
        } catch (e: Exception) {
            fout = "Je gegevens ophalen lukte niet: ${leesbareFout(e)}"
            fase = SessieFase.Koppelen
        }
    }

    suspend fun inloggenMetEmail(mail: String, wachtwoord: String) {
        if (!heeftFirebase) {
            fout = "Firebase is nog niet ingesteld in deze proefbouw. Gebruik 'Probeer de app'."
            return
        }
        voertUit {
            FirebaseAuth.getInstance().signInWithEmailAndPassword(mail.trim(), wachtwoord).await()
        }
    }

    suspend fun accountMaken(mail: String, wachtwoord: String) {
        if (!heeftFirebase) {
            fout = "Firebase is nog niet ingesteld in deze proefbouw."
            return
        }
        voertUit {
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(mail.trim(), wachtwoord).await()
        }
    }

    suspend fun herstelmail(mail: String) {
        if (!heeftFirebase) {
            fout = "Firebase is nog niet ingesteld in deze proefbouw."
            return
        }
        val schoon = mail.trim()
        if (schoon.isEmpty()) {
            fout = "Vul eerst je e-mailadres in."
            return
        }
        voertUit {
            FirebaseAuth.getInstance().sendPasswordResetEmail(schoon).await()
            melding = "We hebben een e-mail gestuurd naar $schoon. Volg de link om een nieuw wachtwoord te kiezen."
        }
    }

    suspend fun inloggenMetGoogle(activity: Activity) {
        val clientId = instellingen.googleClientId(activity)
        if (!heeftFirebase || clientId.isBlank()) {
            fout = "Inloggen met Google is nog niet ingesteld in deze versie."
            return
        }
        voertUit {
            val credentialManager = CredentialManager.create(activity)
            val googleOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val cred = result.credential
            if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                throw IllegalStateException("Google gaf geen geldig inlogbewijs terug.")
            }
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        }
    }

    suspend fun koppelNaam(naam: String) {
        val user = if (heeftFirebase) FirebaseAuth.getInstance().currentUser else null
        if (user == null) {
            fase = SessieFase.Ingelogd(naam = naam, proef = true)
            return
        }
        voertUit {
            val db = FirebaseFirestore.getInstance()
            val batch = db.batch()
            batch.set(
                db.collection("players").document(naam),
                mapOf(
                    "uid" to user.uid,
                    "email" to (user.email ?: ""),
                    "claimedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("users").document(user.uid),
                mapOf("player" to naam),
            )
            try {
                batch.commit().await()
            } catch (_: Exception) {
                throw IllegalStateException("$naam is al aan een ander account gekoppeld, of je mag dit niet. Vraag de beheerder om hulp.")
            }
            claudeMagNaam = true
            fase = SessieFase.Ingelogd(naam = naam, proef = false)
        }
    }

    suspend fun zetClaudeMagNaam(aan: Boolean) {
        claudeMagNaam = aan
        val huidig = fase as? SessieFase.Ingelogd ?: return
        if (huidig.proef) {
            prefs.edit().putBoolean(PREF_PROEF_AI, aan).apply()
            return
        }
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull() ?: return
        prefs.edit().putBoolean("poule.ai.$uid", aan).apply()
        val velden = mutableMapOf<String, Any>("ai" to aan)
        if (serverAi != aan) velden["aiAt"] = FieldValue.serverTimestamp()
        runCatching {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(velden, SetOptions.merge()).await()
            serverAi = aan
        }
    }

    fun uitloggen() {
        val huidig = fase as? SessieFase.Ingelogd
        if (huidig?.proef == true) {
            stopProef()
            return
        }
        if (!heeftFirebase) {
            fase = SessieFase.Uitgelogd
            return
        }
        // Eerst dit toestel afmelden voor meldingen (mag alleen met het eigen account), dan pas uitloggen
        fase = SessieFase.Laden
        scope.launch {
            Registratie.afmelden(context)
            runCatching { FirebaseAuth.getInstance().signOut() }
            fase = SessieFase.Uitgelogd
        }
    }

    private suspend fun voertUit(blok: suspend () -> Unit) {
        bezig = true
        fout = null
        melding = null
        try {
            blok()
        } catch (_: GetCredentialCancellationException) {
            // Gebruiker koos zelf annuleren: geen foutmelding tonen.
        } catch (e: Exception) {
            fout = leesbareFout(e)
        } finally {
            bezig = false
        }
    }

    companion object {
        private const val PREF_PROEF_AI = "poule.proef.ai"

        fun leesbareFout(e: Exception): String {
            if (e is FirebaseAuthException) {
                return when (e.errorCode) {
                    "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" ->
                        "E-mailadres of wachtwoord klopt niet."
                    "ERROR_INVALID_EMAIL" -> "Dit is geen geldig e-mailadres."
                    "ERROR_EMAIL_ALREADY_IN_USE" ->
                        "Er is al een account met dit e-mailadres. Log in of kies Wachtwoord vergeten."
                    "ERROR_WEAK_PASSWORD" -> "Kies een wachtwoord van minstens 6 tekens."
                    "ERROR_NETWORK_REQUEST_FAILED" -> "Geen verbinding. Probeer het zo nog eens."
                    "ERROR_TOO_MANY_REQUESTS" -> "Te veel pogingen. Wacht even en probeer het opnieuw."
                    else -> e.localizedMessage ?: "Inloggen lukte niet."
                }
            }
            return e.localizedMessage ?: "Er ging iets mis. Probeer het zo nog eens."
        }
    }
}
