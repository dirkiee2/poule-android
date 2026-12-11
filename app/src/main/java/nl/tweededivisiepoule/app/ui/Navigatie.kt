package nl.tweededivisiepoule.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import nl.tweededivisiepoule.app.fout.Foutmelder

/** Een pagina die over de tabbladen heen schuift (met terugknop). */
sealed interface Pagina {
    data class Deelnemer(val p: String) : Pagina
    data class DeelnemerRonde(val p: String, val r: Int) : Pagina
    data class Club(val club: String) : Pagina
    data class Voetballer(val club: String, val naam: String) : Pagina
    data class Vergelijk(val r: Int, val a: String, val b: String) : Pagina
    data class Seizoen(val p: String, val soort: String = "", val tot: Int = 0) : Pagina
}

/** Een venster dat van onderen omhoog schuift (Material 3 `ModalBottomSheet`). */
sealed interface Venster {
    data class Verslag(val r: Int, val mid: String, val tab: Int = 0) : Venster
    data class Terugblik(val r: Int) : Venster
    data class Voorbeschouwing(val r: Int) : Venster
    data class Nieuws(val id: String) : Venster
    data object NieuwsLijst : Venster
    data class Reacties(val r: Int, val mid: String, val p: String? = null) : Venster
    data class Prijzen(val soort: String) : Venster
    data class Foto(val p: String) : Venster
    data class Geluk(val p: String) : Venster
}

/**
 * Navigatie binnen de app: een stapel pagina's boven op de vier tabbladen, één open venster en
 * terugspringen naar een tabblad of ronde. De terugknop van de telefoon sluit eerst het venster,
 * dan de bovenste pagina.
 */
class Navigatie {
    val stapel = mutableStateListOf<Pagina>()
    var venster by mutableStateOf<Venster?>(null)
        private set
    var zoekOpen by mutableStateOf(false)

    var naarTab: (HoofdTab) -> Unit = {}
    var naarRonde: (Int) -> Unit = {}

    val boven: Pagina? get() = stapel.lastOrNull()

    fun open(p: Pagina) {
        Foutmelder.stap("pagina $p")
        zoekOpen = false
        sluitAlleVensters()
        if (stapel.lastOrNull() != p) stapel.add(p)
    }

    fun terug() {
        if (stapel.isNotEmpty()) stapel.removeAt(stapel.lastIndex)
    }

    /** Vensters die onder het open venster liggen (venster op venster, zoals op de iPhone). */
    private val vensterStapel = mutableStateListOf<Venster>()

    /** Opent een venster; vanuit een open venster komt het erbovenop en brengt "terug" je weer terug. */
    fun toon(v: Venster) {
        Foutmelder.stap("venster $v")
        venster?.let { if (it != v) vensterStapel.add(it) }
        venster = v
    }

    fun sluitVenster() {
        venster = vensterStapel.removeLastOrNull()
    }

    /** Alle vensters dicht. */
    fun sluitAlleVensters() {
        vensterStapel.clear()
        venster = null
    }

    /** Terug naar een tabblad (alle pagina's dicht). */
    fun tab(t: HoofdTab) {
        Foutmelder.stap("tabblad ${t.id}")
        stapel.clear()
        sluitAlleVensters()
        zoekOpen = false
        naarTab(t)
    }

    /** Naar een ronde op het tabblad Ronde. */
    fun ronde(r: Int) {
        Foutmelder.stap("ronde $r")
        stapel.clear()
        sluitAlleVensters()
        zoekOpen = false
        naarRonde(r)
    }
}

val LocalNavigatie = staticCompositionLocalOf { Navigatie() }

/** Schil van een pagina: kop met terugknop die bij scrollen inklapt, inhoud eronder. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaginaSchil(
    titel: String,
    acties: @Composable RowScope.() -> Unit = {},
    inhoud: @Composable (PaddingValues) -> Unit,
) {
    val nav = LocalNavigatie.current
    BackHandler(enabled = nav.venster == null) { nav.terug() }
    val scrollGedrag = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollGedrag.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            MediumTopAppBar(
                title = { Text(titel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { nav.terug() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Terug")
                    }
                },
                actions = acties,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollGedrag,
            )
        },
        content = inhoud,
    )
}
