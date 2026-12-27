package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Mesure
import fr.perso.sante.data.Periode
import fr.perso.sante.data.Point
import fr.perso.sante.data.ComparaisonAnnuelle
import fr.perso.sante.data.TendancesActivite
import fr.perso.sante.data.Trends
import fr.perso.sante.data.Vo2Mois
import fr.perso.sante.data.Calories
import fr.perso.sante.data.ScoreNuit
import fr.perso.sante.data.RegulariteSommeil
import fr.perso.sante.data.AgePhysio
import fr.perso.sante.data.SaisonRecup
import fr.perso.sante.data.TendanceMoment
import fr.perso.sante.data.penteSemaine
import fr.perso.sante.ui.components.Barres
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Courbes
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.GrilleTuiles
import fr.perso.sante.ui.components.Legende
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileDef
import fr.perso.sante.ui.components.Serie
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.court
import fr.perso.sante.ui.estimationPoids
import fr.perso.sante.ui.components.regression
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.LocalDate

@Composable
fun TendancesScreen(
    t: Trends,
    a: TendancesActivite?,
    annuel: ComparaisonAnnuelle?,
    vo2: List<Vo2Mois>?,
    calories: Calories?,
    scores: Map<LocalDate, ScoreNuit>?,
    regularite: RegulariteSommeil?,
    agePhysio: AgePhysio?,
    saison: SaisonRecup?,
    tendancesMoment: List<TendanceMoment>?,
    periode: Periode,
    onPeriode: (Periode) -> Unit,
    onTuile: (Mesure) -> Unit,
) {
    val fin = LocalDate.now()
    val debut = fin.minusDays(periode.jours - 1)
    val surtitre = when (periode) {
        Periode.SEMAINE -> tx("7 DERNIERS JOURS", "LAST 7 DAYS")
        Periode.MOIS -> tx("30 DERNIERS JOURS", "LAST 30 DAYS")
        Periode.ANNEE -> tx("12 DERNIERS MOIS · MOYENNES PAR SEMAINE", "LAST 12 MONTHS · WEEKLY AVERAGES")
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EnTete(surtitre, tx("Tendances", "Trends"))
        SelecteurPeriode(periode, onPeriode)

        GrilleTuiles(
            "tendances",
            listOfNotNull(
                TuileDef(
                    "moment", tx("Tendances du moment", "Current trends"), Picto.TENDANCES, Acier.Glace, large = true,
                    compacte = { m -> TendancesMomentCompact(tendancesMoment, m) },
                ) { m -> TuileTendancesMoment(tendancesMoment, m, onTuile) },
                TuileDef(
                    "poids", tx("Poids · masse grasse", "Weight · body fat"), Picto.BALANCE, Acier.Cyan, large = true,
                    compacte = { m -> PoidsCompact(t, debut, fin, m) { onTuile(Mesure.POIDS) } },
                ) { m ->
                    TuilePoidsT(t, periode, debut, fin, m) { onTuile(Mesure.POIDS) }
                },
                TuileDef(
                    "composition", tx("Composition", "Body composition"), Picto.BALANCE, Acier.Cyan, large = true,
                    compacte = { m -> CompositionCompact(t, m) },
                ) { m -> TuileComposition(t, m) },
                TuileDef(
                    "calories", tx("Calories", "Calories"), Picto.FLAMME, Acier.Orange, large = true,
                    compacte = { m -> CaloriesCompact(calories, m) },
                ) { m -> TuileCalories(calories, m) },
                TuileDef(
                    "sommeil", tx("Sommeil et régularité", "Sleep and regularity"), Picto.LUNE, Acier.Violet, large = true,
                    compacte = { m ->
                        RegulariteCompact(regularite, moyenneSommeil(t)?.let { heuresDecimales(it) }, m) { onTuile(Mesure.SOMMEIL) }
                    },
                ) { m ->
                    TuileRegularite(
                        regularite, moyenneSommeil(t)?.let { heuresDecimales(it) }, t.sleepHours.size,
                        scoreMoyen(scores, debut, fin), periode == Periode.ANNEE, m,
                    ) { onTuile(Mesure.SOMMEIL) }
                },
                TuileDef(
                    "fc", tx("FC au repos", "Resting HR"), Picto.COEUR, Acier.Coeur, large = true,
                    compacte = { m -> FcTCompact(t, debut, fin, m) { onTuile(Mesure.FC) } },
                ) { m ->
                    TuileFcT(t, debut, fin, m) { onTuile(Mesure.FC) }
                },
                TuileDef(
                    "vo2", tx("VO2max estimé", "Estimated VO2max"), Picto.FORME, Acier.Cyan, large = true,
                    compacte = { m -> Vo2Compact(vo2, m) },
                ) { m -> TuileVo2(vo2, m) },
                TuileDef(
                    "age", tx("Âge physiologique", "Fitness age"), Picto.FORME, Acier.Cyan, large = true,
                    compacte = { m -> AgePhysioCompact(agePhysio, m) },
                ) { m -> TuileAgePhysio(agePhysio, m) },
                TuileDef(
                    "pas", tx("Pas", "Steps"), Picto.PAS, Acier.Vert, large = true,
                    compacte = { m -> PasTCompact(a, m) { onTuile(Mesure.PAS) } },
                ) { m ->
                    TuilePasT(a, debut, fin, m) { onTuile(Mesure.PAS) }
                },
                TuileDef(
                    "intensite", tx("Minutes intensives", "Intense minutes"), Picto.ECLAIR, Acier.Jaune, large = true,
                    compacte = { m -> IntensiteTCompact(a, m) { onTuile(Mesure.INTENSITE) } },
                ) { m ->
                    TuileIntensiteT(a, periode, debut, fin, m) { onTuile(Mesure.INTENSITE) }
                },
                TuileDef(
                    "activite", tx("Activité", "Activity"), Picto.CHRONO, Acier.Orange, large = true,
                    compacte = { m -> ActiviteTCompact(a, m) { onTuile(Mesure.ACTIVITE) } },
                ) { m ->
                    TuileActiviteT(a, debut, fin, m) { onTuile(Mesure.ACTIVITE) }
                },
                TuileDef(
                    "annuel", tx("Face à l'an dernier", "Versus last year"), Picto.TENDANCES, Acier.Glace, large = true,
                    compacte = { m -> AnnuelleCompact(annuel, m) },
                ) { m -> TuileAnnuelle(annuel, m) },
                if (saisonAffichable(saison)) TuileDef(
                    "saison", tx("Saison et récupération", "Season and recovery"), Picto.TENDANCES, Acier.Glace, large = true,
                    compacte = { m -> SaisonCompact(saison, m) },
                ) { m -> TuileSaison(saison, m) } else null,
            ),
        )
    }
}

