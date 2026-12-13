package nl.tweededivisiepoule.app.melding

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** Ontvangt de meldingen van Firebase Cloud Messaging (alleen gegevens) en een nieuw token voor dit toestel. */
class PouleBerichtDienst : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data["soort"] == "scorebord") {
            LiveScorebord.vanServer(applicationContext, data)
            return
        }
        // Oudere server zonder Android-gegevens: dan staat de tekst in `notification`
        val n = message.notification
        val alles = if (data["title"].isNullOrEmpty() && n != null) {
            data + mapOf("title" to n.title.orEmpty(), "body" to n.body.orEmpty())
        } else {
            data
        }
        Meldingen.toon(applicationContext, alles)
    }

    override fun onNewToken(token: String) {
        Registratie.nieuwTokenSynchroon(applicationContext, token)
    }
}
