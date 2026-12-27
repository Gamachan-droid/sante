package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Charge
import fr.perso.sante.data.ComparaisonAnnuelle
import fr.perso.sante.data.Forme
import fr.perso.sante.data.Vigilance
import fr.perso.sante.data.FormeJour
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Anneau
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Jauge
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.temporal.ChronoUnit
import kotlin.math.abs

// ---------------------------------------------------------------- Score de forme

private fun etat(score: Int): Pair<String, Color> = when {
    score >= 75 -> tx("En forme", "Ready") to Acier.Vert
    score >= 50 -> tx("Normal", "Normal") to Acier.Glace
    else -> tx("Récupère", "Recovering") to Acier.Orange
}

private fun phrase(f: FormeJour): String = when {
    f.score >= 75 -> tx("Bonne récupération : journée idéale pour une séance intense.", "Good recovery: an ideal day for a hard workout.")
    f.score >= 50 -> tx("Récupération correcte : une séance normale passe bien.", "Decent recovery: a normal workout will go fine.")
    else -> tx("Ton corps récupère encore : privilégie une journée calme.", "Your body is still recovering: favour a quiet day.")
}

private fun heuresMin(h: Double): String {
    val m = (h * 60).toInt()
    return "${m / 60} h ${"%02d".format(m % 60)}"
}

