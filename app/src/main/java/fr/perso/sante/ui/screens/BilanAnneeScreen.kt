package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import fr.perso.sante.data.BilanAnnee
import fr.perso.sante.data.Vo2Mois
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Barres
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.nomSport
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Le bilan de l'année est mis en avant du 1er décembre au 15 janvier. */
fun saisonBilan(d: LocalDate = LocalDate.now()): Boolean =
    d.monthValue == 12 || (d.monthValue == 1 && d.dayOfMonth <= 15)

/** En janvier, c'est l'année qui vient de se terminer. */
fun anneeDuBilan(d: LocalDate = LocalDate.now()): Int = if (d.monthValue == 1) d.year - 1 else d.year

private val MOIS_COURT: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM", fr.perso.sante.ui.Langue.locale)

private fun heuresMin(h: Double): String {
    val m = (h * 60).toInt()
    return "${m / 60} h ${"%02d".format(m % 60)}"
}

// ---------------------------------------------------------------- Tuile de l'écran Jour

@Composable
internal fun TuileAnnee(modifier: Modifier, onClick: () -> Unit) {
    val annee = anneeDuBilan()
    Carte(modifier, accent = Acier.Jaune, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Acier.Jaune.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icone(Picto.TROPHEE, Acier.Jaune, 24.dp) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("Ton année $annee ›", "Your $annee ›"), style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                Petit(tx("Pas, séances, sommeil, cœur et poids : tes 12 mois en un coup d'œil.", "Steps, workouts, sleep, heart and weight: your 12 months at a glance."), taille = 12)
            }
        }
    }
}

@Composable
internal fun AnneeCompact(modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(Picto.TROPHEE, Acier.Jaune, tx("Bilan ›", "Review ›"), "${anneeDuBilan()}", null, tx("ton année", "your year"), modifier, onClick)
}

// ---------------------------------------------------------------- Écran

