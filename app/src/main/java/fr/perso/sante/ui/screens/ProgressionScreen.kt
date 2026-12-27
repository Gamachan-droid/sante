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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Point
import fr.perso.sante.data.Progression
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Barres
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Courbes
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Legende
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.Serie
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.LocalDate

/** Progression sur 12 mois : récupération après l'effort, zones 4-5, FC en séance et FC max observée. */
@Composable
fun ProgressionScreen(p: Progression?, onUtiliserFcMax: (Int) -> Unit, onRetour: () -> Unit) {
    val fin = LocalDate.now()
    val debut = fin.minusDays(364)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Séances", "Workouts"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(tx("12 DERNIERS MOIS · ${Reglages.NOM_CARDIO.uppercase()} ET AUTRES SÉANCES", "LAST 12 MONTHS · ${Reglages.NOM_CARDIO.uppercase()} AND OTHER WORKOUTS"), tx("Progression", "Progress"))

        if (p == null) {
            Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Acier.Glace)
            }
            Petit(tx("Lecture de la FC de toutes tes séances de l'année…", "Reading HR from all your workouts this year…"), taille = 12)
            return@Column
        }
        if (p.seances.isEmpty()) {
            Carte { Petit(tx("Aucune séance sur les 12 derniers mois.", "No workouts in the last 12 months.")) }
            return@Column
        }

        // FC max observée
        Carte(accent = Acier.Coeur, padding = 14.dp) {
            TitreTuile(Picto.COEUR, tx("FC max", "Max HR"), Acier.Coeur)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.weight(1f)) {
                    Petit(tx("observée en séance", "seen in a workout"), taille = 11)
                    Text(p.fcMaxObservee?.let { "$it bpm" } ?: "–", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                    p.dateFcMax?.let { Petit(tx("le ${it.court()}", "on ${it.court()}"), taille = 11) }
                }
                Column(Modifier.weight(1f)) {
                    Petit(tx("utilisée dans l'appli", "used in the app"), taille = 11)
                    Text("${Reglages.FC_MAX} bpm", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                    Petit(tx("modifiable dans ⚙", "editable in ⚙"), taille = 11)
                }
            }
            val obs = p.fcMaxObservee
            if (obs != null && obs > Reglages.FC_MAX) {
                Button(
                    onClick = { onUtiliserFcMax(obs.toInt()) },
                    colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(44.dp),
                ) { Text(tx("Utiliser $obs bpm comme FC max", "Use $obs bpm as max HR"), fontSize = 13.sp) }
            }
            Petit(
                tx("Une FC max mesurée lors d'un test (Buchheit, par exemple) est plus fiable qu'une estimation : ", "A max HR measured in a test (Buchheit, for example) is more reliable than an estimate: ") +
                    tx("elle règle les zones, les minutes intensives, la forme et le VO2max.", "it sets the zones, intense minutes, readiness and VO2max."),
                taille = 11, modifier = Modifier.padding(top = 8.dp),
            )
        }

        // Récupération
        val avecRecup = p.seances.filter { it.recup != null }
        Carte(accent = Acier.Vert, padding = 14.dp) {
            TitreTuile(Picto.FORME, tx("Récupération après l'effort", "Post-workout recovery"), Acier.Vert)
            if (avecRecup.size < 2) {
                Petit(tx("Pas encore assez de séances avec des mesures après la fin.", "Not enough workouts with readings after the end yet."), modifier = Modifier.padding(top = 8.dp))
            } else {
                Petit(tx("Baisse de la FC après la fin de chaque séance (plus c'est haut, mieux c'est)", "HR drop after the end of each workout (the higher, the better)"), taille = 11, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                val r1 = avecRecup.mapNotNull { s -> s.recup?.baisse1?.let { Point(s.date, it.toDouble()) } }
                val r2 = avecRecup.mapNotNull { s -> s.recup?.baisse2?.let { Point(s.date, it.toDouble()) } }
                Courbes(
                    listOf(Serie(r1, Acier.Vert, pastilles = true), Serie(r2, Acier.Glace, tirets = true)),
                    debut, fin, hauteur = 110.dp,
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legende(Acier.Vert, tx("en 1 min", "in 1 min"))
                    Legende(Acier.Glace, tx("en 2 min", "in 2 min"), tirets = true)
                }
                val recentes = r1.takeLast(5).map { it.value }
                val anciennes = r1.dropLast(5).takeLast(5).map { it.value }
                if (recentes.isNotEmpty() && anciennes.size >= 3) {
                    val d = recentes.average() - anciennes.average()
                    Constat(
                        if (kotlin.math.abs(d) < 2) tx("Ta récupération est stable sur tes dernières séances (${recentes.average().fr(0)} bpm en 1 min).", "Your recovery is stable over your latest workouts (${recentes.average().fr(0)} bpm in 1 min).")
                        else if (fr.perso.sante.ui.Langue.EN)
                            "Over your last 5 workouts, your HR drops ${kotlin.math.abs(d).fr(0)} bpm " +
                                "${if (d > 0) "more" else "less"} in 1 min than before: " +
                                if (d > 0) "your fitness is improving." else "tiredness or harder workouts?"
                        else "Sur tes 5 dernières séances, ta FC baisse de ${kotlin.math.abs(d).fr(0)} bpm " +
                            "${if (d > 0) "de plus" else "de moins"} en 1 min qu'avant : " +
                            if (d > 0) "ta condition progresse." else "fatigue ou séances plus dures ?"
                    )
                }
            }
        }

        // Zones 4-5 par mois
        Carte(accent = Acier.Orange, padding = 14.dp) {
            TitreTuile(Picto.ECLAIR, tx("Temps en zones 4-5", "Time in zones 4-5"), Acier.Orange)
            Petit(tx("Minutes au-dessus de 80 % de ta FC max, par mois", "Minutes above 80% of your max HR, per month"), taille = 11, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            Barres(p.zones45ParMois, debut, fin, hauteur = 100.dp, couleur = Acier.Orange)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Petit(debut.court(), taille = 11, modifier = Modifier.weight(1f))
                Petit(tx("total ${p.zones45ParMois.sumOf { it.value }.toInt()} min", "total ${p.zones45ParMois.sumOf { it.value }.toInt()} min"), taille = 11, modifier = Modifier.weight(1f))
                Petit(fin.court(), taille = 11)
            }
        }

        // FC moyenne en séance
        val fcMoy = p.seances.mapNotNull { s -> s.fcMoy?.let { Point(s.date, it) } }
        Carte(accent = Acier.Coeur, padding = 14.dp) {
            TitreTuile(Picto.COEUR, tx("FC moyenne en séance", "Average HR in workouts"), Acier.Coeur)
            Petit(tx("Une par séance · ${fcMoy.size} séances", "One per workout · ${fcMoy.size} workouts"), taille = 11, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            Courbes(listOf(Serie(fcMoy, Acier.Coeur, aire = true, pastilles = true)), debut, fin, hauteur = 100.dp, ligneMoyenne = true)
            if (fcMoy.isNotEmpty()) Petit(
                tx("moyenne ${fcMoy.map { it.value }.average().fr(0)} bpm · ${p.seances.size} séances en 12 mois", "average ${fcMoy.map { it.value }.average().fr(0)} bpm · ${p.seances.size} workouts in 12 months"),
                taille = 11, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun Constat(texte: String) {
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(Acier.FondBas.copy(alpha = 0.45f)).padding(12.dp),
    ) {
        Text(texte, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.TexteDoux))
    }
}
