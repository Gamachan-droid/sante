package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.DetailJour
import fr.perso.sante.data.JourStat
import fr.perso.sante.data.Mesure
import fr.perso.sante.data.PhaseNuit
import fr.perso.sante.data.Vue
import fr.perso.sante.ui.Ecran
import fr.perso.sante.ui.EtatHisto
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Etiquette
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.entete
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.heures
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- Identité de chaque tuile

private val Mesure.titre get() = when (this) {
    Mesure.FC -> tx("Fréquence cardiaque", "Heart rate")
    Mesure.SOMMEIL -> tx("Sommeil", "Sleep")
    Mesure.PAS -> tx("Pas", "Steps")
    Mesure.INTENSITE -> tx("Intensité", "Intensity")
    Mesure.ACTIVITE -> tx("Durée d'activité", "Active time")
    Mesure.DISTANCE -> "Distance"
    Mesure.POIDS -> tx("Poids", "Weight")
}

private val Mesure.couleur get() = when (this) {
    Mesure.FC -> Acier.Coeur
    Mesure.SOMMEIL -> Acier.Violet
    Mesure.PAS -> Acier.Vert
    Mesure.INTENSITE -> Acier.Jaune
    Mesure.ACTIVITE -> Acier.Orange
    Mesure.DISTANCE -> Acier.Orange
    Mesure.POIDS -> Acier.Cyan
}

private val Mesure.picto get() = when (this) {
    Mesure.FC -> Picto.COEUR
    Mesure.SOMMEIL -> Picto.LUNE
    Mesure.PAS -> Picto.PAS
    Mesure.INTENSITE -> Picto.ECLAIR
    Mesure.ACTIVITE -> Picto.CHRONO
    Mesure.DISTANCE -> Picto.REPERE
    Mesure.POIDS -> Picto.BALANCE
}

/** Les mesures qui s'additionnent (on affiche un total) plutôt que de se moyenner. */
private val Mesure.cumulable get() = this == Mesure.PAS || this == Mesure.DISTANCE || this == Mesure.INTENSITE || this == Mesure.ACTIVITE

private fun Mesure.format(v: Double): String = when (this) {
    Mesure.FC -> "${v.toInt()} bpm"
    Mesure.SOMMEIL -> Duration.ofMinutes((v * 60).toLong()).heures()
    Mesure.PAS -> v.toLong().milliers()
    Mesure.INTENSITE -> "${v.toInt()} min"
    Mesure.ACTIVITE -> v.toInt().let { if (it < 60) "$it min" else "${it / 60} h ${"%02d".format(it % 60)}" }
    Mesure.DISTANCE -> "${v.fr(1)} km"
    Mesure.POIDS -> "${v.fr(1)} kg"
}

private val FR: Locale get() = fr.perso.sante.ui.Langue.locale
private fun LocalDate.jourCourt() = DateTimeFormatter.ofPattern("EEE d MMM", FR).format(this)
private fun LocalDate.jourMois() = DateTimeFormatter.ofPattern("d MMM", FR).format(this)

// ---------------------------------------------------------------- Écran

@Composable
fun HistoriqueScreen(
    h: EtatHisto,
    onVue: (Vue) -> Unit,
    onDecaler: (Int) -> Unit,
    onJour: (LocalDate) -> Unit,
    retour: Ecran,
    onRetour: () -> Unit,
) {
    val m = h.mesure
    val c = m.couleur
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(if (retour == Ecran.TENDANCES) tx("Tendances", "Trends") else tx("Jour", "Today"), Acier.GlaceDouce, taille = 13)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            EnTete(tx("HISTORIQUE", "HISTORY"), m.titre, Modifier.weight(1f))
            Icone(m.picto, c, 28.dp, Modifier.padding(bottom = 8.dp))
        }

        SelecteurVue(h.vue, c, onVue)
        Navigateur(h, c, onDecaler)

        if (h.chargement) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = c)
            }
            return@Column
        }

        if (h.vue == Vue.JOUR) {
            h.jour?.let { VueJour(m, it) }
        } else {
            h.plage?.let { VuePlage(m, h.vue, it, onJour) }
        }
    }
}

