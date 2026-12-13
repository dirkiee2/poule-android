package nl.tweededivisiepoule.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.tweededivisiepoule.app.data.PouleState
import nl.tweededivisiepoule.app.data.RondePlaatje
import nl.tweededivisiepoule.app.data.enLijst
import nl.tweededivisiepoule.app.data.rondePlaatje

// Rondeoverzicht als plaatje voor de groepsapp (`recapCanvas` in de webapp, RondePlaatje.swift in de iPhone-app).
// Het plaatje heeft vaste kleuren, zodat het er in elke groepsapp hetzelfde uitziet.

// check-material: ignore-start=hardcoded-color
private val Achter = Color(0xFF0B1530)
private val Paneel = Color.White.copy(alpha = 0.08f)
private val Sub = Color(0xFFD6DEEB)
private val Mut = Color(0xFFA8B8D6)
private val Goud = Color(0xFFE8BA4A)
private val Groen = Color(0xFF45D697)
private val Blauw = Color(0xFF2E7FFF)
private val Balk = Color(0xFF3B4F78)
private val Wit = Color.White
private val Gloed1 = Color(0xFF2978FF).copy(alpha = 0.55f)
private val Gloed2 = Color(0xFF784FFF).copy(alpha = 0.38f)
private val Gloed3 = Color(0xFF00ABB0).copy(alpha = 0.25f)
// check-material: ignore-end

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RondePlaatjeVenster(state: PouleState, r: Int, onSluit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val laag = rememberGraphicsLayer()
    val d = remember(r, state.geladen, state.rondes, state.voorspellingen, state.profielen, state.verborgen) { state.rondePlaatje(r) }
    ModalBottomSheet(onDismissRequest = onSluit, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Rondeoverzicht", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            Box(
                Modifier
                    .drawWithContent {
                        laag.record { this@drawWithContent.drawContent() } // check-material: ignore=email
                        drawLayer(laag)
                    }
                    .semantics { contentDescription = "Rondeoverzicht ronde $r" },
            ) {
                RondePlaatjeKaart(state, d)
            }
            Button(
                onClick = {
                    scope.launch {
                        runCatching {
                            val bmp = laag.toImageBitmap().asAndroidBitmap()
                            val map = File(context.cacheDir, "delen").apply { mkdirs() }
                            val bestand = File(map, "ronde-$r.png")
                            withContext(Dispatchers.IO) {
                                bestand.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                            }
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".bestanden", bestand)
                            val stuur = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(stuur, "Ronde $r"))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Delen")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** De inhoud van het plaatje: 360 dp breed, zoals de webapp en de iPhone-app. */
@Composable
fun RondePlaatjeKaart(state: PouleState, d: RondePlaatje) {
    Column(
        Modifier
            .width(360.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Achter)
            .background(Brush.radialGradient(listOf(Gloed1, Color.Transparent), center = Offset(0f, 0f), radius = 720f))
            .background(Brush.radialGradient(listOf(Gloed2, Color.Transparent), center = Offset(1080f, 400f), radius = 660f))
            .background(Brush.radialGradient(listOf(Gloed3, Color.Transparent), center = Offset(0f, 2400f), radius = 630f))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Kopje("TWEEDE DIVISIE POULE")
            Text("Ronde ${d.r}", color = Wit, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Text(
                d.datum + if (d.klaar) "" else " · nog niet alle uitslagen bekend",
                color = Mut,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        // winnaar
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Paneel).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Goud), contentAlignment = Alignment.Center) {
                Text("1", color = Achter, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Kopje(if (d.winnaars.size > 1) "RONDEWINNAARS" else "RONDEWINNAAR")
                Text(
                    if (d.winnaars.isEmpty()) "–" else enLijst(d.winnaars.map { state.naam(it) }),
                    color = Wit,
                    fontSize = if (d.winnaars.size > 1) 19.sp else 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${d.top}", color = Goud, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("PUNTEN", color = Mut, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        // balken
        val mx = maxOf(1, d.rijen.maxOfOrNull { it.pts } ?: 1)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Kopje("PUNTEN DEZE RONDE")
            d.rijen.forEach { x ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        state.naam(x.p),
                        color = if (x.pts == d.top) Wit else Sub,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(70.dp),
                    )
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            Modifier
                                .fillMaxWidth(maxOf(0.01f, x.pts.toFloat() / mx * 0.76f))
                                .height(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (x.pts == d.top && x.pts > 0) Goud else Balk),
                        )
                        Text("${x.pts}", color = Wit, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Text(
                        if (x.exact > 0) "${x.exact}× exact" else "",
                        color = Goud,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(50.dp),
                    )
                }
            }
        }
        PaneelBlok(if (d.beste.size > 1) "BESTE VOORSPELLINGEN" else "BESTE VOORSPELLING") {
            if (d.beste.isEmpty()) Text("Nog niemand haalde punten", color = Sub)
            d.beste.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider(color = Wit.copy(alpha = 0.12f))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(enLijst(g.namen), color = Goud, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("${g.score} bij ${g.wedstrijd}", color = Wit, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${g.pts} punten: ${g.waarom}" + if (g.namen.size == 1) " · als enige" else "",
                        color = Mut,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            val p = d.beste.firstOrNull()?.pts
            if (d.meerBeste > 0 && p != null) {
                Text(
                    "en nog ${d.meerBeste} ${if (d.meerBeste == 1) "wedstrijd" else "wedstrijden"} met $p punten",
                    color = Mut,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        PaneelBlok(if (d.stijgers.size > 1) "STIJGERS" else "STIJGER") {
            if (d.stijgers.isEmpty()) {
                Text("Niemand steeg deze ronde", color = Sub)
            } else {
                Text(enLijst(d.stijgers.map { state.naam(it.p) }), color = Groen, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val pl = "+${d.stijging} ${if (d.stijging == 1) "plek" else "plekken"}"
                Text(
                    if (d.stijgers.size == 1) {
                        "van plek ${d.stijgers[0].van} naar ${d.stijgers[0].naar} ($pl)"
                    } else {
                        "$pl: " + d.stijgers.joinToString(", ") { "${state.naam(it.p)} ${it.van} → ${it.naar}" }
                    },
                    color = Sub,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Kopje("KLASSEMENT NA RONDE ${d.r}")
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                d.stand.forEachIndexed { i, x ->
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (i == 0) Blauw else Paneel)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "${x.rank}. ${state.naam(x.p)}",
                            color = Wit,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("${x.pts} pt", color = Wit, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text(
            "Gemaakt met de poule-app",
            color = Mut,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun Kopje(t: String) {
    Text(t, color = Mut, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
}

@Composable
private fun PaneelBlok(titel: String, inhoud: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Paneel).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Kopje(titel)
        inhoud()
    }
}
