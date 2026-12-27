package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.ActiviteSommeil
import fr.perso.sante.data.NuitInfo
import fr.perso.sante.data.SemaineWeekend
import fr.perso.sante.data.SleepVsHr
import fr.perso.sante.data.WeekActivity
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.BarresEtCourbe
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.GrilleTuiles
import fr.perso.sante.ui.components.Legende
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.components.Nuage
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileDef
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import kotlin.math.abs

@Composable
fun CroiseesScreen(
    semaines: List<WeekActivity>,
    sommeilFc: List<SleepVsHr>,
    nuits: List<NuitInfo>,
    sw: SemaineWeekend?,
    activiteSommeil: ActiviteSommeil?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EnTete(tx("MONTRE × BALANCE", "WATCH × SCALE"), tx("Vues croisées", "Links"))

        GrilleTuiles(
            "croisees",
            listOfNotNull(
                TuileDef(
                    "activite_sommeil", tx("Activité du jour et nuit suivante", "Daily activity and following night"), Picto.PAS, Acier.Vert, large = true,
                    compacte = { m -> ActiviteSommeilCompact(activiteSommeil, m) },
                ) { m -> TuileActiviteSommeil(activiteSommeil, m) },
                TuileDef(
                    "habitudes", tx("Habitudes et nuit suivante", "Habits and following night"), Picto.CRAYON, Acier.GlaceDouce, large = true,
                    compacte = { m -> HabitudesCompact(activiteSommeil?.notes, m) },
                ) { m -> TuileHabitudes(activiteSommeil?.notes, m) },
                TuileDef("poids_activite", tx("Poids face à l'activité", "Weight versus activity"), Picto.BALANCE, Acier.Cyan, large = true,
                    compacte = { m -> PoidsActiviteCompact(semaines, m) },
                ) { m ->
                    TuilePoidsActivite(semaines, m)
                },
                TuileDef("sommeil_fc", tx("Sommeil face à la FC au repos", "Sleep versus resting HR"), Picto.COEUR, Acier.Coeur, large = true,
                    compacte = { m -> SommeilFcCompact(sommeilFc, m) },
                ) { m ->
                    TuileSommeilFc(sommeilFc, m)
                },
                TuileDef("badminton", tx("${Reglages.NOM_CARDIO} et récupération", "${Reglages.NOM_CARDIO} and recovery"), Picto.RAQUETTE, Acier.Orange, large = true,
                    compacte = { m -> BadmintonCompact(nuits, m) },
                ) { m ->
                    TuileBadminton(nuits, m)
                },
                TuileDef("coucher", tx("Heure de coucher et sommeil profond", "Bedtime and deep sleep"), Picto.LUNE, Acier.Violet, large = true,
                    compacte = { m -> CoucherCompact(nuits, m) },
                ) { m ->
                    TuileCoucher(nuits, m)
                },
                sw?.let {
                    TuileDef(
                        "semaine_weekend", tx("Semaine et week-end", "Weekdays and weekends"), Picto.JOUR, Acier.Vert, large = true,
                        compacte = { m -> SemaineWeekendCompact(it, m) },
                    ) { m ->
                        TuileSemaineWeekend(it, m)
                    }
                },
            ),
        )
    }
}

// ---------------------------------------------------------------- Tuiles

@Composable
private fun TuilePoidsActivite(semaines: List<WeekActivity>, modifier: Modifier) {
    Carte(modifier, accent = Acier.Cyan, padding = 14.dp) {
        TitreTuile(Picto.BALANCE, tx("Poids face à l'activité", "Weight versus activity"), Acier.Cyan)
        Petit(tx("${semaines.size} semaines · pas par semaine et poids moyen", "${semaines.size} weeks · steps per week and average weight"), taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        BarresEtCourbe(semaines.map { it.steps.toDouble() }, semaines.map { it.avgWeightKg })
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Legende(Acier.BleuProfond, tx("Pas / semaine", "Steps / week"))
            Legende(Acier.Texte, tx("Poids", "Weight"))
        }
    }
}

