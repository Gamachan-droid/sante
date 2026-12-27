package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Workout
import fr.perso.sante.ui.DetailSeance
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.allure
import fr.perso.sante.ui.cadence
import fr.perso.sante.ui.charge
import fr.perso.sante.ui.chrono
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Etiquette
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.couleurSport
import fr.perso.sante.ui.estAPied
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.jourRelatif
import fr.perso.sante.ui.libelleCharge
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.mmss
import fr.perso.sante.ui.nomSport
import fr.perso.sante.ui.pictoSport
import fr.perso.sante.ui.secondesParKm
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import fr.perso.sante.ui.vitesseKmh
import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

@Composable
fun SeanceDetailScreen(
    d: DetailSeance,
    onAutoriserPlus: () -> Unit,
    onAutoriserTrace: (String) -> Unit,
    onRetour: () -> Unit,
) {
    val s = d.seance
    val x = d.extras
    val couleur = couleurSport(s.type)
    val charge = d.zones?.charge()?.takeIf { it > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Séances", "Workouts"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(
            "${s.start.jourRelatif().uppercase()} · ${s.start.heure()} → ${s.end.heure()}",
            nomSport(s.type, s.title),
        )

        // Chiffres clés : seuls ceux qui existent pour cette séance
        Carte(relief = true, accent = couleur) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PastilleSport(pictoSport(s.type))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Valeur(s.duration.chrono(), taille = 34)
                    Petit(tx("durée", "duration"), taille = 11)
                }
                charge?.let { c ->
                    Column(horizontalAlignment = Alignment.End) {
                        Valeur("$c", taille = 26)
                        Petit(tx("charge ${libelleCharge(c)}", "${libelleCharge(c)} load"), couleur, taille = 11)
                    }
                }
            }
            chiffresCles(d).chunked(3).forEach { ligne ->
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    ligne.forEach { (v, u, l) -> Chiffre(v, u, l, Modifier.weight(1f)) }
                    repeat(3 - ligne.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            s.notes?.let { Petit("« $it »", Acier.TexteDoux, Modifier.padding(top = 12.dp), taille = 12) }
        }

        // Comparaison avec la séance précédente du même sport
        d.precedente?.let { p -> CarteComparaison(s, p) }

        // Récupération après l'effort
        d.recup?.let { r ->
            val b1 = r.baisse1
            val (avis, coul) = when {
                b1 == null -> tx("à 2 minutes seulement", "at 2 minutes only") to Acier.Glace
                b1 >= 20 -> tx("très bonne", "very good") to Acier.Vert
                b1 >= 12 -> tx("correcte", "decent") to Acier.Glace
                else -> tx("faible : fatigue ou effort très intense", "weak: tiredness or a very hard effort") to Acier.Orange
            }
            Carte(relief = true, padding = 14.dp, accent = coul) {
                Etiquette(tx("Récupération après l'effort", "Post-workout recovery"))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Chiffre(r.baisse1?.let { "−$it" } ?: "–", null, tx("bpm en 1 min", "bpm in 1 min"), Modifier.weight(1f))
                    Chiffre(r.baisse2?.let { "−$it" } ?: "–", null, tx("bpm en 2 min", "bpm in 2 min"), Modifier.weight(1f))
                    Chiffre("${r.fcFin}", null, tx("FC à la fin", "HR at the end"), Modifier.weight(1f))
                }
                Petit(tx("Récupération $avis", "Recovery $avis"), coul, Modifier.padding(top = 8.dp), taille = 12)
            }
        }

        // Courbe de FC, avec les zones en fond
        Carte(relief = true, padding = 14.dp) {
            Etiquette(tx("Fréquence cardiaque", "Heart rate"))
            val fc = d.fc
            when {
                fc == null -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Acier.Glace)
                }
                fc.size < 2 -> Petit(tx("Pas de mesure de FC pour cette séance.", "No HR readings for this workout."), modifier = Modifier.padding(top = 8.dp))
                else -> {
                    CourbeFc(fc.map { Duration.between(s.start, it.first).seconds.toFloat() to it.second.toFloat() },
                        s.duration.seconds.toFloat())
                    AxeTemps(s)
                    Petit(tx("${fc.size} mesures · en fond, les zones 1 à 5", "${fc.size} readings · zones 1 to 5 in the background"),
                        taille = 11, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }

        // Zones
        d.zones?.zones?.takeIf { z -> z.any { !it.isZero } }?.let { z ->
            Carte(relief = true, padding = 14.dp) {
                Etiquette(tx("Zones · FC max ${Reglages.FC_MAX}", "Zones · max HR ${Reglages.FC_MAX}"))
                val total = z.sumOf { it.seconds }.coerceAtLeast(1L)
                val bornes = listOf("< 60 %", "60–70 %", "70–80 %", "80–90 %", "> 90 %")
                z.forEachIndexed { i, dz ->
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Petit("Z${i + 1}", Acier.Texte, Modifier.width(28.dp), taille = 13)
                        Box(Modifier.weight(1f).height(10.dp)) {
                            Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                                drawRoundRect(Acier.Piste, cornerRadius = CornerRadius(5.dp.toPx()))
                                drawRoundRect(
                                    COULEURS_ZONES[i],
                                    size = Size(size.width * dz.seconds / total, size.height),
                                    cornerRadius = CornerRadius(5.dp.toPx()),
                                )
                            }
                        }
                        Petit("${dz.toMinutes()} min", Acier.TexteDoux, Modifier.width(64.dp).padding(start = 10.dp), taille = 12)
                        Petit(bornes[i], modifier = Modifier.width(62.dp), taille = 11)
                    }
                }
                charge?.let { c ->
                    Petit(
                        tx("Charge $c (${libelleCharge(c)}) : minutes en zone 1 × 1, zone 2 × 2… jusqu'à zone 5 × 5. Une heure tranquille en zone 2 donne environ 120.",
                            "Load $c (${libelleCharge(c)}): minutes in zone 1 × 1, zone 2 × 2… up to zone 5 × 5. An easy hour in zone 2 gives about 120."),
                        modifier = Modifier.padding(top = 12.dp), taille = 11,
                    )
                }
            }
        }

        // Tracé GPS
        val idSeance = s.id
        if (x != null && x.trace.size >= 2) {
            Carte(relief = true, padding = 14.dp) {
                Etiquette(tx("Parcours", "Route"))
                Trace(x.trace.map { it.first to it.second }, couleur)
                val alt = x.trace.mapNotNull { it.third }
                if (alt.size >= 2) {
                    Petit(
                        tx("Altitude de ${alt.min().roundToInt()} à ${alt.max().roundToInt()} m", "Altitude from ${alt.min().roundToInt()} to ${alt.max().roundToInt()} m"),
                        modifier = Modifier.padding(top = 10.dp), taille = 11,
                    )
                    CourbeSimple(alt.mapIndexed { i, a -> i.toFloat() to a.toFloat() }, Acier.Vert, hauteur = 70)
                }
            }
        } else if (x?.traceAAutoriser == true && idSeance != null) {
            Carte(padding = 14.dp, onClick = { onAutoriserTrace(idSeance) }) {
                Etiquette(tx("Parcours", "Route"))
                Petit(
                    tx("Cette séance a un tracé GPS. Touche ici pour autoriser Santé à l'afficher.", "This workout has a GPS route. Tap here to let Santé show it."),
                    Acier.TexteDoux, Modifier.padding(top = 6.dp),
                )
            }
        }

        // Courbes fines : vitesse, puissance, cadence
        if (x != null) {
            if (x.vitesse.size >= 2) {
                Carte(relief = true, padding = 14.dp) {
                    Etiquette(if (s.estAPied()) tx("Allure", "Pace") else tx("Vitesse", "Speed"))
                    CourbeSimple(
                        x.vitesse.map { Duration.between(s.start, it.first).seconds.toFloat() to (it.second * 3.6).toFloat() },
                        couleur, dureeS = s.duration.seconds.toFloat(),
                    )
                    AxeTemps(s)
                    val v = x.vitesse.map { it.second * 3.6 }
                    val vMax = v.max().coerceAtLeast(0.1)
                    Petit(
                        if (s.estAPied()) tx("Plus rapide : ${mmss(3600 / vMax)} /km · courbe en km/h", "Fastest: ${mmss(3600 / vMax)} /km · curve in km/h")
                        else tx("Moyenne ${v.average().fr(1)} km/h · max ${vMax.fr(1)} km/h", "Average ${v.average().fr(1)} km/h · max ${vMax.fr(1)} km/h"),
                        taille = 11, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (x.puissance.size >= 2) {
                Carte(relief = true, padding = 14.dp) {
                    Etiquette(tx("Puissance", "Power"))
                    CourbeSimple(
                        x.puissance.map { Duration.between(s.start, it.first).seconds.toFloat() to it.second.toFloat() },
                        Acier.Jaune, dureeS = s.duration.seconds.toFloat(),
                    )
                    AxeTemps(s)
                }
            }
            if (x.cadence.size >= 2) {
                Carte(relief = true, padding = 14.dp) {
                    Etiquette(tx("Cadence", "Cadence"))
                    CourbeSimple(
                        x.cadence.map { Duration.between(s.start, it.first).seconds.toFloat() to it.second.toFloat() },
                        Acier.Cyan, dureeS = s.duration.seconds.toFloat(),
                    )
                    AxeTemps(s)
                    val moy = x.cadence.map { it.second }.average().roundToInt()
                    Petit(
                        if (x.cadenceVelo) tx("Moyenne $moy tr/min", "Average $moy rpm") else tx("Moyenne $moy pas/min", "Average $moy steps/min"),
                        taille = 11, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        // Tours
        if (s.tours.size > 1) {
            Carte(relief = true, padding = 14.dp) {
                Etiquette(tx("Tours · ${s.tours.size}", "Laps · ${s.tours.size}"))
                val plusRapide = s.tours.filter { (it.distanceM ?: 0.0) > 50 }
                    .minByOrNull { it.duree.seconds / (it.distanceM ?: 1.0) }
                s.tours.forEachIndexed { i, t ->
                    val km = t.distanceM?.takeIf { it > 0 }
                    LigneTableau(
                        "${i + 1}",
                        t.duree.chrono(),
                        km?.let { "${(it / 1000).fr(2)} km" } ?: "",
                        km?.takeIf { s.estAPied() && it > 50 }?.let { "${mmss(t.duree.seconds / (it / 1000))} /km" } ?: "",
                        t == plusRapide,
                        couleur,
                    )
                }
            }
        }

        // Séries (renforcement, fractionné…)
        if (s.series.isNotEmpty()) {
            Carte(relief = true, padding = 14.dp) {
                Etiquette(tx("Séries · ${s.series.size}", "Sets · ${s.series.size}"))
                s.series.forEachIndexed { i, se ->
                    LigneTableau(
                        "${i + 1}",
                        se.duree.chrono(),
                        se.repetitions.takeIf { it > 0 }?.let { tx("$it rép.", "$it reps") } ?: "",
                        "",
                        false,
                        couleur,
                    )
                }
            }
        }

        // Plus de données : autorisation facultative
        if (x != null && !x.autorises) {
            Carte(pointille = true, padding = 14.dp, onClick = onAutoriserPlus) {
                Etiquette(tx("Plus de détails", "More details"), couleur = Acier.Glace)
                Petit(
                    tx("Autorise la lecture de la vitesse, du dénivelé, de la puissance, de la cadence et du tracé GPS pour voir tout ce que ta montre enregistre. C'est facultatif.",
                        "Allow reading speed, elevation, power, cadence and GPS route to see everything your watch records. It's optional."),
                    Acier.TexteDoux, Modifier.padding(top = 6.dp),
                )
            }
        }

        s.source?.let {
            Petit(tx("Enregistrée par $it", "Recorded by $it"), taille = 11, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        }
    }
}

private val COULEURS_ZONES = listOf(Acier.BleuProfond, Acier.BleuMoyen, Acier.Glace, Acier.CoeurDoux, Acier.Coeur)

/** Valeur, unité et légende des chiffres clés présents pour cette séance. */
private fun chiffresCles(d: DetailSeance): List<Triple<String, String?, String>> {
    val s = d.seance
    val x = d.extras
    val l = mutableListOf<Triple<String, String?, String>>()
    s.distanceM?.let { l += Triple((it / 1000).fr(2), "km", tx("distance", "distance")) }
    s.allure()?.let { a -> l += Triple(a.substringBefore(" "), a.substringAfter(" "), tx("allure moy.", "avg pace")) }
    s.vitesseKmh()?.let { l += Triple(it.fr(1), "km/h", tx("vitesse moy.", "avg speed")) }
    s.avgHr?.let { l += Triple("$it", "bpm", tx("FC moy.", "avg HR")) }
    s.maxHr?.let { l += Triple("$it", "bpm", tx("FC max", "max HR")) }
    s.calories?.let { l += Triple("${it.roundToInt()}", "kcal", tx("calories actives", "active calories")) }
    s.pas?.let { l += Triple(it.milliers(), null, tx("pas", "steps")) }
    val cad = x?.cadence?.takeIf { it.isNotEmpty() }?.map { it.second }?.average()?.roundToInt()?.toLong() ?: s.cadence()
    cad?.let { l += Triple("$it", if (x?.cadenceVelo == true) tx("tr/min", "rpm") else tx("pas/min", "spm"), tx("cadence", "cadence")) }
    x?.deniveleM?.let { l += Triple("${it.roundToInt()}", "m", tx("dénivelé +", "elevation gain")) }
    x?.puissance?.takeIf { it.isNotEmpty() }?.let { p ->
        l += Triple("${p.map { it.second }.average().roundToInt()}", "W", tx("puissance moy.", "avg power"))
        l += Triple("${p.maxOf { it.second }.roundToInt()}", "W", tx("puissance max", "max power"))
    }
    x?.vitesse?.takeIf { it.isNotEmpty() && !s.estAPied() }?.let { v ->
        l += Triple((v.maxOf { it.second } * 3.6).fr(1), "km/h", tx("vitesse max", "max speed"))
    }
    return l
}

@Composable
private fun CarteComparaison(s: Workout, p: Workout) {
    Carte(relief = true, padding = 14.dp) {
        Etiquette(tx("Par rapport à la précédente · ${p.start.jourRelatif()}", "Compared with the previous one · ${p.start.jourRelatif()}"))
        fun signe(v: Double) = if (v >= 0) "+" else "−"
        val lignes = mutableListOf<Triple<String, String, Boolean>>()
        val dMin = (s.duration.toMinutes() - p.duration.toMinutes()).toDouble()
        lignes += Triple(tx("Durée", "Duration"), "${signe(dMin)}${abs(dMin).toInt()} min", false)
        val d1 = s.distanceM
        val d2 = p.distanceM
        if (d1 != null && d2 != null) {
            val dk = (d1 - d2) / 1000
            lignes += Triple(tx("Distance", "Distance"), "${signe(dk)}${abs(dk).fr(2)} km", false)
        }
        val a1 = s.secondesParKm()
        val a2 = p.secondesParKm()
        if (a1 != null && a2 != null) {
            val ds = a1 - a2
            lignes += Triple(tx("Allure", "Pace"), "${signe(ds)}${mmss(abs(ds))} /km", ds < -2)
        }
        val f1 = s.avgHr
        val f2 = p.avgHr
        if (f1 != null && f2 != null) {
            val dfc = (f1 - f2).toDouble()
            lignes += Triple(tx("FC moyenne", "Average HR"), "${signe(dfc)}${abs(dfc).toInt()} bpm", false)
        }
        val c1 = s.calories
        val c2 = p.calories
        if (c1 != null && c2 != null) {
            val dc = c1 - c2
            lignes += Triple(tx("Calories", "Calories"), "${signe(dc)}${abs(dc).roundToInt()} kcal", false)
        }
        lignes.forEach { (nom, ecart, mieux) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Petit(nom, Acier.TexteDoux, Modifier.weight(1f), taille = 13)
                Text(ecart, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (mieux) Acier.Vert else Acier.Texte))
            }
        }
        // Même allure (ou plus vite) avec une FC plus basse : la forme progresse.
        if (a1 != null && a2 != null && f1 != null && f2 != null && a1 <= a2 + 5 && f1 <= f2 - 3) {
            Petit(
                tx("Aussi vite ou plus vite avec un cœur plus calme : bon signe de forme.", "As fast or faster with a calmer heart: a good sign of fitness."),
                Acier.Vert, Modifier.padding(top = 10.dp), taille = 12,
            )
        }
    }
}

@Composable
private fun LigneTableau(n: String, a: String, b: String, c: String, fort: Boolean, couleur: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(26.dp).clip(RoundedCornerShape(8.dp)).background(if (fort) couleur.copy(alpha = 0.25f) else Acier.Piste)
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) { Petit(n, if (fort) couleur else Acier.TexteDoux, taille = 11) }
        Spacer(Modifier.width(10.dp))
        Petit(a, Acier.Texte, Modifier.weight(1f), taille = 13)
        Petit(b, Acier.TexteDoux, Modifier.weight(1f), taille = 13)
        Petit(c, if (fort) couleur else Acier.TexteDoux, Modifier.weight(1f), taille = 13)
    }
}

@Composable
private fun AxeTemps(s: Workout) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Petit(s.start.heure(), taille = 11)
        Spacer(Modifier.weight(1f))
        Petit(milieu(s.start, s.end).heure(), taille = 11)
        Spacer(Modifier.weight(1f))
        Petit(s.end.heure(), taille = 11)
    }
}