@Composable
internal fun TuileForme(f: Forme?, vigilance: Vigilance?, modifier: Modifier) {
    val j = f?.aujourdHui
    val (libelle, couleur) = j?.let { etat(it.score) } ?: ("" to Acier.Glace)
    var ouvert by remember { mutableStateOf(false) }
    Carte(modifier, accent = couleur, onClick = if (f != null) ({ ouvert = !ouvert }) else null) {
        TitreTuile(Picto.FORME, tx("Forme du jour", "Daily readiness"), couleur)
        BandeauVigilance(vigilance, Modifier.padding(top = 10.dp))
        if (f == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        if (j == null) {
            Petit(
                fr.perso.sante.ui.Apprentissage.manqueFc(5)?.let { fr.perso.sante.ui.phraseArrivee(it, "jour") }
                    ?: tx("Pas encore assez de données (FC au repos ou nuit) pour aujourd'hui.", "Not enough data yet (resting HR or night) for today."),
                modifier = Modifier.padding(top = 10.dp),
            )
            return@Carte
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Anneau(j.score / 100f, couleur, 96.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${j.score}", style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                    Petit("/ 100", taille = 10)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(libelle, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = couleur))
                Text(phrase(j), Modifier.padding(top = 4.dp), style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = Acier.TexteDoux))
            }
        }
        Facteur(
            tx("FC au repos", "Resting HR"), j.noteFc,
            if (j.fcRepos != null && j.fcReference != null)
                tx("${j.fcRepos.toInt()} bpm · moyenne ${j.fcReference.fr(0)}", "${j.fcRepos.toInt()} bpm · average ${j.fcReference.fr(0)}") else tx("pas encore mesurée aujourd'hui", "not measured yet today"),
        )
        Facteur(
            tx("Nuit", "Night"), j.noteSommeil,
            j.sommeilH?.let { h -> heuresMin(h) + (j.profondMin?.let { tx(" · profond ", " · deep ") + "${it / 60} h ${"%02d".format(it % 60)}" } ?: "") }
                ?: tx("pas de nuit enregistrée", "no night recorded"),
        )
        Facteur(
            tx("Charge d'entraînement", "Training load"), j.noteCharge,
            when (val r = j.chargeRatio) {
                null -> tx("habituelle", "usual")
                else -> if (r <= 1.2) tx("habituelle ou plus légère", "usual or lighter") else tx("${r.fr(1)} × ta charge de fond", "${r.fr(1)} × your baseline load")
            },
        )
        LigneEffort(f.charge, Modifier.padding(top = 12.dp))
        if (ouvert && f.historique.size >= 2) {
            val debut = f.historique.first().date
            val total = maxOf(ChronoUnit.DAYS.between(debut, f.historique.last().date).toFloat(), 1f)
            Spacer(Modifier.height(12.dp))
            Petit(tx("30 derniers jours", "last 30 days"), taille = 11)
            MiniCourbe(
                f.historique.map { ChronoUnit.DAYS.between(debut, it.date) / total },
                f.historique.map { it.value.toFloat() },
                couleur, Modifier.padding(top = 4.dp),
            )
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Petit(debut.court(), taille = 10, modifier = Modifier.weight(1f))
                Petit(tx("moyenne ${f.historique.map { it.value }.average().toInt()}", "average ${f.historique.map { it.value }.average().toInt()}"), taille = 10, modifier = Modifier.weight(1f))
                Petit(f.historique.last().date.court(), taille = 10)
            }
        } else {
            Petit(tx("Touche pour voir les 30 derniers jours", "Tap to see the last 30 days"), taille = 10, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun Facteur(nom: String, note: Int?, detail: String) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(nom, Modifier.weight(1f), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
            Text(note?.toString() ?: "–", style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
        }
        Jauge((note ?: 0) / 100f, note?.let { etat(it).second } ?: Acier.Piste, Modifier.padding(top = 4.dp))
        Petit(detail, taille = 11, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
internal fun FormeCompact(f: Forme?, vigilance: Vigilance?, modifier: Modifier) {
    val j = f?.aujourdHui
    val (libelleForme, couleurForme) = j?.let { etat(it.score) } ?: ((if (f == null) tx("calcul…", "calculating…") else tx("pas de données", "no data")) to Acier.Glace)
    val alerte = vigilance?.alerte == true
    val libelle = if (alerte) tx("à surveiller : ${vigilance?.anormaux?.size} signaux", "watch out: ${vigilance?.anormaux?.size} signals") else libelleForme
    val couleur = if (alerte) Acier.Orange else couleurForme
    TuileCompacte(Picto.FORME, couleur, tx("Forme", "Readiness"), j?.score?.toString() ?: "–", "/ 100", libelle, modifier) {
        val h = f?.historique.orEmpty()
        if (h.size >= 2) MiniCourbe(h.indices.map { it / (h.size - 1f) }, h.map { it.value.toFloat() }, couleur)
    }
}

// ---------------------------------------------------------------- Charge d'entraînement

/** Seuils du ratio aiguë ÷ chronique. */
private const val SEUIL_BAISSE = 0.8
private const val SEUIL_ATTENTION = 1.4
private const val SEUIL_TROP = 1.8
/** En dessous de cet écart (minutes intensives par semaine), pas de rouge : le volume reste modeste. */
private const val ECART_MIN_ROUGE = 60.0

private fun zone(c: Charge?): Triple<String, Color, String> {
    val r = c?.ratio
    return when {
        r == null -> Triple(tx("pas de données", "no data"), Acier.Secondaire, tx("Presque aucune minute intensive sur 6 semaines.", "Almost no intense minutes over 6 weeks."))
        r < SEUIL_BAISSE -> Triple(tx("En baisse", "Dropping"), Acier.Glace, tx("Tu en fais moins que d'habitude : ta forme peut baisser si ça dure.", "You're doing less than usual: your fitness may drop if it lasts."))
        r < SEUIL_ATTENTION -> Triple(tx("Idéal", "Ideal"), Acier.Vert, tx("Ta charge est dans ta zone habituelle : tu progresses sans risque.", "Your load is in your usual zone: you're progressing safely."))
        r < SEUIL_TROP || (c?.ecartSemaine ?: 0.0) < ECART_MIN_ROUGE ->
            Triple(tx("Attention", "Careful"), Acier.Orange, tx("Tu montes un peu vite : garde au moins un jour calme cette semaine.", "You're ramping up a bit fast: keep at least one quiet day this week."))
        else -> Triple(tx("Trop rapide", "Too fast"), Acier.Coeur, tx("Forte hausse par rapport à d'habitude : risque de blessure, lève le pied.", "Sharp rise compared with usual: injury risk, ease off."))
    }
}

/**
 * Effort conseillé aujourd'hui, mis à jour au fil de la journée.
 * Renvoie le texte court (tuile compacte), le texte long et la couleur ; null sans historique.
 */
private fun effort(c: Charge?): Triple<String, String, Color>? {
    if (Reglages.REPOS) return Triple(tx("repos", "rest"), tx("Mode repos : pas d'effort conseillé aujourd'hui, récupère.", "Rest mode: no effort suggested today, recover."), Acier.Violet)
    if (c == null) return null
    val max = c.effortMax ?: return null
    val min = c.effortMin ?: 0
    val fait = c.faitAujourdhui
    return when {
        max == 0 && fait == 0 -> Triple(tx("journée calme", "quiet day"), tx("Aujourd'hui : journée calme conseillée, ta charge est déjà haute.", "Today: a quiet day is suggested, your load is already high."), Acier.Glace)
        max == 0 || fait > max + 10 ->
            Triple(tx("plafond dépassé", "ceiling passed"), tx("Aujourd'hui : $fait min intensives, au-delà des $max conseillées. Demain plus calme.", "Today: $fait intense min, beyond the suggested $max. Take it easier tomorrow."), Acier.Orange)
        fait >= min -> Triple(tx("fait ✓", "done ✓"), tx("Aujourd'hui : $fait min intensives, objectif du jour atteint ($min à $max min).", "Today: $fait intense min, today's target reached ($min to $max min)."), Acier.Vert)
        fait > 0 -> Triple(
            tx("encore ${min - fait} min", "${min - fait} min to go"), tx("Aujourd'hui : $min à $max min intensives conseillées · encore ${min - fait} min.", "Today: $min to $max intense min suggested · ${min - fait} min to go."), Acier.Glace,
        )
        else -> Triple(tx("$min à $max min", "$min to $max min"), tx("Aujourd'hui : $min à $max min intensives conseillées.", "Today: $min to $max intense min suggested."), Acier.Glace)
    }
}

@Composable
private fun LigneEffort(c: Charge?, modifier: Modifier = Modifier) {
    val (_, texte, couleur) = effort(c) ?: return
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(couleur))
        Spacer(Modifier.width(8.dp))
        Text(texte, style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = Acier.Texte))
    }
}

/** Jauge en 4 zones (0 à 2) avec un repère sur la valeur. */
@Composable
private fun JaugeZones(r: Double?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val h = 8.dp.toPx()
            val y = (size.height - h) / 2
            listOf(
                0.0 to SEUIL_BAISSE to Acier.Glace, SEUIL_BAISSE to SEUIL_ATTENTION to Acier.Vert,
                SEUIL_ATTENTION to SEUIL_TROP to Acier.Orange, SEUIL_TROP to 2.0 to Acier.Coeur,
            )
                .forEach { (bornes, c) ->
                    val x0 = (bornes.first / 2 * size.width).toFloat()
                    val x1 = (bornes.second / 2 * size.width).toFloat()
                    drawRoundRect(c.copy(alpha = 0.45f), Offset(x0 + 1f, y), Size(x1 - x0 - 2f, h), CornerRadius(3.dp.toPx()))
                }
            if (r != null) {
                val x = (r.coerceIn(0.0, 2.0) / 2 * size.width).toFloat()
                drawCircle(Acier.FondBas, 7.dp.toPx(), Offset(x, size.height / 2))
                drawCircle(Acier.Texte, 5.dp.toPx(), Offset(x, size.height / 2))
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(0.8f)); Petit("0,8", taille = 9)
                Spacer(Modifier.weight(0.6f)); Petit("1,4", taille = 9)
                Spacer(Modifier.weight(0.4f)); Petit("1,8", taille = 9)
                Spacer(Modifier.weight(0.2f))
            }
        }
    }
}