@Composable
private fun TuileSommeilFc(sommeilFc: List<SleepVsHr>, modifier: Modifier) {
    Carte(modifier, accent = Acier.Coeur, padding = 14.dp) {
        TitreTuile(Picto.COEUR, tx("Sommeil face à la FC au repos", "Sleep versus resting HR"), Acier.Coeur)
        Petit(tx("Un point par nuit · ${sommeilFc.size} nuits", "One dot per night · ${sommeilFc.size} nights"), taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        Nuage(sommeilFc.map { it.sleepHours }, sommeilFc.map { it.restingHr }, couleur = Acier.CoeurDoux)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Petit(tx("↑ FC au repos (bpm)", "↑ Resting HR (bpm)"), taille = 11, modifier = Modifier.weight(1f))
            Petit(tx("durée de sommeil →", "sleep duration →"), taille = 11)
        }
        constatSommeilFc(sommeilFc)?.let { Constat(it) }
    }
}

@Composable
private fun TuileBadminton(nuits: List<NuitInfo>, modifier: Modifier) {
    Carte(modifier, accent = Acier.Orange, padding = 14.dp) {
        TitreTuile(Picto.RAQUETTE, tx("${Reglages.NOM_CARDIO} et récupération", "${Reglages.NOM_CARDIO} and recovery"), Acier.Orange)
        val apres = nuits.filter { it.apresSeance }
        val autres = nuits.filter { !it.apresSeance }
        Petit(
            tx("Nuits après une séance (${apres.size}) face aux autres nuits (${autres.size}), sur 90 jours", "Nights after a workout (${apres.size}) versus other nights (${autres.size}), over 90 days"),
            taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        if (apres.isEmpty() || autres.isEmpty()) {
            Petit(tx("Pas encore assez de séances et de nuits à comparer.", "Not enough workouts and nights to compare yet."))
        } else {
            LegendeComparaison(tx("Après séance", "After workout"), Acier.Orange, tx("Autres nuits", "Other nights"), Acier.Glace)
            Comparaison(
                tx("Sommeil", "Sleep"), apres.map { it.sommeilH }.average(), autres.map { it.sommeilH }.average(),
                Acier.Orange, Acier.Glace, ::heuresMin,
            )
            Comparaison(
                tx("Sommeil profond", "Deep sleep"), apres.map { it.profondMin.toDouble() }.average(), autres.map { it.profondMin.toDouble() }.average(),
                Acier.Orange, Acier.Glace, { "${it.toInt()} min" },
            )
            val fcA = apres.mapNotNull { it.fcRepos }
            val fcB = autres.mapNotNull { it.fcRepos }
            if (fcA.isNotEmpty() && fcB.isNotEmpty()) {
                Comparaison(tx("FC au repos le lendemain", "Resting HR the next day"), fcA.average(), fcB.average(), Acier.Orange, Acier.Glace, { "${it.toInt()} bpm" })
                val d = fcA.average() - fcB.average()
                Constat(
                    if (abs(d) < 1) tx("Tes matchs ne changent presque pas ta FC au repos du lendemain : tu récupères bien.", "Your sessions barely change your next-day resting HR: you recover well.")
                    else if (fr.perso.sante.ui.Langue.EN)
                        "The day after a workout, your resting HR is ${abs(d).fr(1)} bpm ${if (d > 0) "higher" else "lower"} " +
                            "on average${if (d > 0) ": your body is still recovering." else "."}"
                    else "Le lendemain d'une séance, ta FC au repos est ${if (d > 0) "plus haute" else "plus basse"} " +
                        "de ${abs(d).fr(1)} bpm en moyenne${if (d > 0) " : ton corps est encore en récupération." else "."}"
                )
            }
        }
    }
}

@Composable
private fun TuileCoucher(nuits: List<NuitInfo>, modifier: Modifier) {
    Carte(modifier, accent = Acier.Violet, padding = 14.dp) {
        TitreTuile(Picto.LUNE, tx("Heure de coucher et sommeil profond", "Bedtime and deep sleep"), Acier.Violet)
        Petit(tx("Un point par nuit · ${nuits.size} nuits", "One dot per night · ${nuits.size} nights"), taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        val xs = nuits.map { coucherDepuisMidi(it) }
        val ys = nuits.map { it.profondMin.toDouble() }
        Nuage(xs, ys, couleur = Acier.Violet, vide = tx("Il faut au moins 3 nuits avec des phases", "At least 3 nights with sleep stages are needed"))
        if (xs.size >= 3) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Petit(tx("↑ sommeil profond (min)", "↑ deep sleep (min)"), taille = 11, modifier = Modifier.weight(1f))
            Petit("${heureLisible(xs.min())} → ${heureLisible(xs.max())}", taille = 11)
        }
        constatCoucher(nuits)?.let { Constat(it) }
    }
}

@Composable
private fun TuileSemaineWeekend(sw: SemaineWeekend, modifier: Modifier) {
    Carte(modifier, accent = Acier.Vert, padding = 14.dp) {
        TitreTuile(Picto.JOUR, tx("Semaine et week-end", "Weekdays and weekends"), Acier.Vert)
        Petit(tx("Moyennes sur les 8 dernières semaines", "Averages over the last 8 weeks"), taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        LegendeComparaison(tx("Lun – ven", "Mon – Fri"), Acier.Vert, tx("Sam – dim", "Sat – Sun"), Acier.Jaune)
        if (sw.pasSemaine != null && sw.pasWeekend != null) {
            Comparaison(tx("Pas par jour", "Steps per day"), sw.pasSemaine, sw.pasWeekend, Acier.Vert, Acier.Jaune, { it.toLong().milliers() })
        }
        if (sw.sommeilSemaine != null && sw.sommeilWeekend != null) {
            Comparaison(tx("Sommeil", "Sleep"), sw.sommeilSemaine, sw.sommeilWeekend, Acier.Vert, Acier.Jaune, ::heuresMin)
        }
        if (sw.coucherSemaine != null && sw.coucherWeekend != null) {
            Comparaison(
                tx("Heure de coucher", "Bedtime"), sw.coucherSemaine, sw.coucherWeekend, Acier.Vert, Acier.Jaune,
                ::heureLisible, barres = false,
            )
            val decalage = ((sw.coucherWeekend - sw.coucherSemaine) * 60).toInt()
            if (abs(decalage) >= 30) Constat(
                if (fr.perso.sante.ui.Langue.EN)
                    "At weekends, you go to bed ${abs(decalage) / 60} h ${"%02d".format(abs(decalage) % 60)} " +
                        "${if (decalage > 0) "later" else "earlier"} than on weekdays."
                else "Le week-end, tu te couches ${abs(decalage) / 60} h ${"%02d".format(abs(decalage) % 60)} " +
                    "${if (decalage > 0) "plus tard" else "plus tôt"} qu'en semaine."
            )
        }
    }
}

// ---------------------------------------------------------------- Versions petites

@Composable
private fun PoidsActiviteCompact(semaines: List<WeekActivity>, modifier: Modifier) {
    val derniere = semaines.lastOrNull()
    TuileCompacte(
        Picto.BALANCE, Acier.Cyan, tx("Pas × poids", "Steps × weight"),
        derniere?.steps?.milliers() ?: "–", tx("pas", "steps"),
        listOfNotNull(tx("cette semaine", "this week"), derniere?.avgWeightKg?.let { "${it.fr(1)} kg" }).joinToString(" · "),
        modifier,
    ) {
        MiniBarres(semaines.map { it.steps.toFloat() }, Acier.Cyan)
    }
}

@Composable
private fun SommeilFcCompact(d: List<SleepVsHr>, modifier: Modifier) {
    val longues = d.filter { it.sleepHours >= 7.5 }.map { it.restingHr }
    val courtes = d.filter { it.sleepHours < 7.5 }.map { it.restingHr }
    val ecart = if (longues.size >= 5 && courtes.size >= 5) courtes.average() - longues.average() else null
    TuileCompacte(
        Picto.COEUR, Acier.Coeur, tx("Nuit × FC", "Night × HR"),
        ecart?.let { signe(it, 1) } ?: "–", if (ecart != null) "bpm" else null,
        if (ecart != null) tx("FC repos après une nuit < 7 h 30", "Resting HR after a night < 7 h 30") else tx("pas assez de nuits", "not enough nights"),
        modifier,
    ) {
        Petit(tx("${d.size} nuits comparées", "${d.size} nights compared"), taille = 11)
    }
}

@Composable
private fun BadmintonCompact(nuits: List<NuitInfo>, modifier: Modifier) {
    val fcA = nuits.filter { it.apresSeance }.mapNotNull { it.fcRepos }
    val fcB = nuits.filter { !it.apresSeance }.mapNotNull { it.fcRepos }
    val ecart = if (fcA.isNotEmpty() && fcB.isNotEmpty()) fcA.average() - fcB.average() else null
    TuileCompacte(
        Picto.RAQUETTE, Acier.Orange, Reglages.NOM_CARDIO,
        ecart?.let { signe(it, 1) } ?: "–", if (ecart != null) "bpm" else null,
        if (ecart != null) tx("FC repos le lendemain", "Resting HR next day") else tx("pas assez de séances", "not enough workouts"),
        modifier,
    ) {
        Petit(tx("${nuits.count { it.apresSeance }} nuits après séance", "${nuits.count { it.apresSeance }} nights after a workout"), taille = 11)
    }
}

@Composable
private fun CoucherCompact(nuits: List<NuitInfo>, modifier: Modifier) {
    val heures = nuits.map { coucherDepuisMidi(it) }.sorted()
    val mediane = heures.getOrNull(heures.size / 2)
    val avecPhases = nuits.filter { it.profondMin > 0 }
    val ecart = if (mediane != null && avecPhases.size >= 10) {
        val tot = avecPhases.filter { coucherDepuisMidi(it) < mediane }.map { it.profondMin.toDouble() }
        val tard = avecPhases.filter { coucherDepuisMidi(it) >= mediane }.map { it.profondMin.toDouble() }
        if (tot.size >= 4 && tard.size >= 4) tot.average() - tard.average() else null
    } else null
    TuileCompacte(
        Picto.LUNE, Acier.Violet, tx("Coucher", "Bedtime"),
        mediane?.let { heureLisible(it) } ?: "–", null,
        ecart?.let { tx("${signe(it, 0)} min de profond si plus tôt", "${signe(it, 0)} min deep sleep if earlier") } ?: tx("heure médiane de coucher", "median bedtime"),
        modifier,
    ) {
        Petit(tx("${nuits.size} nuits", "${nuits.size} nights"), taille = 11)
    }
}

@Composable
private fun SemaineWeekendCompact(sw: SemaineWeekend, modifier: Modifier) {
    val decalage = if (sw.coucherSemaine != null && sw.coucherWeekend != null)
        ((sw.coucherWeekend - sw.coucherSemaine) * 60).toInt() else null
    TuileCompacte(
        Picto.JOUR, Acier.Vert, tx("Week-end", "Weekend"),
        decalage?.let { "${if (it >= 0) "+" else "−"}${abs(it) / 60} h ${"%02d".format(abs(it) % 60)}" } ?: "–", null,
        tx("coucher le week-end", "weekend bedtime"),
        modifier,
    ) {
        if (sw.pasSemaine != null && sw.pasWeekend != null) {
            Petit(tx("pas : ${sw.pasSemaine.toLong().milliers()} / ${sw.pasWeekend.toLong().milliers()}", "steps: ${sw.pasSemaine.toLong().milliers()} / ${sw.pasWeekend.toLong().milliers()}"), taille = 11)
        }
    }
}

// ---------------------------------------------------------------- Éléments

@Composable
private fun Constat(texte: String) {
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(Acier.FondBas.copy(alpha = 0.45f)).padding(12.dp),
    ) {
        Text(texte, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.TexteDoux))
    }
}

