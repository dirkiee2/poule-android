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
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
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
                val lokaalGezetKey = "poule.ai.gezet.$uid"
                if (prefs.getBoolean(lokaalGezetKey, false)) {
                    val lokaal = prefs.getBoolean(lokaalKey, true)
                    claudeMagNaam = lokaal
                    val velden = mutableMapOf<String, Any>("ai" to lokaal)
                    if (aiServer != lokaal) velden["aiAt"] = FieldValue.serverTimestamp()
                    runCatching {
                        FirebaseFirestore.getInstance().collection("users").document(uid)
                            .set(velden, SetOptions.merge()).await()
                        serverAi = lokaal
                        prefs.edit().putBoolean(lokaalGezetKey, false).apply()
                    }
                } else {
                    claudeMagNaam = aiServer ?: if (prefs.contains(lokaalKey)) prefs.getBoolean(lokaalKey, true) else true
                }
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
            val token = googleToken(activity, alleenBekend = false)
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
        prefs.edit()
            .putBoolean("poule.ai.$uid", aan)
            .putBoolean("poule.ai.gezet.$uid", true)
            .apply()
        val velden = mutableMapOf<String, Any>("ai" to aan)
        if (serverAi != aan) velden["aiAt"] = FieldValue.serverTimestamp()
        runCatching {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(velden, SetOptions.merge()).await()
            serverAi = aan
            prefs.edit().putBoolean("poule.ai.gezet.$uid", false).apply()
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

    // ---------- Account verwijderen (zoals `verwijderAccount` in de iPhone-app) ----------

    enum class Herinlog { GOOGLE, WACHTWOORD, GEEN }

    /** Echt Firebase-account als de gebruiker is ingelogd (ook als hij tussendoor in de proefmodus kijkt). */
    private fun echteGebruiker() =
        if (heeftFirebase) runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() else null

    /** Hoe moet dit account opnieuw bewijzen wie het is? */
    val herinlog: Herinlog
        get() {
            val user = echteGebruiker() ?: return Herinlog.GEEN
            val providers = user.providerData.map { it.providerId }
            return when {
                "google.com" in providers -> Herinlog.GOOGLE
                "password" in providers -> Herinlog.WACHTWOORD
                else -> Herinlog.GEEN
            }
        }

    var verwijderBezig by mutableStateOf(false)
    var verwijderFout by mutableStateOf<String?>(null)

    /**
     * Start het verwijderen in de levensduur van [SessieBeheer], zodat het sluiten van het venster na
     * `user.delete()` het opruimen en de bevestigingsmelding niet afbreekt.
     */
    fun startVerwijderAccount(
        activity: Activity?,
        hulpUrl: String?,
        ookVoorspellingen: Boolean,
        wachtwoord: String,
        onKlaar: () -> Unit,
    ) {
        if (verwijderBezig) return
        scope.launch {
            if (verwijderAccount(activity, hulpUrl, ookVoorspellingen, wachtwoord)) onKlaar()
        }
    }

    /**
     * Wist het account. Volgorde zoals in de iPhone-app: opnieuw inloggen, `users/<uid>` van de server lezen
     * (mislukt dat: stoppen), `POST <hulpUrl>/verwijder` (alleen met koppeling), pas daarna dit toestel afmelden,
     * het account wissen en uitloggen. Geeft `true` als het account weg is.
     */
    suspend fun verwijderAccount(activity: Activity?, hulpUrl: String?, ookVoorspellingen: Boolean, wachtwoord: String): Boolean {
        verwijderFout = null
        val user = echteGebruiker()
        if (user == null) {
            if ((fase as? SessieFase.Ingelogd)?.proef == true) {
                stopProef()
                melding = "Je account is verwijderd."
                return true
            }
            verwijderFout = VERWIJDER_MISLUKT
            return false
        }
        verwijderBezig = true
        try {
            // 1. opnieuw inloggen (annuleren = niets gewist, geen fouttekst)
            try {
                when (herinlog) {
                    Herinlog.GOOGLE -> {
                        val act = activity ?: throw IllegalStateException("Opnieuw inloggen met Google lukte niet.")
                        val token = try {
                            googleToken(act, alleenBekend = true)
                        } catch (_: androidx.credentials.exceptions.NoCredentialException) {
                            googleToken(act, alleenBekend = false)
                        }
                        user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
                    }
                    Herinlog.WACHTWOORD -> {
                        val mail = user.email
                        if (mail.isNullOrBlank() || wachtwoord.isEmpty()) throw IllegalStateException("Vul je wachtwoord in.")
                        user.reauthenticate(EmailAuthProvider.getCredential(mail, wachtwoord)).await()
                    }
                    Herinlog.GEEN -> Unit
                }
            } catch (_: GetCredentialCancellationException) {
                return false
            }
            // 2. verse gegevens van de server: hoort dit account bij een deelnemer?
            val speler = try {
                FirebaseFirestore.getInstance().collection("users").document(user.uid)
                    .get(Source.SERVER).await().getString("player").orEmpty()
            } catch (_: Exception) {
                verwijderFout = VERWIJDER_MISLUKT
                return false
            }
            // 3. de server wist profiel, foto, reacties (en zo gekozen de voorspellingen)
            if (speler.isNotBlank()) {
                var basis = hulpUrl.orEmpty()
                if (basis.isBlank()) basis = leesHulpUrl()
                val foutTekst = if (basis.isBlank()) {
                    VERWIJDER_MISLUKT
                } else {
                    verwijderOpServer(basis, ookVoorspellingen, user.getIdToken(false).await().token.orEmpty())
                }
                if (foutTekst != null) {
                    verwijderFout = foutTekst
                    return false
                }
            }
            // 4. dit toestel afmelden, 5. account wissen, 6. uitloggen
            Registratie.afmelden(context)
            user.delete().await()
            prefs.edit()
                .remove("poule.ai.${user.uid}")
                .remove("poule.ai.gezet.${user.uid}")
                .remove("poule.verborgen.${user.uid}")
                .remove("poule.verborgen.gezet.${user.uid}")
                .apply()
            runCatching { FirebaseAuth.getInstance().signOut() }
            serverAi = null
            email = ""
            fase = SessieFase.Uitgelogd
            melding = "Je account is verwijderd."
            return true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            verwijderFout = leesbareFout(e)
            return false
        } finally {
            verwijderBezig = false
        }
    }

    private suspend fun leesHulpUrl(): String = runCatching {
        FirebaseFirestore.getInstance().collection("season").document("app").get().await().getString("hulpUrl").orEmpty()
    }.getOrDefault("")

    /** `POST <hulpUrl>/verwijder`; geeft null terug bij succes, anders de fouttekst voor de speler. */
    private suspend fun verwijderOpServer(basis: String, ookVoorspellingen: Boolean, token: String): String? =
        withContext(Dispatchers.IO) {
            if (token.isBlank()) return@withContext VERWIJDER_MISLUKT
            runCatching {
                val con = URL(basis.trimEnd('/') + "/verwijder").openConnection() as HttpURLConnection
                try {
                    con.requestMethod = "POST"
                    con.connectTimeout = 30_000
                    con.readTimeout = 30_000
                    con.doOutput = true
                    con.setRequestProperty("content-type", "application/json")
                    con.setRequestProperty("authorization", "Bearer $token")
                    con.outputStream.use { it.write("""{"ookVoorspellingen":$ookVoorspellingen}""".toByteArray()) }
                    val code = con.responseCode
                    if (code == 200) return@runCatching null
                    val antwoord = runCatching { (con.errorStream ?: con.inputStream)?.bufferedReader()?.use { it.readText() }.orEmpty() }.getOrDefault("")
                    runCatching {
                        val obj = kotlinx.serialization.json.Json.parseToJsonElement(antwoord)
                        (obj as? kotlinx.serialization.json.JsonObject)?.get("fout")
                            ?.let { it as? kotlinx.serialization.json.JsonPrimitive }?.content
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: VERWIJDER_MISLUKT
                } finally {
                    con.disconnect()
                }
            }.getOrDefault(VERWIJDER_MISLUKT)
        }

    private suspend fun googleToken(activity: Activity, alleenBekend: Boolean): String {
        val credentialManager = CredentialManager.create(activity)
        val googleOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(alleenBekend)
            .setServerClientId(instellingen.googleClientId(activity))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(googleOption).build()
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Google gaf geen geldig inlogbewijs terug.")
        }
        return GoogleIdTokenCredential.createFrom(cred.data).idToken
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
        private const val VERWIJDER_MISLUKT = "Verwijderen lukte nu niet. Probeer het zo nog eens."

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