@Composable
internal fun TuileCharge(c: Charge?, modifier: Modifier) {
    val (nom, couleur, conseil) = zone(c)
    Carte(modifier, accent = if (c == null) Acier.Glace else couleur) {
        TitreTuile(Picto.CHARGE, tx("Charge d'entraînement", "Training load"), if (c == null) Acier.Glace else couleur)
        if (c == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.Bottom) {
            Text(c.ratio?.fr(2) ?: "–", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
            Spacer(Modifier.width(10.dp))
            Text(nom, Modifier.padding(bottom = 4.dp), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = couleur))
        }
        JaugeZones(c.ratio, Modifier.padding(top = 8.dp))
        LigneEffort(c, Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Petit(tx("cette semaine (lissé)", "this week (smoothed)"), taille = 11)
                Text(tx("${c.aigue} min / sem.", "${c.aigue} min / wk"), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
            }
            Column(horizontalAlignment = Alignment.End) {
                Petit(tx("ta charge de fond (6 sem.)", "your baseline load (6 wk)"), taille = 11)
                Text(tx("${c.chronique.toInt()} min / sem.", "${c.chronique.toInt()} min / wk"), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
            }
        }
        MiniBarres(c.parJour.map { it.value.toFloat() }, couleur, Modifier.padding(top = 10.dp))
        Petit(tx("minutes intensives par jour, sur 28 jours", "intense minutes per day, over 28 days"), taille = 10, modifier = Modifier.padding(top = 2.dp))
        Box(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                .background(Acier.FondBas.copy(alpha = 0.45f)).padding(12.dp),
        ) {
            Text(conseil, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.TexteDoux))
        }
    }
}