@Composable
fun BilanAnneeScreen(b: BilanAnnee?, vo2: List<Vo2Mois>?, onRetour: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Jour", "Today"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(tx("BILAN ${b?.annee ?: anneeDuBilan()}", "REVIEW ${b?.annee ?: anneeDuBilan()}"), tx("Ton année", "Your year"))
        if (b == null) {
            Carte(padding = 14.dp) { Petit(tx("Lecture de l'année en cours… (quelques secondes)", "Reading the year… (a few seconds)")) }
            return@Column
        }
        Petit(tx("Du ${b.debut.court()} au ${b.fin.court()}", "${b.debut.court()} to ${b.fin.court()}"), taille = 12)

        // Pas
        Carte(accent = Acier.Vert, padding = 14.dp) {
            TitreTuile(Picto.PAS, tx("Pas", "Steps"), Acier.Vert)
            Valeur(b.pasTotal.milliers(), tx("pas", "steps"), taille = 32, modifier = Modifier.padding(top = 8.dp))
            Petit(
                listOfNotNull(
                    b.km?.let { "≈ ${it.toLong().milliers()} km" },
                    b.pasMoyen?.let { tx("${it.toLong().milliers()} par jour", "${it.toLong().milliers()} a day") },
                ).joinToString(" · "),
                Acier.Vert, taille = 12,
            )
            if (b.pasParMois.isNotEmpty()) {
                Spacer(Modifier.size(10.dp))
                Barres(b.pasParMois, b.debut, b.fin, couleur = Acier.Vert, objectif = Reglages.OBJECTIF_PAS_FIXE.toDouble())
                Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Petit(MOIS_COURT.format(b.pasParMois.first().date), taille = 10, modifier = Modifier.weight(1f))
                    Petit(tx("moyenne par jour, mois par mois", "daily average, month by month"), taille = 10, modifier = Modifier.weight(2f))
                    Petit(MOIS_COURT.format(b.pasParMois.last().date), taille = 10)
                }
            }
            Ligne(tx("Objectif atteint", "Goal reached"), tx("${b.joursObjectif} jours sur ${b.joursAvecPas}", "${b.joursObjectif} days out of ${b.joursAvecPas}"))
            b.meilleurJour?.let { Ligne(tx("Meilleur jour", "Best day"), tx("${it.valeur.toLong().milliers()} pas · ${it.date.court()}", "${it.valeur.toLong().milliers()} steps · ${it.date.court()}")) }
        }

        // Séances
        Carte(accent = Acier.Orange, padding = 14.dp) {
            TitreTuile(Picto.RAQUETTE, tx("Séances", "Workouts"), Acier.Orange)
            val total = b.seances.fold(Duration.ZERO) { acc, w -> acc + w.duration }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Valeur("${b.seances.size}", tx("séances", "workouts"), taille = 32)
                Spacer(Modifier.width(16.dp))
                Valeur("${total.toHours()}", "h", taille = 24)
            }
            b.seances.groupBy { nomSport(it.type, it.title) }
                .map { (nom, ws) -> Triple(nom, ws.size, ws.fold(Duration.ZERO) { acc, w -> acc + w.duration }) }
                .sortedByDescending { it.second }
                .take(4)
                .forEach { (nom, n, d) -> Ligne(nom, "$n · ${d.toHours()} h ${"%02d".format(d.toMinutesPart())}") }
        }

        // Sommeil
        Carte(accent = Acier.Violet, padding = 14.dp) {
            TitreTuile(Picto.LUNE, tx("Sommeil", "Sleep"), Acier.Violet)
            Valeur(b.sommeilMoyH?.let { heuresMin(it) } ?: "–", tx("par nuit", "a night"), taille = 32, modifier = Modifier.padding(top = 8.dp))
            Ligne(tx("Nuits enregistrées", "Nights recorded"), "${b.nuits}")
            b.meilleureNuit?.let { Ligne(tx("Plus longue nuit", "Longest night"), "${heuresMin(it.valeur)} · ${it.date.court()}") }
        }

        // Cœur
        Carte(accent = Acier.Coeur, padding = 14.dp) {
            TitreTuile(Picto.COEUR, tx("FC au repos", "Resting HR"), Acier.Coeur)
            Evolution(b.fcReposDebut, b.fcReposFin, "bpm", 0, Acier.Coeur, baisseEnVert = true)
            b.fcReposMin?.let { Ligne(tx("La plus basse", "Lowest"), "${it.valeur.toInt()} bpm · ${it.date.court()}") }
        }

        // Poids
        if (b.poidsDebut != null && b.poidsFin != null) {
            Carte(accent = Acier.Cyan, padding = 14.dp) {
                TitreTuile(Picto.BALANCE, tx("Poids", "Weight"), Acier.Cyan)
                Evolution(b.poidsDebut, b.poidsFin, "kg", 1, Acier.Cyan, baisseEnVert = null)
            }
        }

        // VO2max
        val v = vo2.orEmpty().filter { it.date.year == b.annee }
        if (v.size >= 2) {
            Carte(accent = Acier.Cyan, padding = 14.dp) {
                TitreTuile(Picto.FORME, tx("VO2max estimé", "Estimated VO2max"), Acier.Cyan)
                Evolution(v.first().valeur, v.last().valeur, "ml/kg/min", 1, Acier.Cyan, baisseEnVert = false)
            }
        }

        Petit(tx("Calculé sur le téléphone à partir de Health Connect.", "Calculated on the phone from Health Connect."), taille = 11, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Ligne(nom: String, valeur: String) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(nom, Modifier.weight(1f), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
        Text(valeur, style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
    }
}

/**
 * Début d'année → fin d'année, et l'écart.
 * [baisseEnVert] : true si une baisse est une bonne nouvelle, false si c'est une hausse, null si neutre.
 */
@Composable
private fun Evolution(debut: Double?, fin: Double?, unite: String, decimales: Int, couleur: Color, baisseEnVert: Boolean?) {
    if (debut == null || fin == null) {
        Petit(tx("Pas assez de données cette année.", "Not enough data this year."), modifier = Modifier.padding(top = 8.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Petit(tx("Début d'année", "Start of year"), taille = 11)
            Valeur(debut.fr(decimales), unite, taille = 22)
        }
        Column(Modifier.weight(1f)) {
            Petit(tx("Maintenant", "Now"), taille = 11)
            Valeur(fin.fr(decimales), unite, taille = 22)
        }
    }
    val ecart = fin - debut
    val bon = when (baisseEnVert) {
        null -> null
        true -> ecart < 0
        false -> ecart > 0
    }
    Petit(
        signe(ecart, decimales, " $unite") + tx(" sur l'année", " over the year"),
        when (bon) { true -> Acier.Vert; false -> Acier.Orange; null -> couleur },
        Modifier.padding(top = 4.dp), taille = 12,
    )
}