@Composable
private fun LegendeComparaison(a: String, ca: Color, b: String, cb: Color) {
    Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(a to ca, b to cb).forEach { (t, c) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(c))
                Spacer(Modifier.width(6.dp))
                Petit(t, taille = 11)
            }
        }
    }
}

/** Deux valeurs face à face, avec deux barres proportionnelles. */
@Composable
private fun Comparaison(
    nom: String,
    a: Double,
    b: Double,
    ca: Color,
    cb: Color,
    format: (Double) -> String,
    barres: Boolean = true,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Petit(nom, taille = 12)
        listOf(a to ca, b to cb).forEach { (v, c) ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (barres) {
                    val max = maxOf(a, b).coerceAtLeast(1e-6)
                    Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Acier.Piste)) {
                        Box(Modifier.fillMaxWidth((v / max).toFloat()).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(c))
                    }
                    Spacer(Modifier.width(10.dp))
                } else {
                    Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(c))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    format(v), if (barres) Modifier.width(78.dp) else Modifier.weight(1f),
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Calculs

private fun heuresMin(h: Double): String {
    val m = (h * 60).toInt()
    return "${m / 60} h ${"%02d".format(m % 60)}"
}

/** Heure de coucher en heures depuis midi la veille (22 h 30 → 10,5). */
private fun coucherDepuisMidi(n: NuitInfo): Double {
    val z = n.coucher.atZone(java.time.ZoneId.systemDefault())
    val h = z.hour + z.minute / 60.0
    return if (h >= 12) h - 12 else h + 12
}

