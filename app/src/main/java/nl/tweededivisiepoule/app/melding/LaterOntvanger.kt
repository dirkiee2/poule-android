package nl.tweededivisiepoule.app.melding

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Knop "Herinner me over 1 uur" en de wekker die een uur later dezelfde melding weer laat zien. */
class LaterOntvanger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when {
            Meldingen.isLater(intent) -> Meldingen.later(context, intent)
            Meldingen.isToon(intent) -> Meldingen.opnieuw(context, intent)
        }
    }
}