@Composable
private fun SelecteurVue(actuelle: Vue, c: Color, onVue: (Vue) -> Unit) {
    val forme = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(forme).background(Acier.Carte).border(1.dp, Acier.Bord, forme).padding(4.dp),
    ) {
        Vue.entries.forEach { v ->
            val choisi = v == actuelle
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (choisi) c.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onVue(v) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    v.libelle,
                    style = TextStyle(
                        fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        color = if (choisi) Acier.Texte else Acier.Secondaire,
                    ),
                )
            }
        }
    }
}

/** ‹ période › : flèches pour reculer ou avancer d'un jour, d'une semaine ou d'un mois. */
@Composable
private fun Navigateur(h: EtatHisto, c: Color, onDecaler: (Int) -> Unit) {
    val libelle = if (h.vue == Vue.JOUR) {
        if (h.date == LocalDate.now()) tx("Aujourd'hui", "Today") else h.date.entete().lowercase().replaceFirstChar { it.uppercase() }
    } else {
        "${h.date.minusDays(h.vue.jours - 1).jourMois()} – ${h.date.jourMois()}"
    }
    val peutAvancer = h.date < LocalDate.now()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Fleche("‹", c, true) { onDecaler(-1) }
        Text(
            libelle, Modifier.weight(1f),
            style = TextStyle(fontSize = 15.sp, color = Acier.Texte, textAlign = TextAlign.Center),
        )
        Fleche("›", c, peutAvancer) { onDecaler(1) }
    }
}

@Composable
private fun Fleche(t: String, c: Color, actif: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(22.dp))
            .background(if (actif) c.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(enabled = actif, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(t, style = TextStyle(fontSize = 24.sp, color = if (actif) c else Acier.Piste))
    }
}

// ---------------------------------------------------------------- Vue Jour

@Composable
private fun VueJour(m: Mesure, d: DetailJour) {
    val c = m.couleur
    when (m) {
        Mesure.FC -> Carte(accent = c) {
            if (d.courbe.size < 2) Vide(tx("Pas de mesure de FC ce jour-là", "No HR readings that day"))
            else {
                CourbeJour(d.courbe, d.resume.firstOrNull { it.first == tx("Repos", "Resting") }?.second?.substringBefore(" ")?.toFloatOrNull())
                AxeHeures()
            }
        }
        Mesure.SOMMEIL -> Carte(accent = c) {
            val n = d.nuit
            if (n == null || d.phases.isEmpty()) {
                Vide(tx("Pas de nuit terminée ce jour-là", "No completed night that day"))
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Valeur(n.asleep.heures(), taille = 32, modifier = Modifier.weight(1f))
                    Petit("${n.start.heure()} → ${n.end.heure()}")
                }
                Hypnogramme(d.phases, Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Phase(Acier.VioletProfond, tx("Profond", "Deep"), n.deep.heures())
                    Phase(Acier.Glace, tx("Léger", "Light"), n.light.heures())
                    Phase(Acier.Violet, tx("Paradoxal", "REM"), n.rem.heures())
                    Phase(Acier.Orange, tx("Éveil", "Awake"), "${n.awake.toMinutes()} min")
                }
            }
        }
        Mesure.PAS, Mesure.DISTANCE, Mesure.INTENSITE, Mesure.ACTIVITE -> Carte(accent = c) {
            if (d.parHeure.all { it == 0.0 }) Vide(tx("Rien d'enregistré ce jour-là", "Nothing recorded that day"))
            else {
                BarresHeures(d.parHeure, c)
                AxeHeures()
            }
        }
        Mesure.POIDS -> {
            if (d.pesees.isEmpty()) {
                Carte(accent = c) { Vide(tx("Pas de pesée ce jour-là", "No weigh-in that day")) }
            } else {
                Carte(accent = c, padding = 0.dp) {
                    d.pesees.forEachIndexed { i, p ->
                        if (i > 0) Separateur()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Petit(p.time.heure(), Acier.TexteDoux, Modifier.width(56.dp), taille = 13)
                            Text("${p.weightKg.fr(1)} kg", Modifier.weight(1f), style = TextStyle(fontSize = 16.sp, color = Acier.Texte))
                            p.fatPercent?.let { Petit(tx("MG ${it.fr(1)} %", "BF ${it.fr(1)}%")) }
                        }
                    }
                }
            }
            d.composition?.let {
                Etiquette(if (d.pesees.isEmpty()) tx("Dernière composition connue", "Latest known composition") else tx("Composition", "Body composition"), Modifier.padding(top = 4.dp))
                CompositionDetail(it, accent = c)
            }
        }
    }
    if (d.resume.isNotEmpty()) Resume(d.resume, c)
}