@Composable
internal fun ChargeCompact(c: Charge?, modifier: Modifier) {
    val (nom, couleur, _) = zone(c)
    TuileCompacte(
        Picto.CHARGE, if (c == null) Acier.Glace else couleur, tx("Charge", "Load"),
        c?.ratio?.fr(2) ?: "–", null,
        if (c == null) tx("calcul…", "calculating…") else nom,
        modifier,
    ) {
        if (c != null) JaugeZones(c.ratio)
        effort(c)?.let { (court, _, teinte) -> Petit(tx("effort : $court", "effort: $court"), teinte, taille = 11) }
    }
}

// ---------------------------------------------------------------- Face à l'an dernier

@Composable
internal fun TuileAnnuelle(a: ComparaisonAnnuelle?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Glace, padding = 14.dp) {
        TitreTuile(Picto.TENDANCES, tx("Face à l'an dernier", "Versus last year"), Acier.Glace)
        if (a == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Petit(
            tx("Du ${a.debut.court()} au ${a.fin.court()} : ${a.fin.year} face à ${a.fin.year - 1}", "${a.debut.court()} to ${a.fin.court()}: ${a.fin.year} versus ${a.fin.year - 1}"),
            taille = 11, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )
        val valeurs = listOf(a.pas, a.sommeilH, a.fcRepos, a.intensives, a.poids)
        if (valeurs.all { it.avant == null }) {
            Petit(
                tx("Health Connect n'a pas encore de données d'il y a un an. La comparaison se remplira avec le temps.", "Health Connect has no data from a year ago yet. The comparison will fill in over time."),
                modifier = Modifier.padding(top = 8.dp),
            )
            return@Carte
        }
        LigneBilan(Picto.PAS, Acier.Vert, tx("Pas par jour", "Steps per day"), a.pas, { it.toLong().milliers() }) { d -> abs(d).toLong().milliers() }
        LigneBilan(Picto.LUNE, Acier.Violet, tx("Sommeil moyen", "Average sleep"), a.sommeilH, ::heuresMin) { d -> "${(abs(d) * 60).toInt()} min" }
        LigneBilan(Picto.COEUR, Acier.Coeur, tx("FC au repos", "Resting HR"), a.fcRepos, { "${it.fr(0)} bpm" }, inverse = true) { d -> "${abs(d).fr(1)} bpm" }
        LigneBilan(Picto.ECLAIR, Acier.Jaune, tx("Intensif par semaine", "Intense per week"), a.intensives, { "${it.toInt()} min" }) { d -> "${abs(d).toInt()} min" }
        LigneBilan(Picto.BALANCE, Acier.Cyan, tx("Poids moyen", "Average weight"), a.poids, { "${it.fr(1)} kg" }, neutre = true) { d -> "${abs(d).fr(1)} kg" }
    }
}

@Composable
internal fun AnnuelleCompact(a: ComparaisonAnnuelle?, modifier: Modifier) {
    fun ecart(c: fr.perso.sante.data.Comparatif?): Double? {
        val x = c?.actuel ?: return null
        val y = c.avant ?: return null
        return x - y
    }
    val pasAvant = a?.pas?.avant
    val pct = ecart(a?.pas)?.let { d -> if (pasAvant != null && pasAvant > 0) d / pasAvant * 100 else null }
    TuileCompacte(
        Picto.TENDANCES, Acier.Glace, tx("Vs an dernier", "Vs last year"),
        pct?.let { "${if (it >= 0) "+" else "−"}${abs(it).toInt()}" } ?: "–", if (pct != null) "%" else null,
        if (a == null) tx("calcul…", "calculating…") else if (pct != null) tx("pas par jour", "steps per day") else tx("pas de données l'an dernier", "no data last year"),
        modifier,
    ) {
        ecart(a?.sommeilH)?.let { h ->
            val d = (h * 60).toInt()
            Petit(tx("sommeil ", "sleep ") + "${if (d >= 0) "+" else "−"}${abs(d)} min", taille = 11)
        }
        ecart(a?.fcRepos)?.let { d ->
            Petit(tx("FC repos ", "resting HR ") + "${if (d >= 0) "+" else "−"}${abs(d).fr(1)} bpm", taille = 11)
        }
    }
}
