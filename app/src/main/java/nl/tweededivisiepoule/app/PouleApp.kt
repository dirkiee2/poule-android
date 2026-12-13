package nl.tweededivisiepoule.app

import android.app.Application
import nl.tweededivisiepoule.app.fout.Foutmelder

/**
 * Installeert de crashmelder direct bij het starten van het proces, ook als de app op de achtergrond
 * wordt wakker gemaakt door een pushmelding of widget.
 */
class PouleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Foutmelder.installeer(this)
    }
}