@Composable
private fun TuilePoidsT(t: Trends, periode: Periode, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, padding = 14.dp, accent = Acier.Cyan, onClick = onClick) {
        val tendance = t.poidsLisse.ifEmpty { t.weight }
        EnTeteCourbe(Picto.BALANCE, Acier.Cyan, tx("Poids · masse grasse ›", "Weight · body fat ›"), tendance.lastOrNull()?.value?.fr(1), "kg")
        Courbes(
            listOf(
                Serie(tendance, Acier.Cyan, groupe = 0),
                Serie(t.weight, Acier.Cyan.copy(alpha = 0.45f), ligne = false, groupe = 0),
                Serie(t.fatPercent, Acier.Bleu, tirets = true),
            ),
            debut, fin,
            cible = Reglages.OBJECTIF_POIDS,
        )
        val rythme = penteSemaine(t.poidsLisse)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legende(Acier.Cyan, tx("Tendance ", "Trend ") + (rythme?.let { signe(it, 2, tx(" kg/sem.", " kg/wk")) } ?: ""))
            Legende(Acier.Bleu, tx("Masse grasse ", "Body fat ") + (t.fatPercent.lastOrNull()?.let { "${it.value.fr(1)} %" } ?: "–"), tirets = true)
        }
        Petit(
            tx("Les points sont les pesées, la ligne la tendance lissée (sans les variations d'eau du jour).", "Dots are weigh-ins, the line is the smoothed trend (without daily water swings)."),
            taille = 10, modifier = Modifier.padding(top = 4.dp),
        )
        val cible = Reglages.OBJECTIF_POIDS
        val dernier = tendance.lastOrNull()
        if (cible != null && dernier != null) {
            Petit(
                tx("Objectif ${cible.fr(1)} kg (pointillés) · ", "Goal ${cible.fr(1)} kg (dotted) · ") + estimationPoids(dernier.value, cible, rythme?.div(7) ?: pente30j(t.weight)),
                Acier.Cyan, Modifier.padding(top = 6.dp), taille = 11,
            )
        }
    }
}