/** 10,5 → « 22 h 30 ». */
private fun heureLisible(depuisMidi: Double): String {
    val m = ((depuisMidi + 12) * 60).toInt() % (24 * 60)
    return "${m / 60} h ${"%02d".format(m % 60)}"
}

private fun constatSommeilFc(d: List<SleepVsHr>): String? {
    val seuil = 7.5
    val longues = d.filter { it.sleepHours >= seuil }.map { it.restingHr }
    val courtes = d.filter { it.sleepHours < seuil }.map { it.restingHr }
    if (longues.size < 5 || courtes.size < 5) return null
    val diff = courtes.average() - longues.average()
    if (abs(diff) < 1) return tx("Ta FC au repos varie peu selon la durée de ta nuit (moins de 1 bpm d'écart).", "Your resting HR barely changes with how long you sleep (less than 1 bpm difference).")
    if (fr.perso.sante.ui.Langue.EN) {
        val sensEn = if (diff > 0) "lower" else "higher"
        return "After a night of more than 7 h 30, your resting HR is ${abs(diff).fr(1)} bpm $sensEn on average " +
            "(${longues.size} long nights, ${courtes.size} short)."
    }
    val sens = if (diff > 0) "plus basse" else "plus haute"
    return "Après une nuit de plus de 7 h 30, ta FC au repos est $sens de ${abs(diff).fr(1)} bpm en moyenne " +
        "(${longues.size} nuits longues, ${courtes.size} courtes)."
}

