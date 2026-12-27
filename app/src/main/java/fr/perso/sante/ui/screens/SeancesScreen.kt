package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.HrZones
import fr.perso.sante.data.Workout
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.allure
import fr.perso.sante.ui.chrono
import fr.perso.sante.ui.components.BarreSegments
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Etiquette
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.couleurSport
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.heures
import fr.perso.sante.ui.jourRelatif
import fr.perso.sante.ui.nomSport
import fr.perso.sante.ui.pictoSport
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

@Composable
fun SeancesScreen(seances: List<Workout>, zones: HrZones?, onOuvrir: (Workout) -> Unit, onProgression: () -> Unit) {
    var filtre by rememberSaveable { mutableStateOf<String?>(null) }
    val sports = seances.groupingBy { nomSport(it.type, it.title) }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    val choisies = if (filtre == null || filtre !in sports) seances else seances.filter { nomSport(it.type, it.title) == filtre }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EnTete(tx("90 DERNIERS JOURS · ${seances.size} SÉANCES", "LAST 90 DAYS · ${seances.size} WORKOUTS"), tx("Séances", "Workouts"))
        Carte(accent = Acier.Orange, onClick = onProgression, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icone(Picto.TENDANCES, Acier.Orange, 20.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tx("Progression ›", "Progress ›"), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                    Petit(tx("Récupération, zones 4-5 et FC max sur 12 mois", "Recovery, zones 4-5 and max HR over 12 months"), taille = 11)
                }
            }
        }
        if (seances.isEmpty()) {
            Carte { Petit(tx("Aucune séance pour l'instant. Elles apparaissent quand l'appli de ta montre les envoie à Health Connect.", "No workouts yet. They appear when your watch's app sends them to Health Connect.")) }
            return@Column
        }
        // Filtres par sport
        if (sports.size > 1) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filtre(tx("Tout", "All"), filtre == null, Acier.Glace) { filtre = null }
                sports.forEach { nom ->
                    val type = seances.first { nomSport(it.type, it.title) == nom }.type
                    Filtre(nom, filtre == nom, couleurSport(type)) { filtre = if (filtre == nom) null else nom }
                }
            }
        }
        val premiere = choisies.firstOrNull() ?: return@Column
        DerniereSeance(premiere, zones.takeIf { premiere == seances.first() }) { onOuvrir(premiere) }

        // Les séances, regroupées par semaine avec leurs totaux
        val zone = ZoneId.systemDefault()
        val lundiActuel = LocalDate.now(zone).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        choisies.groupBy { it.start.atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .toSortedMap(compareByDescending { it })
            .forEach { (lundi, semaine) ->
                val autres = semaine.filter { it != premiere }
                val titre = when (lundi) {
                    lundiActuel -> tx("Cette semaine", "This week")
                    lundiActuel.minusWeeks(1) -> tx("Semaine dernière", "Last week")
                    else -> tx("Semaine du ${lundi.court()}", "Week of ${lundi.court()}")
                }
                val temps = semaine.fold(Duration.ZERO) { acc, s -> acc + s.duration }
                val km = semaine.sumOf { it.distanceM ?: 0.0 } / 1000
                val kcal = semaine.sumOf { it.calories ?: 0.0 }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
                    Etiquette(titre, Modifier.weight(1f))
                    Petit(
                        listOfNotNull(
                            tx("${semaine.size} séance${if (semaine.size > 1) "s" else ""}", "${semaine.size} workout${if (semaine.size > 1) "s" else ""}"),
                            temps.heures(),
                            km.takeIf { it >= 0.1 }?.let { "${it.fr(1)} km" },
                            kcal.takeIf { it >= 1 }?.let { "${it.roundToInt()} kcal" },
                        ).joinToString(" · "),
                        taille = 11,
                    )
                }
                if (autres.isNotEmpty()) {
                    Carte(rayon = 18.dp, padding = 0.dp) {
                        autres.forEachIndexed { i, s ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Acier.Piste))
                            LigneSeance(s) { onOuvrir(s) }
                        }
                    }
                }
            }
    }
}

@Composable
private fun Filtre(texte: String, actif: Boolean, couleur: Color, onClick: () -> Unit) {
    Text(
        texte,
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (actif) couleur.copy(alpha = 0.22f) else Color.Transparent)
            .border(1.dp, if (actif) couleur else Acier.Bord, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = TextStyle(fontSize = 13.sp, color = if (actif) Acier.Texte else Acier.TexteDoux),
    )
}

@Composable
private fun DerniereSeance(s: Workout, zones: HrZones?, onClick: () -> Unit) {
    Carte(relief = true, accent = couleurSport(s.type), onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PastilleSport(pictoSport(s.type))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(nomSport(s.type, s.title), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                Petit("${s.start.jourRelatif()} · ${s.start.heure()}")
            }
            Petit("›", Acier.Secondaire, taille = 20)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Chiffre(s.duration.chrono(), null, tx("durée", "duration"), Modifier.weight(1f))
            when {
                s.distanceM != null -> Chiffre((s.distanceM / 1000).fr(1), "km", tx("distance", "distance"), Modifier.weight(1f))
                s.calories != null -> Chiffre("${s.calories.roundToInt()}", "kcal", tx("calories", "calories"), Modifier.weight(1f))
                else -> Chiffre(s.maxHr?.toString() ?: "–", "bpm", tx("FC max", "max HR"), Modifier.weight(1f))
            }
            Chiffre(s.avgHr?.toString() ?: "–", "bpm", tx("FC moy.", "avg HR"), Modifier.weight(1f))
        }
        val z = zones?.zones
        if (z != null && z.any { !it.isZero }) {
            Petit(tx("ZONES CARDIAQUES · FC MAX ${Reglages.FC_MAX}", "HEART RATE ZONES · MAX HR ${Reglages.FC_MAX}"), taille = 11, modifier = Modifier.padding(top = 12.dp))
            val couleurs = listOf(Acier.BleuProfond, Acier.BleuMoyen, Acier.Glace, Acier.CoeurDoux, Acier.Coeur)
            BarreSegments(z.mapIndexed { i, d -> d.seconds.toFloat() to couleurs[i] }, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                z.forEachIndexed { i, d ->
                    Text(
                        "Z${i + 1}\n${d.toMinutes()} min", Modifier.weight(1f),
                        style = TextStyle(fontSize = 11.sp, color = Acier.Secondaire, textAlign = TextAlign.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun Chiffre(v: String, unite: String?, legende: String, modifier: Modifier) {
    Column(modifier) {
        Valeur(v, unite, taille = 22)
        Petit(legende, taille = 11)
    }
}

@Composable
private fun LigneSeance(s: Workout, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        PastilleSport(pictoSport(s.type))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nomSport(s.type, s.title), style = TextStyle(fontSize = 14.sp, color = Acier.Texte))
            Petit(
                listOfNotNull(
                    s.start.jourRelatif(),
                    s.distanceM?.let { "${(it / 1000).fr(1)} km" },
                    s.allure(),
                    s.avgHr?.let { tx("FC moy. $it", "avg HR $it") },
                    s.calories?.takeIf { s.distanceM == null }?.let { "${it.roundToInt()} kcal" },
                ).joinToString(" · ")
            )
        }
        Text(s.duration.chrono(), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
    }
}
