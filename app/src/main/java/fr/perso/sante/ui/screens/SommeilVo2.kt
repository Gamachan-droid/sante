package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Point
import kotlin.math.roundToInt
import fr.perso.sante.ui.court
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.data.RegulariteSommeil
import fr.perso.sante.data.Periode
import fr.perso.sante.data.NuitBarre
import fr.perso.sante.data.SuiviSommeil
import fr.perso.sante.data.Trends
import fr.perso.sante.data.Vo2Mois
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun hm(h: Double): String {
    val m = (h * 60).toInt()
    return if (m < 60) "$m min" else "${m / 60} h ${"%02d".format(m % 60)}"
}

/** « depuis midi » → « 23:10 ». */
private fun horaire(depuisMidi: Double): String {
    val m = ((depuisMidi + 12) * 60).toInt() % (24 * 60)
    return "%d:%02d".format(m / 60, m % 60)
}

private fun couleurDette(h: Double): Color = when {
    h < 1.5 -> Acier.Vert
    h < 4 -> Acier.Glace
    else -> Acier.Orange
}

private fun couleurRegularite(r: Int?): Color = when {
    r == null -> Acier.Secondaire
    r >= 75 -> Acier.Vert
    r >= 50 -> Acier.Glace
    else -> Acier.Orange
}

// ---------------------------------------------------------------- Sommeil : dette

/** Conseil pour rembourser la dette : se coucher plus tôt pendant 4 jours (15 à 60 min). */
private fun estWeekEndDemain(): Boolean {
    val d = java.time.LocalDate.now().plusDays(1).dayOfWeek
    return d == java.time.DayOfWeek.SATURDAY || d == java.time.DayOfWeek.SUNDAY
}

private fun conseilDette(detteH: Double): String? {
    if (detteH <= 0.5) return null
    val min = ((detteH * 60 / 4 / 5).roundToInt() * 5).coerceIn(15, 60)
    return tx("Couche-toi $min min plus tôt pendant 4 jours pour la rembourser.", "Go to bed $min min earlier for 4 days to pay it back.")
}

/** « depuis midi » → « 22 h 40 », arrondi à 5 min. */
private fun heureH(depuisMidi: Double): String {
    val m = (((depuisMidi + 12) * 60 / 5).roundToInt() * 5).mod(24 * 60)
    return "%d h %02d".format(m / 60, m % 60)
}

/** Coach : « Ce soir : au lit vers 22 h 40 pour un lever à 6 h 50 ». */
private fun phraseCoach(s: SuiviSommeil): String? {
    val c = s.coucherConseille ?: return null
    val l = s.leverPrevu ?: return null
    return tx("Ce soir : au lit vers ${heureH(c)} pour un lever à ${heureH(l)}.", "Tonight: bed around ${heureH(c)} to get up at ${heureH(l)}.")
}

/** « +1 h 10 en 7 jours » : la dette a monté (ou baissé) depuis la semaine dernière. */
private fun tendanceDette(s: SuiviSommeil): Pair<String, Color>? {
    val avant = s.detteAvantH ?: return null
    val d = s.detteH - avant
    return when {
        d > 0.25 -> tx("+${hm(d)} en 7 jours", "+${hm(d)} in 7 days") to Acier.Orange
        d < -0.25 -> tx("−${hm(-d)} en 7 jours", "−${hm(-d)} in 7 days") to Acier.Vert
        else -> tx("stable sur 7 jours", "stable over 7 days") to Acier.Secondaire
    }
}