/** Pente du poids (kg par jour) sur les 30 derniers jours, par régression linéaire. */
private fun pente30j(p: List<Point>): Double? {
    val fin = p.lastOrNull()?.date ?: return null
    val recents = p.filter { it.date >= fin.minusDays(30) }
    if (recents.size < 3) return null
    val xs = recents.map { java.time.temporal.ChronoUnit.DAYS.between(fin, it.date).toDouble() }
    return regression(xs, recents.map { it.value }).second
}

/** Score moyen des nuits de la période (les scores couvrent les 30 derniers jours). */
private fun scoreMoyen(scores: Map<LocalDate, ScoreNuit>?, debut: LocalDate, fin: LocalDate): Int? =
    scores?.values?.filter { it.date >= debut && it.date <= fin }?.takeIf { it.isNotEmpty() }
        ?.map { it.score }?.average()?.toInt()

private fun moyenneSommeil(t: Trends): Double? = t.sleepHours.map { it.value }.average().takeIf { !it.isNaN() }

@Composable
private fun TuileFcT(t: Trends, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, padding = 14.dp, accent = Acier.Coeur, onClick = onClick) {
        val moy = t.restingHr.map { it.value }.average().takeIf { !it.isNaN() }
        EnTeteCourbe(Picto.COEUR, Acier.Coeur, tx("FC au repos ›", "Resting HR ›"), moy?.fr(0), tx("bpm moy.", "bpm avg"))
        Courbes(listOf(Serie(t.restingHr, Acier.Coeur, aire = true)), debut, fin, ligneMoyenne = true)
        val mm = if (t.restingHr.isEmpty()) "" else
            tx("min ${t.restingHr.minOf { it.value }.fr(0)} · max ${t.restingHr.maxOf { it.value }.fr(0)}", "min ${t.restingHr.minOf { it.value }.fr(0)} · max ${t.restingHr.maxOf { it.value }.fr(0)}")
        Axe(debut, mm, fin)
    }
}

// ---------------------------------------------------------------- Pas, intensité, activité

private fun moyenne(p: List<Point>): Double? = p.map { it.value }.average().takeIf { !it.isNaN() }

/** Moyenne par semaine, sans la semaine en cours si elle n'est pas finie. */
private fun moyenneSemaines(a: TendancesActivite): Double? {
    val s = a.intensivesSemaine
    val completes = if (s.size > 1) s.dropLast(1) else s
    return moyenne(completes)
}

