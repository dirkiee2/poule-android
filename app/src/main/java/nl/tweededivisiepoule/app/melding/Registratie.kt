package nl.tweededivisiepoule.app.melding

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import nl.tweededivisiepoule.app.widget.WidgetOpslag

/**
 * Dit toestel aanmelden voor meldingen: `pushapp/<token>` met `platform: 'android'` (zelfde velden als de
 * databaseregels toestaan, `validPushApp` in poule-app). Zonder toestemming voor meldingen meldt de app het toestel
 * juist af, zodat de server geen berichten stuurt die toch niet getoond worden.
 */
object Registratie {
    private const val PREFS = "poule_meldingen"
    private const val TOKEN = "token"
    private const val SPELER = "speler"
    private const val SCOREBORD = "scorebord"

    private fun firebaseKlaar(context: Context) = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    /** Na het inloggen, bij het openen van de app en na het geven van toestemming. */
    suspend fun bijwerken(context: Context, speler: String, opgegevenToken: String? = null) {
        if (!firebaseKlaar(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putString(SPELER, speler).apply()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val token = opgegevenToken?.takeIf { it.isNotEmpty() }
            ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
            ?: return
        val db = FirebaseFirestore.getInstance()
        val oud = prefs.getString(TOKEN, null)
        if (!Meldingen.toegestaan(context)) {
            runCatching { db.collection("pushapp").document(token).delete().await() }
            runCatching { db.collection("liveact").document(token).delete().await() }
            return
        }
        val velden = mapOf(
            "uid" to uid,
            "player" to speler,
            "token" to token,
            "platform" to "android",
            "ua" to "Android-app",
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        runCatching {
            db.collection("pushapp").document(token).set(velden).await()
            if (oud != null && oud != token) runCatching { db.collection("pushapp").document(oud).delete().await() }
            prefs.edit().putString(TOKEN, token).apply()
        }
        // Live scorebord: in liveact/<token> met start = 'android' (cloudflare/liveact.mjs). Samenvoegen, zodat de
        // velden die de server bijhoudt (r, sig, gestart) blijven staan.
        val live = db.collection("liveact").document(token)
        runCatching {
            if (scorebordAan(context)) {
                live.set(
                    mapOf("uid" to uid, "player" to speler, "fcm" to token, "start" to "android", "updatedAt" to FieldValue.serverTimestamp()),
                    SetOptions.merge(),
                ).await()
            } else {
                live.delete().await()
            }
            if (oud != null && oud != token) runCatching { db.collection("liveact").document(oud).delete().await() }
        }
    }

    /** Live scorebord op het vergrendelscherm (Instellingen → Meldingen), standaard aan. */
    fun scorebordAan(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SCOREBORD, true)

    suspend fun zetScorebord(context: Context, aan: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(SCOREBORD, aan).apply()
        if (!aan) LiveScorebord.stop(context)
        prefs.getString(SPELER, null)?.let { bijwerken(context, it) }
    }

    /** Firebase geeft dit toestel een nieuw token (achtergronddraad van FirebaseMessagingService). */
    fun nieuwTokenSynchroon(context: Context, token: String) {
        val speler = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SPELER, null) ?: return
        runCatching {
            runBlocking {
                withTimeoutOrNull(10_000) { bijwerken(context, speler, opgegevenToken = token) }
            }
        }
    }

    /** Bij uitloggen, vóór het afmelden bij Firebase (de databaseregels vragen het eigen account). */
    suspend fun afmelden(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val token = prefs.getString(TOKEN, null)
        prefs.edit().remove(TOKEN).remove(SPELER).apply()
        LiveScorebord.stop(context)
        WidgetOpslag.bewaar(context, null)
        if (token == null || !firebaseKlaar(context)) return
        withTimeoutOrNull(4_000) {
            val db = FirebaseFirestore.getInstance()
            runCatching { db.collection("pushapp").document(token).delete().await() }
            runCatching { db.collection("liveact").document(token).delete().await() }
        }
    }
}