@Composable
internal fun TuileSuiviSommeil(s: SuiviSommeil?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Violet) {
        TitreTuile(Picto.LUNE, tx("Dette de sommeil", "Sleep debt"), Acier.Violet)
        if (s == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
            Text(
                if (s.detteH < 1.0 / 60) "0 min" else hm(s.detteH),
                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Light, color = couleurDette(s.detteH)),
            )
            tendanceDette(s)?.let { (t, c) -> Petit("   $t", c, Modifier.padding(bottom = 5.dp), taille = 12) }
        }
        Petit(tx("sur 14 nuits · besoin ${hm(Reglages.BESOIN_SOMMEIL_H)} / nuit · ${s.nuitsComptees} nuits mesurées", "over 14 nights · need ${hm(Reglages.BESOIN_SOMMEIL_H)} / night · ${s.nuitsComptees} nights measured"), taille = 10)
        if (s.nuits.isNotEmpty()) {
            DureesFaceAuBesoin(s, Modifier.padding(top = 12.dp))
        }
        phraseCoach(s)?.let {
            Text(it, Modifier.padding(top = 10.dp), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Violet))
            Petit(
                if (fr.perso.sante.ui.Langue.EN)
                    "Based on your usual ${if (estWeekEndDemain()) "weekend" else "weekday"} wake time, your need, " +
                        "a quarter of your debt and the time you spend awake in bed."
                else "D'après ton lever habituel ${if (estWeekEndDemain()) "le week-end" else "en semaine"}, ton besoin, " +
                    "un quart de ta dette et le temps que tu passes éveillé au lit.",
                taille = 10,
            )
        }
        val conseil = conseilDette(s.detteH)
        Petit(
            conseil ?: tx("Pas de dette : ton sommeil couvre ton besoin, continue comme ça.", "No debt: your sleep covers your need, keep it up."),
            if (conseil != null) Acier.TexteDoux else Acier.Vert,
            Modifier.padding(top = 8.dp), taille = 12,
        )
        Petit(
            tx("Les nuits récentes comptent davantage. Une nuit plus longue que le besoin rembourse jusqu'à 1 h.", "Recent nights count more. A night longer than your need pays back up to 1 h."),
            taille = 10, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Durée de chacune des 14 dernières nuits, face à la ligne du besoin. */
@Composable
private fun DureesFaceAuBesoin(s: SuiviSommeil, modifier: Modifier) {
    val besoin = Reglages.BESOIN_SOMMEIL_H
    val haut = maxOf(s.nuits.maxOf { it.dureeH }, besoin) + 0.5
    Canvas(modifier.fillMaxWidth().height(80.dp)) {
        val n = 14
        val pas = size.width / n
        val l = pas * 0.55f
        fun y(v: Double) = (size.height * (1 - v / haut)).toFloat()
        val dernier = s.nuits.maxOf { it.reveil }
        s.nuits.forEach { nb ->
            val i = n - 1 - java.time.temporal.ChronoUnit.DAYS.between(nb.reveil, dernier).toInt()
            if (i < 0) return@forEach
            val c = if (nb.dureeH >= besoin) Acier.Violet else Acier.Orange.copy(alpha = 0.75f)
            val y0 = y(nb.dureeH)
            drawRoundRect(c, Offset(i * pas + (pas - l) / 2, y0), Size(l, size.height - y0), CornerRadius(3.dp.toPx()))
        }
        drawLine(
            Acier.Texte.copy(alpha = 0.5f), Offset(0f, y(besoin)), Offset(size.width, y(besoin)), 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)),
        )
    }
    Petit(tx("Violet : nuit au moins égale au besoin · orange : en dessous · pointillés : besoin", "Purple: night at least equal to need · orange: below · dotted: need"), taille = 10, modifier = Modifier.padding(top = 4.dp))
}

@Composable
internal fun SuiviSommeilCompact(s: SuiviSommeil?, modifier: Modifier) {
    TuileCompacte(
        Picto.LUNE, if (s == null) Acier.Violet else couleurDette(s.detteH), tx("Dette", "Debt"),
        s?.let { if (it.detteH < 1.0 / 60) "0" else hm(it.detteH) } ?: "–", if (s != null && s.detteH < 1.0 / 60) "min" else null,
        if (s == null) tx("calcul…", "calculating…") else s.coucherConseille?.let { tx("ce soir au lit ${heureH(it)}", "bed tonight ${heureH(it)}") } ?: tendanceDette(s)?.first ?: tx("sur 14 nuits", "over 14 nights"),
        modifier,
    ) {
        if (s != null && s.nuits.size >= 2) {
            MiniBarres(s.nuits.map { it.dureeH.toFloat() }, Acier.Violet)
        }
    }
}

// ---------------------------------------------------------------- Sommeil : régularité (Tendances)