@Composable
private fun EnCalcul(picto: Picto, couleur: Color, titre: String, modifier: Modifier) {
    Carte(modifier, padding = 14.dp, accent = couleur) {
        TitreTuile(picto, titre, couleur)
        Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun TuilePasT(a: TendancesActivite?, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    if (a == null) return EnCalcul(Picto.PAS, Acier.Vert, tx("Pas", "Steps"), modifier)
    Carte(modifier, padding = 14.dp, accent = Acier.Vert, onClick = onClick) {
        EnTeteCourbe(Picto.PAS, Acier.Vert, tx("Pas ›", "Steps ›"), moyenne(a.pas)?.toLong()?.milliers(), tx("/ jour", "/ day"))
        Barres(a.pas, debut, fin, couleur = Acier.Vert, objectif = Reglages.OBJECTIF_PAS_FIXE.toDouble())
        Axe(debut, tx("objectif atteint ${a.joursObjectifPas} / ${a.joursAvecPas} jours", "goal reached ${a.joursObjectifPas} / ${a.joursAvecPas} days"), fin)
    }
}

@Composable
private fun TuileIntensiteT(a: TendancesActivite?, periode: Periode, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    if (a == null) return EnCalcul(Picto.ECLAIR, Acier.Jaune, tx("Minutes intensives", "Intense minutes"), modifier)
    val objectif = Reglages.OBJECTIF_MINUTES_INTENSIVES
    Carte(modifier, padding = 14.dp, accent = Acier.Jaune, onClick = onClick) {
        if (periode == Periode.SEMAINE) {
            val total = a.intensivesJour.sumOf { it.value }.toInt()
            EnTeteCourbe(Picto.ECLAIR, Acier.Jaune, tx("Minutes intensives ›", "Intense minutes ›"), "$total", "min")
            Barres(a.intensivesJour, debut, fin, couleur = Acier.Jaune)
            Axe(debut, tx("objectif $objectif min sur 7 jours", "goal $objectif min over 7 days"), fin)
        } else {
            EnTeteCourbe(Picto.ECLAIR, Acier.Jaune, tx("Minutes intensives ›", "Intense minutes ›"), moyenneSemaines(a)?.toInt()?.toString(), tx("min / sem.", "min / wk"))
            Barres(a.intensivesSemaine, debut, fin, couleur = Acier.Jaune, objectif = objectif.toDouble())
            val atteintes = a.intensivesSemaine.count { it.value >= objectif }
            Axe(debut, tx("objectif atteint $atteintes / ${a.intensivesSemaine.size} semaines", "goal reached $atteintes / ${a.intensivesSemaine.size} weeks"), fin)
        }
    }
}

@Composable
private fun TuileActiviteT(a: TendancesActivite?, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    if (a == null) return EnCalcul(Picto.CHRONO, Acier.Orange, tx("Activité", "Activity"), modifier)
    Carte(modifier, padding = 14.dp, accent = Acier.Orange, onClick = onClick) {
        EnTeteCourbe(Picto.CHRONO, Acier.Orange, tx("Activité ›", "Activity ›"), moyenne(a.activite)?.toInt()?.toString(), tx("min / jour", "min / day"))
        Barres(a.activite, debut, fin, couleur = Acier.Orange, objectif = Reglages.OBJECTIF_ACTIVITE_FIXE.toDouble())
        Axe(debut, tx("objectif ${Reglages.OBJECTIF_ACTIVITE_FIXE} min par jour", "goal ${Reglages.OBJECTIF_ACTIVITE_FIXE} min a day"), fin)
    }
}

@Composable
private fun PasTCompact(a: TendancesActivite?, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.PAS, Acier.Vert, tx("Pas ›", "Steps ›"),
        a?.let { moyenne(it.pas)?.toLong()?.milliers() } ?: "–", tx("/ jour", "/ day"),
        a?.let { tx("objectif ${it.joursObjectifPas} / ${it.joursAvecPas} j", "goal ${it.joursObjectifPas} / ${it.joursAvecPas} d") } ?: tx("calcul…", "calculating…"),
        modifier, onClick,
    ) {
        if (a != null) MiniBarres(a.pas.takeLast(14).map { it.value.toFloat() }, Acier.Vert)
    }
}

@Composable
private fun IntensiteTCompact(a: TendancesActivite?, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.ECLAIR, Acier.Jaune, tx("Intensité ›", "Intensity ›"),
        a?.let { moyenneSemaines(it)?.toInt()?.toString() } ?: "–", tx("min / sem.", "min / wk"),
        tx("objectif ${Reglages.OBJECTIF_MINUTES_INTENSIVES} min", "goal ${Reglages.OBJECTIF_MINUTES_INTENSIVES} min"),
        modifier, onClick,
    ) {
        if (a != null) MiniBarres(a.intensivesSemaine.takeLast(12).map { it.value.toFloat() }, Acier.Jaune)
    }
}

@Composable
private fun ActiviteTCompact(a: TendancesActivite?, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.CHRONO, Acier.Orange, tx("Activité ›", "Activity ›"),
        a?.let { moyenne(it.activite)?.toInt()?.toString() } ?: "–", tx("min / jour", "min / day"),
        tx("objectif ${Reglages.OBJECTIF_ACTIVITE_FIXE} min", "goal ${Reglages.OBJECTIF_ACTIVITE_FIXE} min"),
        modifier, onClick,
    ) {
        if (a != null) MiniBarres(a.activite.takeLast(14).map { it.value.toFloat() }, Acier.Orange)
    }
}

