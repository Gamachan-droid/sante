package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.BilanSemaine
import fr.perso.sante.data.Comparatif
import fr.perso.sante.data.Records
import fr.perso.sante.data.Workout
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Jauge
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.nomSport
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

// ---------------------------------------------------------------- Bilan de la semaine

@Composable
internal fun TuileBilan(b: BilanSemaine?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Bleu, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.BILAN, tx("Bilan de la semaine", "Weekly review"), Acier.GlaceDouce, Modifier.weight(1f))
            if (b != null) Petit("${b.debut.court()} – ${b.fin.court()}", taille = 11)
        }
        if (b == null) {
            Petit(tx("Calcul en cours…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Petit(tx("Face à la semaine d'avant", "Versus the week before"), taille = 11, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp))
        LigneBilan(Picto.LUNE, Acier.Violet, tx("Sommeil moyen", "Average sleep"), b.sommeilH, ::heuresMinutes) { d -> "${if (d > 0) "+" else "−"}${(abs(d) * 60).toInt()} min" }
        LigneBilan(Picto.PAS, Acier.Vert, tx("Pas par jour", "Steps per day"), b.pas, { it.toLong().milliers() }) { d -> "${if (d > 0) "+" else "−"}${abs(d).toLong().milliers()}" }
        LigneBilan(Picto.RAQUETTE, Acier.Orange, tx("Séances", "Workouts"), b.seances, { it.toInt().toString() }) { d -> "${if (d > 0) "+" else "−"}${abs(d).toInt()}" }
        LigneBilan(Picto.ECLAIR, Acier.Jaune, tx("Minutes intensives", "Intense minutes"), b.intensives, { "${it.toInt()} min" }) { d -> "${if (d > 0) "+" else "−"}${abs(d).toInt()} min" }
        LigneBilan(Picto.BALANCE, Acier.Cyan, tx("Poids moyen", "Average weight"), b.poids, { "${it.fr(1)} kg" }, neutre = true) { d -> "${if (d > 0) "+" else "−"}${abs(d).fr(1)} kg" }
        constatBilan(b)?.let {
            Box(
                Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
                    .background(Acier.FondBas.copy(alpha = 0.45f)).padding(12.dp),
            ) {
                Text(it, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.TexteDoux))
            }
        }
    }
}

@Composable
internal fun LigneBilan(
    picto: Picto,
    couleur: Color,
    nom: String,
    c: Comparatif,
    format: (Double) -> String,
    neutre: Boolean = false,
    /** Une baisse est une bonne nouvelle (FC au repos). */
    inverse: Boolean = false,
    ecart: (Double) -> String,
) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icone(picto, couleur, 16.dp)
        Spacer(Modifier.width(10.dp))
        Text(nom, Modifier.weight(1f), style = TextStyle(fontSize = 14.sp, color = Acier.TexteDoux))
        Text(
            c.actuel?.let(format) ?: "–",
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
        )
        val d = if (c.actuel != null && c.avant != null) c.actuel - c.avant else null
        val (texte, teinte) = when {
            d == null -> "" to Acier.Secondaire
            abs(d) < 1e-6 -> "=" to Acier.Secondaire
            neutre -> "${if (d > 0) "↑" else "↓"} ${ecart(d)}" to Acier.Cyan
            (d > 0) != inverse -> "${if (d > 0) "↑" else "↓"} ${ecart(d)}" to Acier.Vert
            else -> "${if (d > 0) "↑" else "↓"} ${ecart(d)}" to Acier.Orange
        }
        Text(
            texte, Modifier.width(92.dp),
            style = TextStyle(fontSize = 12.sp, color = teinte, textAlign = TextAlign.End),
        )
    }
}

private fun heuresMinutes(h: Double): String {
    val m = (h * 60).toInt()
    return "${m / 60} h ${"%02d".format(m % 60)}"
}