@Composable
internal fun TuileRegularite(
    r: RegulariteSommeil?,
    dureeMoyenne: String?,
    nbNuits: Int,
    scoreNuits: Int?,
    annee: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val couleur = couleurRegularite(r?.score)
    Carte(modifier, accent = Acier.Violet, padding = 14.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.LUNE, tx("Sommeil ›", "Sleep ›"), Acier.Violet, Modifier.weight(1f))
            dureeMoyenne?.let {
                Text(it, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                Petit(tx(" moy.", " avg"), taille = 10)
            }
        }
        Petit(
            tx("$nbNuits nuits", "$nbNuits nights") + (scoreNuits?.let { tx(" · score moyen des nuits $it", " · average night score $it") + if (annee) " (30 j)" else "" } ?: ""),
            taille = 11, modifier = Modifier.padding(top = 2.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Petit(tx("Régularité", "Regularity"), Acier.TexteDoux, Modifier.weight(1f), taille = 13)
            r?.score?.let {
                Text("$it", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Light, color = couleur))
                Petit(" / 100", taille = 10)
            }
        }
        when {
            r == null -> Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            r.score == null -> Petit(tx("Il faut au moins 5 nuits sur la période.", "At least 5 nights are needed over the period."), modifier = Modifier.padding(top = 10.dp))
            else -> {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Petit(tx("coucher moyen", "average bedtime"), taille = 11)
                        Text(
                            r.coucherMoyen?.let { horaire(it) } ?: "–",
                            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                        )
                        r.ecartCoucherMin?.let { Petit("± $it min", taille = 11) }
                    }
                    Column(Modifier.weight(1f)) {
                        Petit(tx("lever moyen", "average wake time"), taille = 11)
                        Text(
                            r.leverMoyen?.let { horaire(it) } ?: "–",
                            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                        )
                        r.ecartLeverMin?.let { Petit("± $it min", taille = 11) }
                    }
                }
                if (r.periode == Periode.ANNEE) {
                    if (r.parSemaine.size >= 2) {
                        Petit(tx("Score semaine par semaine", "Score week by week"), taille = 11, modifier = Modifier.padding(top = 10.dp))
                        MiniCourbe(
                            r.parSemaine.indices.map { it / (r.parSemaine.size - 1f) }, r.parSemaine.map { it.value.toFloat() },
                            Acier.Violet, Modifier.padding(top = 4.dp),
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                            Petit(r.parSemaine.first().date.court(), taille = 10, modifier = Modifier.weight(1f))
                            Petit(r.parSemaine.last().date.court(), taille = 10)
                        }
                    }
                } else {
                    HorairesFlottants(r.nuits, if (r.periode == Periode.SEMAINE) 7 else 30, Modifier.padding(top = 12.dp))
                    if (r.periode == Periode.MOIS && r.parSemaine.size >= 2) {
                        Petit(
                            tx("Par semaine : ", "Per week: ") + r.parSemaine.joinToString(" · ") { it.value.toInt().toString() },
                            taille = 11, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Petit(
                    tx("100 = mêmes horaires chaque nuit. Le score baisse avec l'écart type du coucher et du lever ", "100 = same times every night. The score drops with the standard deviation of bedtime and wake time ") +
                        tx("(90 min d'écart moyen donnent 0).", "(a 90-min average deviation gives 0)."),
                    taille = 10, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Les nuits en barres flottantes : du coucher (haut) au lever (bas), avec la ligne du coucher moyen. */
@Composable
private fun HorairesFlottants(nuits: List<NuitBarre>, n: Int, modifier: Modifier) {
    if (nuits.isEmpty()) return
    val bas = nuits.minOf { it.coucher } - 0.5
    val haut = nuits.maxOf { it.lever } + 0.5
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.padding(end = 6.dp)) {
                Petit(horaire(bas + 0.5), taille = 9)
                Petit(" ", taille = 9, modifier = Modifier.height(78.dp))
                Petit(horaire(haut - 0.5), taille = 9)
            }
            Canvas(Modifier.weight(1f).height(110.dp)) {
                val pas = size.width / n
                val l = pas * 0.55f
                fun y(v: Double) = ((v - bas) / (haut - bas) * size.height).toFloat()
                val moyC = nuits.map { it.coucher }.average()
                val moyL = nuits.map { it.lever }.average()
                listOf(moyC, moyL).forEach { m ->
                    drawLine(
                        Acier.Texte.copy(alpha = 0.35f), Offset(0f, y(m)), Offset(size.width, y(m)), 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)),
                    )
                }
                val dernier = java.time.LocalDate.now()
                nuits.forEach { nb ->
                    val i = n - 1 - java.time.temporal.ChronoUnit.DAYS.between(nb.reveil, dernier).toInt()
                    if (i < 0) return@forEach
                    val y0 = y(nb.coucher)
                    val y1 = y(nb.lever)
                    drawRoundRect(Acier.Violet, Offset(i * pas + (pas - l) / 2, y0), Size(l, (y1 - y0).coerceAtLeast(2f)), CornerRadius(3.dp.toPx()))
                }
            }
        }
        Petit(tx("Une barre par nuit, du coucher au lever · pointillés : horaires moyens", "One bar per night, from bedtime to wake time · dotted: average times"), taille = 10, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun RegulariteCompact(r: RegulariteSommeil?, dureeMoyenne: String?, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.LUNE, Acier.Violet, tx("Sommeil ›", "Sleep ›"),
        dureeMoyenne ?: "–", null,
        when {
            r == null -> tx("moyenne · régularité…", "average · regularity…")
            r.score != null -> tx("moyenne · régularité ${r.score}", "average · regularity ${r.score}")
            else -> tx("moyenne", "average")
        },
        modifier, onClick,
    ) {
        val sem = r?.parSemaine.orEmpty()
        if (sem.size >= 2) MiniCourbe(sem.indices.map { it / (sem.size - 1f) }, sem.map { it.value.toFloat() }, Acier.Violet)
    }
}

// ---------------------------------------------------------------- VO2max estimé

private val MOIS: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM", fr.perso.sante.ui.Langue.locale)

@Composable
internal fun TuileVo2(v: List<Vo2Mois>?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Cyan, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.FORME, tx("VO2max estimé", "Estimated VO2max"), Acier.Cyan, Modifier.weight(1f))
            v?.lastOrNull()?.let {
                Text(it.valeur.fr(1), style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                Petit(" ml/kg/min", taille = 10)
            }
        }
        when {
            v == null -> Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            v.isEmpty() -> Petit(tx("Pas encore assez de FC au repos.", "Not enough resting HR yet."), modifier = Modifier.padding(top = 10.dp))
            else -> {
                val dernier = v.last()
                // Détail des deux formules pour le dernier mois.
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    dernier.seances?.let { Petit(tx("Séances ${it.fr(1)}   ·   ", "Workouts ${it.fr(1)}   ·   "), Acier.Glace, taille = 12) }
                    dernier.uth?.let { Petit("Uth ${it.fr(1)}", Acier.Glace, taille = 12) }
                    dernier.jackson?.let { Petit("   ·   Jackson ${it.fr(1)}", Acier.Glace, taille = 12) }
                }
                MiniCourbe(
                    v.indices.map { if (v.size > 1) it / (v.size - 1f) else 1f }, v.map { it.valeur.toFloat() }, Acier.Cyan,
                    Modifier.padding(top = 10.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Petit(MOIS.format(v.first().date), taille = 10, modifier = Modifier.weight(1f))
                    Petit(MOIS.format(dernier.date), taille = 10)
                }
                if (v.size >= 2) {
                    Petit(
                        tx("${signe(dernier.valeur - v.first().valeur, 1)} depuis ${MOIS.format(v.first().date)}", "${signe(dernier.valeur - v.first().valeur, 1)} since ${MOIS.format(v.first().date)}"),
                        Acier.Cyan, Modifier.padding(top = 6.dp), taille = 12,
                    )
                }
                val note = when {
                    dernier.jackson != null ->
                        if (fr.perso.sante.ui.Langue.EN)
                            "Average of two estimates: Uth (max HR ${Reglages.FC_MAX} ÷ resting HR) and Jackson " +
                                "(age, sex, ${if (dernier.parGraisse) "body fat %" else "BMI"} and intense minutes)."
                        else "Moyenne de deux estimations : Uth (FC max ${Reglages.FC_MAX} ÷ FC au repos) et Jackson " +
                            "(âge, sexe, ${if (dernier.parGraisse) "% de graisse" else "IMC"} et minutes intensives)."
                    Reglages.NAISSANCE == null || Reglages.HOMME == null ->
                        tx("Formule d'Uth seule. Renseigne ton année de naissance et ton sexe dans ⚙ pour ajouter celle de Jackson.", "Uth formula only. Enter your year of birth and sex in ⚙ to add the Jackson one.")
                    else ->
                        tx("Formule d'Uth seule ce mois-ci : pas de pesée avec le % de graisse (ou ajoute ta taille dans ⚙ pour utiliser l'IMC).", "Uth formula only this month: no weigh-in with body fat % (or add your height in ⚙ to use BMI).")
                }
                val noteSeances = if (dernier.seances != null)
                    if (fr.perso.sante.ui.Langue.EN)
                        " The workout estimate (${dernier.nbSeances} walk${if (dernier.nbSeances > 1) "s or runs" else " or run"} this month, " +
                            "speed and HR) counts for half."
                    else " L'estimation par les séances (${dernier.nbSeances} marche${if (dernier.nbSeances > 1) "s ou footings" else " ou footing"} ce mois-ci, " +
                        "vitesse et FC) compte pour moitié."
                else tx(" Une marche rapide ou un footing de 10 min avec la montre ajoute une 3e estimation, plus proche du réel.", " A brisk walk or a 10-min run with the watch adds a 3rd estimate, closer to reality.")
                Petit(tx("$note$noteSeances À lire comme une tendance, marge d'environ ±10 %.", "$note$noteSeances Read it as a trend, margin of about ±10%."), taille = 10, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
internal fun Vo2Compact(v: List<Vo2Mois>?, modifier: Modifier) {
    TuileCompacte(
        Picto.FORME, Acier.Cyan, "VO2max",
        v?.lastOrNull()?.valeur?.fr(1) ?: "–", null,
        when {
            v == null -> tx("calcul…", "calculating…")
            v.size >= 2 -> tx("${signe(v.last().valeur - v.first().valeur, 1)} sur 12 mois", "${signe(v.last().valeur - v.first().valeur, 1)} over 12 months")
            else -> tx("estimation", "estimate")
        },
        modifier,
    ) {
        if (v != null && v.size >= 2) MiniCourbe(v.indices.map { it / (v.size - 1f) }, v.map { it.valeur.toFloat() }, Acier.Cyan)
    }
}

// ---------------------------------------------------------------- Composition

@Composable
internal fun TuileComposition(t: Trends, modifier: Modifier) {
    Carte(modifier, accent = Acier.Cyan, padding = 14.dp) {
        TitreTuile(Picto.BALANCE, "Composition", Acier.Cyan)
        // Indice de masse maigre (FFMI) : masse maigre ÷ taille², comparable d'une personne à l'autre.
        val tailleM = fr.perso.sante.ui.Reglages.TAILLE_CM?.let { it / 100.0 }
        val ffmi = if (tailleM != null) t.maigre.map { fr.perso.sante.data.Point(it.date, it.value / (tailleM * tailleM)) } else emptyList()
        data class Ligne(val nom: String, val pts: List<fr.perso.sante.data.Point>, val c: androidx.compose.ui.graphics.Color, val unite: String)
        val lignes = listOf(
            Ligne(tx("Masse maigre", "Lean mass"), t.maigre, Acier.Vert, " kg"),
            Ligne(tx("Masse grasse", "Fat mass"), t.grasseKg, Acier.Orange, " kg"),
            Ligne(tx("Taux de graisse", "Body fat"), t.fatPercent, Acier.Coeur, " %"),
            Ligne(tx("Indice de masse maigre", "Lean mass index"), ffmi, Acier.Violet, ""),
        ).filter { it.pts.isNotEmpty() }
        if (lignes.isEmpty()) {
            Petit(tx("En attente de pesées avec la composition (masse grasse…), envoyées par l'appli de ta balance.", "Waiting for weigh-ins with body composition (fat mass…), sent by your scale's app."), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        lignes.forEach { (nom, pts, c, unite) ->
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(nom, style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${pts.last().value.fr(1)}$unite", style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                        if (pts.size >= 2) Petit("  ${signe(pts.last().value - pts.first().value, 1, unite)}", c, taille = 11)
                    }
                }
                if (pts.size >= 2) {
                    MiniCourbe(pts.indices.map { it / (pts.size - 1f) }, pts.map { it.value.toFloat() }, c, Modifier.weight(1f))
                }
            }
        }
        if (ffmi.isEmpty() && t.maigre.isNotEmpty()) Petit(
            tx("Renseigne ta taille dans les réglages pour voir ton indice de masse maigre.", "Enter your height in settings to see your lean mass index."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        ) else if (ffmi.isNotEmpty()) Petit(
            tx("Indice de masse maigre : masse maigre ÷ taille². Il ne dépend pas de ta taille, ", "Lean mass index: lean mass ÷ height². It doesn't depend on your height, ") +
                tx("et monte quand tu prends du muscle (repères homme : 18 à 20 moyen, 20 à 22 sportif).", "and rises when you gain muscle (male benchmarks: 18 to 20 average, 20 to 22 athletic)."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
internal fun CompositionCompact(t: Trends, modifier: Modifier) {
    val m = t.maigre
    TuileCompacte(
        Picto.BALANCE, Acier.Cyan, "Composition",
        m.lastOrNull()?.value?.fr(1) ?: "–", if (m.isNotEmpty()) "kg" else null,
        if (m.isEmpty()) tx("en attente de pesées", "waiting for weigh-ins")
        else tx("masse maigre", "lean mass") + (if (m.size >= 2) " ${signe(m.last().value - m.first().value, 1)}" else ""),
        modifier,
    ) {
        t.grasseKg.lastOrNull()?.let { Petit(tx("grasse ${it.value.fr(1)} kg", "fat ${it.value.fr(1)} kg"), taille = 11) }
    }
}