private fun milieu(a: Instant, b: Instant): Instant = a.plus(Duration.between(a, b).dividedBy(2))

@Composable
private fun Chiffre(v: String, unite: String?, legende: String, modifier: Modifier) {
    Column(modifier) {
        Valeur(v, unite, taille = 22)
        Petit(legende, taille = 11)
    }
}

/** Courbe de FC dans le temps, colorée du bleu (bas) au rouge (haut), zones en fond et FC moyenne en pointillés. */
@Composable
private fun CourbeFc(points: List<Pair<Float, Float>>, dureeS: Float) {
    Canvas(Modifier.fillMaxWidth().height(170.dp).padding(top = 10.dp)) {
        val min = (points.minOf { it.second } - 5).coerceAtLeast(40f)
        val max = points.maxOf { it.second } + 5
        fun y(v: Float) = size.height * (1 - (v - min) / (max - min))
        fun xy(p: Pair<Float, Float>) = Offset(p.first / dureeS.coerceAtLeast(1f) * size.width, y(p.second))
        // Bandes des zones : 60, 70, 80 et 90 % de la FC max
        val fcMax = Reglages.FC_MAX.toFloat()
        val seuils = listOf(0f, 0.6f, 0.7f, 0.8f, 0.9f, 2f).map { it * fcMax }
        for (i in 0 until 5) {
            val haut = y(seuils[i + 1].coerceAtMost(max)).coerceAtLeast(0f)
            val bas = y(seuils[i].coerceAtLeast(min)).coerceAtMost(size.height)
            if (bas > haut) drawRect(COULEURS_ZONES[i], Offset(0f, haut), Size(size.width, bas - haut), alpha = 0.10f)
        }
        val moy = points.map { it.second }.average().toFloat()
        val yMoy = y(moy)
        drawLine(Acier.Secondaire, Offset(0f, yMoy), Offset(size.width, yMoy), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)))
        val path = Path().apply {
            points.forEachIndexed { i, p -> val o = xy(p); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
        }
        val degrade = Brush.verticalGradient(listOf(Acier.Coeur, Acier.CoeurDoux, Acier.Glace, Acier.BleuMoyen))
        val aire = Path().apply {
            addPath(path)
            lineTo(xy(points.last()).x, size.height); lineTo(xy(points.first()).x, size.height); close()
        }
        drawPath(aire, degrade, alpha = 0.15f)
        drawPath(path, degrade, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** Courbe d'une seule couleur, légèrement lissée (moyenne glissante sur 5 points). */
@Composable
private fun CourbeSimple(points: List<Pair<Float, Float>>, couleur: Color, dureeS: Float? = null, hauteur: Int = 110) {
    val lisse = points.indices.map { i ->
        val de = (i - 2).coerceAtLeast(0)
        val a = (i + 2).coerceAtMost(points.lastIndex)
        points[i].first to points.subList(de, a + 1).map { it.second }.average().toFloat()
    }
    Canvas(Modifier.fillMaxWidth().height(hauteur.dp).padding(top = 8.dp)) {
        val min = lisse.minOf { it.second }
        val max = lisse.maxOf { it.second }.let { if (it - min < 1f) min + 1f else it }
        val x0 = if (dureeS != null) 0f else lisse.first().first
        val etendue = (dureeS ?: (lisse.last().first - x0)).coerceAtLeast(1f)
        fun xy(p: Pair<Float, Float>) = Offset(
            (p.first - x0) / etendue * size.width,
            size.height * 0.05f + size.height * 0.9f * (1 - (p.second - min) / (max - min)),
        )
        val path = Path().apply {
            lisse.forEachIndexed { i, p -> val o = xy(p); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
        }
        val aire = Path().apply {
            addPath(path)
            lineTo(xy(lisse.last()).x, size.height); lineTo(xy(lisse.first()).x, size.height); close()
        }
        drawPath(aire, Brush.verticalGradient(listOf(couleur.copy(alpha = 0.25f), Color.Transparent)))
        drawPath(path, couleur, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** Forme du parcours, sans fond de carte puisque l'appli n'a pas accès à Internet. Vert : départ, rouge : arrivée. */
@Composable
private fun Trace(points: List<Pair<Double, Double>>, couleur: Color) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.3f).padding(top = 10.dp)) {
        val k = cos(Math.toRadians(points.map { it.first }.average()))
        val xs = points.map { it.second * k }
        val ys = points.map { it.first }
        val xMin = xs.min()
        val yMin = ys.min()
        val etendue = maxOf(xs.max() - xMin, ys.max() - yMin).coerceAtLeast(1e-6)
        val echelle = minOf(size.width, size.height) * 0.9 / etendue
        val dx = (size.width - (xs.max() - xMin) * echelle) / 2
        val dy = (size.height - (ys.max() - yMin) * echelle) / 2
        fun o(i: Int) = Offset(
            ((xs[i] - xMin) * echelle + dx).toFloat(),
            (size.height - ((ys[i] - yMin) * echelle + dy)).toFloat(),
        )
        val path = Path().apply { points.indices.forEach { i -> val p = o(i); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(path, couleur.copy(alpha = 0.25f), style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, couleur, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Acier.Vert, 6.dp.toPx(), o(0))
        drawCircle(Acier.Coeur, 6.dp.toPx(), o(points.lastIndex))
    }
}