@Composable
private fun Vide(t: String) {
    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { Petit(t) }
}

@Composable
private fun Separateur() = Box(Modifier.fillMaxWidth().height(1.dp).background(Acier.Piste))

@Composable
private fun Resume(lignes: List<Pair<String, String>>, c: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        lignes.forEach { (nom, v) ->
            Carte(Modifier.weight(1f), rayon = 16.dp, padding = 12.dp) {
                Petit(nom, taille = 11)
                Text(v, modifier = Modifier.padding(top = 4.dp), style = TextStyle(fontSize = 16.sp, color = c, fontWeight = FontWeight.Medium))
            }
        }
    }
}

/** 24 barres, une par heure. */
@Composable
private fun BarresHeures(v: List<Double>, c: Color) {
    Canvas(Modifier.fillMaxWidth().height(140.dp)) {
        val max = (v.maxOrNull() ?: 0.0).coerceAtLeast(1e-6)
        val pas = size.width / 24
        val l = pas * 0.62f
        listOf(6, 12, 18).forEach { hh ->
            drawLine(Acier.Piste, Offset(hh * pas, 0f), Offset(hh * pas, size.height), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
        }
        v.forEachIndexed { i, x ->
            if (x <= 0) return@forEachIndexed
            val h = (x / max * size.height).toFloat()
            drawRoundRect(
                c.copy(alpha = 0.35f + 0.65f * (x / max).toFloat()),
                topLeft = Offset(i * pas + (pas - l) / 2, size.height - h),
                size = Size(l, h),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/** Hypnogramme : une ligne par phase, de l'éveil (en haut) au sommeil profond (en bas). */
@Composable
private fun Hypnogramme(phases: List<PhaseNuit>, modifier: Modifier = Modifier) {
    val debut = phases.first().debut
    val fin = phases.maxOf { it.fin }
    val total = Duration.between(debut, fin).seconds.coerceAtLeast(1).toFloat()
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            // Ordre des lignes : éveil, paradoxal, léger, profond
            val ligne = mapOf(0 to 0, 3 to 1, 1 to 2, 2 to 3)
            val couleur = mapOf(0 to Acier.Orange, 3 to Acier.Violet, 1 to Acier.Glace, 2 to Acier.VioletProfond)
            val hl = size.height / 4
            (0..3).forEach { r ->
                drawLine(Acier.Piste, Offset(0f, hl * r + hl / 2), Offset(size.width, hl * r + hl / 2), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)))
            }
            phases.forEach { p ->
                val x0 = Duration.between(debut, p.debut).seconds / total * size.width
                val x1 = Duration.between(debut, p.fin).seconds / total * size.width
                val r = ligne[p.type] ?: 2
                drawRoundRect(
                    couleur[p.type] ?: Acier.Glace,
                    topLeft = Offset(x0, hl * r + hl * 0.15f),
                    size = Size((x1 - x0).coerceAtLeast(1.5f), hl * 0.7f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Petit(debut.heure(), taille = 10, modifier = Modifier.weight(1f))
            Petit(fin.heure(), taille = 10)
        }
    }
}

// ---------------------------------------------------------------- Vues Semaine et Mois

@Composable
private fun VuePlage(m: Mesure, vue: Vue, jours: List<JourStat>, onJour: (LocalDate) -> Unit) {
    val c = m.couleur
    val valeurs = jours.mapNotNull { it.valeur }.filter { it > 0 || m == Mesure.FC }
    Carte(accent = c) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            if (valeurs.isEmpty()) {
                Petit(tx("Aucune donnée sur la période", "No data for this period"))
            } else {
                Column(Modifier.weight(1f)) {
                    Petit(if (m.cumulable) tx("Total", "Total") else tx("Moyenne", "Average"), taille = 11)
                    Valeur(m.format(if (m.cumulable) valeurs.sum() else valeurs.average()), taille = 28)
                }
                if (m.cumulable) Column(horizontalAlignment = Alignment.End) {
                    Petit(tx("Moyenne / jour", "Average / day"), taille = 11)
                    Text(m.format(valeurs.sum() / jours.size), style = TextStyle(fontSize = 16.sp, color = c))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        when (m) {
            Mesure.FC -> GraphiqueFc(jours)
            Mesure.POIDS -> GraphiquePoids(jours)
            else -> GraphiqueBarres(m, jours)
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Petit(jours.first().date.jourMois(), taille = 10, modifier = Modifier.weight(1f))
            Petit(jours.last().date.jourMois(), taille = 10)
        }
        if (m == Mesure.FC) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Petit(tx("— repos", "— resting"), Acier.Coeur, taille = 11)
            Petit(tx("▮ min–max du jour", "▮ daily min–max"), Acier.CoeurDoux, taille = 11)
        }
        if (m == Mesure.POIDS) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Petit(tx("— poids", "— weight"), Acier.Cyan, taille = 11)
            Petit(tx("- - masse grasse", "- - body fat"), Acier.Bleu, taille = 11)
        }
    }

    // Liste des jours, du plus récent au plus ancien
    Etiquette(if (vue == Vue.SEMAINE) tx("Jour par jour", "Day by day") else tx("Les 30 derniers jours", "The last 30 days"), Modifier.padding(top = 4.dp))
    Carte(rayon = 18.dp, padding = 0.dp) {
        jours.reversed().forEachIndexed { i, j ->
            if (i > 0) Separateur()
            LigneJour(m, j) { onJour(j.date) }
        }
    }
}

@Composable
private fun LigneJour(m: Mesure, j: JourStat, onClick: () -> Unit) {
    val v = j.valeur?.takeIf { it > 0 || m == Mesure.FC }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (j.date == LocalDate.now()) tx("Aujourd'hui", "Today") else j.date.jourCourt().replaceFirstChar { it.uppercase() },
                style = TextStyle(fontSize = 14.sp, color = Acier.Texte),
            )
            val detail = when (m) {
                Mesure.FC -> if (j.bas != null && j.haut != null) "min ${j.bas.toInt()} · max ${j.haut.toInt()}" else null
                Mesure.POIDS -> j.haut?.let { tx("MG ${it.fr(1)} %", "BF ${it.fr(1)}%") }
                else -> j.detail
            }
            detail?.let { Petit(it, taille = 11) }
        }
        Text(
            v?.let { m.format(it) } ?: "–",
            style = TextStyle(fontSize = 15.sp, color = if (v != null) m.couleur else Acier.Secondaire, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.width(8.dp))
        Text("›", style = TextStyle(fontSize = 18.sp, color = Acier.Secondaire))
    }
}

/** Barres par jour (pas, distance, intensité) ou barres empilées par phase (sommeil). */
@Composable
private fun GraphiqueBarres(m: Mesure, jours: List<JourStat>) {
    val c = m.couleur
    val objectif = when (m) {
        Mesure.PAS -> Reglages.OBJECTIF_PAS_FIXE.toDouble()
        Mesure.DISTANCE -> Reglages.OBJECTIF_DISTANCE_KM
        Mesure.ACTIVITE -> Reglages.OBJECTIF_ACTIVITE_FIXE.toDouble()
        Mesure.SOMMEIL -> 8.0
        else -> null
    }
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val max = maxOf(jours.maxOf { it.valeur ?: 0.0 }, objectif ?: 0.0, 1e-6) * 1.08
        val pas = size.width / jours.size
        val l = (pas * 0.62f).coerceAtMost(22.dp.toPx())
        objectif?.let {
            val y = (size.height * (1 - it / max)).toFloat()
            drawLine(c.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
        jours.forEachIndexed { i, j ->
            val v = j.valeur ?: return@forEachIndexed
            if (v <= 0) return@forEachIndexed
            val x = i * pas + (pas - l) / 2
            val h = (v / max * size.height).toFloat()
            val seg = j.segments
            if (m == Mesure.SOMMEIL && seg != null && seg.sum() > 0) {
                // Empilement : profond en bas, puis léger, paradoxal, éveil en haut
                val couleurs = listOf(Acier.VioletProfond, Acier.Glace, Acier.Violet, Acier.Orange)
                val totalSeg = seg.sum()
                val hTotal = h * (totalSeg / (v * 60).toFloat()).coerceIn(0.5f, 1.5f)
                var y = size.height
                seg.forEachIndexed { k, s ->
                    val hs = hTotal * s / totalSeg
                    drawRect(couleurs[k], topLeft = Offset(x, y - hs), size = Size(l, hs))
                    y -= hs
                }
            } else {
                drawRoundRect(
                    if (j.date == LocalDate.now()) c else c.copy(alpha = 0.7f),
                    topLeft = Offset(x, size.height - h),
                    size = Size(l, h),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }
        }
    }
}

/** FC au repos (ligne) et amplitude min–max de chaque jour (barre verticale). */
@Composable
private fun GraphiqueFc(jours: List<JourStat>) {
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val tout = jours.flatMap { listOfNotNull(it.valeur, it.bas, it.haut) }
        if (tout.isEmpty()) return@Canvas
        val min = tout.min() - 5
        val max = tout.max() + 5
        val pas = size.width / jours.size
        fun y(v: Double) = (size.height * (1 - (v - min) / (max - min))).toFloat()
        val l = (pas * 0.36f).coerceIn(3.dp.toPx(), 10.dp.toPx())
        jours.forEachIndexed { i, j ->
            if (j.bas != null && j.haut != null) {
                drawRoundRect(
                    Acier.CoeurDoux.copy(alpha = 0.28f),
                    topLeft = Offset(i * pas + (pas - l) / 2, y(j.haut)),
                    size = Size(l, y(j.bas) - y(j.haut)),
                    cornerRadius = CornerRadius(l / 2),
                )
            }
        }
        val pts = jours.mapIndexedNotNull { i, j -> j.valeur?.let { Offset(i * pas + pas / 2, y(it)) } }
        if (pts.isEmpty()) return@Canvas
        val path = Path().apply { pts.forEachIndexed { k, o -> if (k == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
        drawPath(path, Acier.Coeur, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        pts.forEach { drawCircle(Acier.Coeur, 3.dp.toPx(), it) }
    }
}

/** Poids (trait plein) et masse grasse (tirets), chacun sur sa propre échelle. */
@Composable
private fun GraphiquePoids(jours: List<JourStat>) {
    Canvas(Modifier.fillMaxWidth().height(150.dp)) {
        val pas = size.width / jours.size
        fun trace(valeurs: List<Pair<Int, Double>>, c: Color, tirets: Boolean, haut: Float, bas: Float) {
            if (valeurs.isEmpty()) return
            val mn = valeurs.minOf { it.second }
            val mx = valeurs.maxOf { it.second }.let { if (it - mn < 0.5) mn + 0.5 else it }
            val pts = valeurs.map { (i, v) ->
                Offset(i * pas + pas / 2, size.height * (haut + (bas - haut) * (1 - ((v - mn) / (mx - mn)).toFloat())))
            }
            val path = Path().apply { pts.forEachIndexed { k, o -> if (k == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
            drawPath(
                path, c,
                style = Stroke(2.dp.toPx(), join = StrokeJoin.Round,
                    pathEffect = if (tirets) PathEffect.dashPathEffect(floatArrayOf(10f, 8f)) else null),
            )
            pts.forEach { drawCircle(c, 3.dp.toPx(), it) }
        }
        trace(jours.mapIndexedNotNull { i, j -> j.valeur?.let { i to it } }, Acier.Cyan, false, 0.05f, 0.6f)
        trace(jours.mapIndexedNotNull { i, j -> j.haut?.let { i to it } }, Acier.Bleu, true, 0.5f, 0.95f)
    }
}