private fun constatBilan(b: BilanSemaine): String? {
    val phrases = mutableListOf<String>()
    val objectif = Reglages.OBJECTIF_MINUTES_INTENSIVES
    b.intensives.actuel?.let { m ->
        phrases += if (m >= objectif) tx("Objectif de $objectif min intensives atteint.", "Goal of $objectif intense min reached.")
        else tx("Il a manqué ${objectif - m.toInt()} min pour l'objectif de $objectif min intensives.", "${objectif - m.toInt()} min short of the $objectif intense min goal.")
    }
    val s = b.sommeilH
    if (s.actuel != null && s.avant != null) {
        val d = ((s.actuel - s.avant) * 60).toInt()
        if (abs(d) >= 20) phrases += if (fr.perso.sante.ui.Langue.EN) "You slept ${abs(d)} min ${if (d > 0) "more" else "less"} a night." else "Tu as dormi ${abs(d)} min ${if (d > 0) "de plus" else "de moins"} par nuit."
    }
    val p = b.pas
    if (p.actuel != null && p.actuel >= Reglages.OBJECTIF_PAS_FIXE) phrases += tx("Moyenne de pas au-dessus de ton objectif.", "Average steps above your goal.")
    return phrases.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

// ---------------------------------------------------------------- Records

@Composable
internal fun TuileRecords(
    r: Records?,
    modifier: Modifier,
    onNuit: (LocalDate) -> Unit,
    onPas: (LocalDate) -> Unit,
    onFc: (LocalDate) -> Unit,
    onSeance: (Workout) -> Unit,
    onSerie: () -> Unit,
    onAnnee: (() -> Unit)? = null,
) {
    Carte(modifier, accent = Acier.Jaune, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.TROPHEE, tx("Records et séries", "Records and streaks"), Acier.Jaune, Modifier.weight(1f))
            Petit(tx("12 mois", "12 months"), taille = 11)
        }
        if (r == null) {
            Petit(tx("Calcul en cours… (lecture de 12 mois)", "Calculating… (reading 12 months)"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }

        // Séries
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                .background(Acier.FondBas.copy(alpha = 0.45f)).clickable(onClick = onSerie).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Petit(tx("Série en cours", "Current streak"), taille = 11)
                Text(
                    "${r.serieActuelle} " + (if (r.serieActuelle > 1) tx("jours", "days") else tx("jour", "day")),
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Acier.Jaune),
                )
                Petit(tx("≥ ${Reglages.OBJECTIF_PAS_FIXE.toLong().milliers()} pas", "≥ ${Reglages.OBJECTIF_PAS_FIXE.toLong().milliers()} steps"), taille = 11)
            }
            Box(Modifier.width(1.dp).height(48.dp).background(Acier.Piste))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Petit(tx("Meilleure série", "Best streak"), taille = 11)
                Text(
                    "${r.meilleureSerie} " + (if (r.meilleureSerie > 1) tx("jours", "days") else tx("jour", "day")),
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                )
                Petit(r.finMeilleureSerie?.let { tx("jusqu'au ${it.court()}", "until ${it.court()}") } ?: "–", taille = 11)
            }
        }

        r.meilleureNuitH?.let { e ->
            LigneRecord(Picto.LUNE, Acier.Violet, tx("Plus longue nuit", "Longest night"), heuresMinutes(e.valeur), e.date) { onNuit(e.date) }
        }
        r.maxPas?.let { e ->
            LigneRecord(Picto.PAS, Acier.Vert, tx("Plus de pas", "Most steps"), e.valeur.toLong().milliers(), e.date) { onPas(e.date) }
        }
        r.fcReposMin?.let { e ->
            LigneRecord(Picto.COEUR, Acier.Coeur, tx("FC au repos la plus basse", "Lowest resting HR"), "${e.valeur.toInt()} bpm", e.date) { onFc(e.date) }
        }
        r.plusLongueSeance?.let { w ->
            val d = w.start.atZone(ZoneId.systemDefault()).toLocalDate()
            LigneRecord(Picto.CHRONO, Acier.Orange, tx("Plus longue séance · ${nomSport(w.type, w.title)}", "Longest workout · ${nomSport(w.type, w.title)}"), duree(w.duration), d) { onSeance(w) }
        }
        if (onAnnee != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onAnnee)
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(tx("Bilan de l'année ›", "Year in review ›"), style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Jaune))
            }
        }
    }
}