// ---------------------------------------------------------------- Versions petites

/** Position de chaque point entre le début et la fin de la période (0 à 1). */
private fun positions(p: List<Point>, debut: LocalDate, fin: LocalDate): List<Float> {
    val total = maxOf(java.time.temporal.ChronoUnit.DAYS.between(debut, fin).toFloat(), 1f)
    return p.map { java.time.temporal.ChronoUnit.DAYS.between(debut, it.date) / total }
}

@Composable
private fun PoidsCompact(t: Trends, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val tendance = t.poidsLisse.ifEmpty { t.weight }
    TuileCompacte(
        Picto.BALANCE, Acier.Cyan, tx("Poids ›", "Weight ›"),
        tendance.lastOrNull()?.value?.fr(1) ?: "–", "kg",
        listOfNotNull(
            penteSemaine(t.poidsLisse)?.let { signe(it, 2, tx(" kg/sem.", " kg/wk")) } ?: ecart(t.weight)?.let { signe(it, 1, " kg") },
            t.fatPercent.lastOrNull()?.let { tx("MG ${it.value.fr(1)} %", "BF ${it.value.fr(1)}%") },
        ).joinToString(" · ").ifEmpty { null },
        modifier, onClick,
    ) {
        MiniCourbe(positions(tendance, debut, fin), tendance.map { it.value.toFloat() }, Acier.Cyan)
    }
}

@Composable
private fun FcTCompact(t: Trends, debut: LocalDate, fin: LocalDate, modifier: Modifier, onClick: () -> Unit) {
    val moy = t.restingHr.map { it.value }.average().takeIf { !it.isNaN() }
    TuileCompacte(
        Picto.COEUR, Acier.Coeur, tx("FC repos ›", "Resting HR ›"),
        moy?.fr(0) ?: "–", "bpm",
        if (t.restingHr.isEmpty()) null
        else tx("min ${t.restingHr.minOf { it.value }.fr(0)} · max ${t.restingHr.maxOf { it.value }.fr(0)}", "min ${t.restingHr.minOf { it.value }.fr(0)} · max ${t.restingHr.maxOf { it.value }.fr(0)}"),
        modifier, onClick,
    ) {
        MiniCourbe(positions(t.restingHr, debut, fin), t.restingHr.map { it.value.toFloat() }, Acier.Coeur)
    }
}

private fun ecart(p: List<Point>): Double? = if (p.size < 2) null else p.last().value - p.first().value

private fun heuresDecimales(h: Double): String {
    val min = (h * 60).toInt()
    return "${min / 60} h ${"%02d".format(min % 60)}"
}

@Composable
private fun EnTeteCourbe(picto: Picto, couleur: Color, titre: String, valeur: String?, unite: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TitreTuile(picto, titre, couleur, Modifier.weight(1f))
        if (valeur != null) Valeur(valeur, unite, taille = 20)
    }
}

@Composable
private fun Axe(debut: LocalDate, milieu: String, fin: LocalDate) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Petit(debut.court(), taille = 11)
        Text(
            milieu, Modifier.weight(1f),
            style = TextStyle(fontSize = 11.sp, color = Acier.Secondaire, textAlign = TextAlign.Center),
        )
        Petit(fin.court(), taille = 11)
    }
}

@Composable
private fun SelecteurPeriode(actuelle: Periode, onPeriode: (Periode) -> Unit) {
    val forme = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(forme).background(Acier.Carte).border(1.dp, Acier.Bord, forme).padding(4.dp),
    ) {
        Periode.entries.forEach { p ->
            val choisi = p == actuelle
            TextButton(
                onClick = { onPeriode(p) },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (choisi) Acier.Selection else Color.Transparent),
            ) {
                Text(
                    p.libelle,
                    style = TextStyle(
                        fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        color = if (choisi) Acier.Texte else Acier.Secondaire,
                    ),
                )
            }
        }
    }
}