/** Compare le sommeil profond selon que tu te couches avant ou après la médiane de tes couchers. */
private fun constatCoucher(nuits: List<NuitInfo>): String? {
    val avecPhases = nuits.filter { it.profondMin > 0 }
    if (avecPhases.size < 10) return null
    val heures = avecPhases.map { coucherDepuisMidi(it) }.sorted()
    val mediane = heures[heures.size / 2]
    val tot = avecPhases.filter { coucherDepuisMidi(it) < mediane }.map { it.profondMin.toDouble() }
    val tard = avecPhases.filter { coucherDepuisMidi(it) >= mediane }.map { it.profondMin.toDouble() }
    if (tot.size < 4 || tard.size < 4) return null
    val diff = tot.average() - tard.average()
    val h = heureLisible(mediane)
    return if (abs(diff) < 5) tx("L'heure du coucher change peu ton sommeil profond (moins de 5 min d'écart autour de $h).", "Bedtime barely changes your deep sleep (less than 5 min difference around $h).")
    else if (fr.perso.sante.ui.Langue.EN)
        "When you go to bed before $h, you get ${abs(diff).toInt()} min ${if (diff > 0) "more" else "less"} deep sleep on average."
    else "Quand tu te couches avant $h, tu as ${abs(diff).toInt()} min de sommeil profond " +
        "${if (diff > 0) "en plus" else "en moins"} en moyenne."
}