@Composable
private fun LigneRecord(picto: Picto, couleur: Color, nom: String, valeur: String, date: LocalDate, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(couleur.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) { Icone(picto, couleur, 16.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(nom, style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
            Petit(date.court(), taille = 11)
        }
        Text(valeur, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
        Spacer(Modifier.width(6.dp))
        Petit("›", taille = 14)
    }
}

private fun duree(d: Duration): String =
    if (d.toHours() > 0) "${d.toHours()} h ${"%02d".format(d.toMinutesPart())}" else "${d.toMinutes()} min"

// ---------------------------------------------------------------- Versions petites

/** Les 3 évolutions les plus marquantes de la semaine. */
@Composable
internal fun BilanCompact(b: BilanSemaine?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Bleu) {
        TitreTuile(Picto.BILAN, tx("Semaine", "Week"), Acier.GlaceDouce)
        if (b == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Petit("${b.debut.court()} – ${b.fin.court()}", taille = 11, modifier = Modifier.padding(top = 2.dp))
        data class Evol(val picto: Picto, val couleur: Color, val nom: String, val c: Comparatif, val texte: (Double) -> String)
        val evols = listOf(
            Evol(Picto.LUNE, Acier.Violet, tx("Sommeil", "Sleep"), b.sommeilH) { d -> "${(abs(d) * 60).toInt()} min" },
            Evol(Picto.PAS, Acier.Vert, tx("Pas", "Steps"), b.pas) { d -> abs(d).toLong().milliers() },
            Evol(Picto.RAQUETTE, Acier.Orange, tx("Séances", "Workouts"), b.seances) { d -> "${abs(d).toInt()}" },
            Evol(Picto.ECLAIR, Acier.Jaune, tx("Intensif", "Intense"), b.intensives) { d -> "${abs(d).toInt()} min" },
            Evol(Picto.BALANCE, Acier.Cyan, tx("Poids", "Weight"), b.poids) { d -> "${abs(d).fr(1)} kg" },
        ).filter { it.c.actuel != null && it.c.avant != null }
            .sortedByDescending { e -> abs(e.c.actuel!! - e.c.avant!!) / maxOf(abs(e.c.avant!!), 1e-6) }
            .take(3)
        if (evols.isEmpty()) Petit(tx("Pas encore deux semaines à comparer.", "Not two weeks to compare yet."), modifier = Modifier.padding(top = 10.dp))
        evols.forEach { e ->
            val d = e.c.actuel!! - e.c.avant!!
            val teinte = when {
                abs(d) < 1e-6 -> Acier.Secondaire
                e.nom == tx("Poids", "Weight") -> Acier.Cyan
                d > 0 -> Acier.Vert
                else -> Acier.Orange
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icone(e.picto, e.couleur, 14.dp)
                Spacer(Modifier.width(6.dp))
                Text(e.nom, Modifier.weight(1f), style = TextStyle(fontSize = 12.sp, color = Acier.TexteDoux))
                Text(
                    if (abs(d) < 1e-6) "=" else "${if (d > 0) "↑" else "↓"} ${e.texte(d)}",
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = teinte),
                )
            }
        }
    }
}

@Composable
internal fun RecordsCompact(r: Records?, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.TROPHEE, Acier.Jaune, tx("Série", "Streak"),
        r?.serieActuelle?.toString() ?: "–",
        if (r != null && r.serieActuelle > 1) tx("jours", "days") else tx("jour", "day"),
        r?.let { tx("record : ${it.meilleureSerie} j", "record: ${it.meilleureSerie} d") } ?: tx("calcul…", "calculating…"),
        modifier, onClick,
    ) {
        Petit(tx("≥ ${Reglages.OBJECTIF_PAS_FIXE.toLong().milliers()} pas par jour", "≥ ${Reglages.OBJECTIF_PAS_FIXE.toLong().milliers()} steps a day"), taille = 11)
        if (r != null && r.meilleureSerie > 0) {
            Jauge(r.serieActuelle.toFloat() / r.meilleureSerie, Acier.Jaune, Modifier.padding(top = 6.dp))
        }
    }
}
