package fr.perso.sante.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.perso.sante.data.Demarrage
import fr.perso.sante.ui.components.BarreSegments
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.theme.Acier
import java.time.LocalDate

/** Les premiers jours : combien de données sont déjà là pour construire ta normale. */
object Apprentissage {
    /** Mis à jour à chaque lecture de Health Connect. */
    val etat = mutableStateOf<Demarrage?>(null)

    /** Jours de FC au repos qui manquent pour en avoir [besoin] ; null si c'est atteint ou inconnu. */
    fun manqueFc(besoin: Int): Int? {
        val d = etat.value ?: return null
        val manque = besoin - d.joursFc
        return if (manque > 0) manque else null
    }
}

/** « Données en cours d'arrivée : encore 3 jours avant ta normale. » */
fun phraseArrivee(manque: Int, unite: String): String =
    tx(
        "Données en cours d'arrivée : encore $manque $unite${if (manque > 1) "s" else ""} avant ta normale.",
        "Data on its way: $manque more ${uniteEn(unite)}${if (manque > 1) "s" else ""} before your baseline.",
    )

private fun uniteEn(unite: String): String = when (unite) {
    "jour" -> "day"
    "nuit" -> "night"
    else -> unite
}

private class Etape(val nom: String, val acquis: Int, val besoin: Int, val unite: String)

/** Carte du haut de l'écran Jour, tant que l'appli n'a pas 14 jours de données. */
@Composable
fun CarteApprentissage(modifier: Modifier = Modifier) {
    val d = Apprentissage.etat.value ?: return
    if (!d.enApprentissage || Reglages.APPRENTISSAGE_MASQUE) return
    val auj = LocalDate.now()
    val total = Demarrage.JOURS_NORMALE
    val acquis = d.acquis
    Carte(modifier, accent = Acier.Cyan, padding = 14.dp) {
        TitreTuile(Picto.TENDANCES, tx("L'appli apprend à te connaître", "The app is getting to know you"), Acier.Cyan)
        Petit(
            tx("Ta normale se construit jour après jour : $acquis jour${if (acquis > 1) "s" else ""} sur $total.", "Your baseline builds day by day: $acquis of $total days."),
            Acier.TexteDoux, Modifier.padding(top = 6.dp), taille = 13,
        )
        BarreSegments(
            listOf(acquis.toFloat() to Acier.Cyan, (total - acquis).toFloat() to Acier.Piste),
            8.dp, Modifier.padding(top = 8.dp),
        )
        val etapes = listOf(
            Etape(tx("Forme du jour", "Daily readiness"), d.joursFc, 5, "jour"),
            Etape(tx("Objectifs adaptatifs", "Adaptive goals"), d.joursPas, 7, "jour"),
            Etape(tx("Alerte FC au repos", "Resting HR alert"), d.joursFc, 10, "jour"),
            Etape(tx("Récupération nocturne", "Overnight recovery"), d.nuits, 15, "nuit"),
            Etape(tx("Tendances et saison", "Trends and season"), d.anciennete(auj), 90, "jour"),
        )
        etapes.forEachIndexed { i, e ->
            val manque = e.besoin - e.acquis
            Row(
                Modifier.fillMaxWidth().padding(top = if (i == 0) 10.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (manque <= 0) {
                    Petit("✓ ${e.nom}", Acier.Vert, Modifier.weight(1f), taille = 12)
                } else {
                    Petit(e.nom, Acier.TexteDoux, Modifier.weight(1f), taille = 12)
                    Petit(tx("encore $manque ${e.unite}${if (manque > 1) "s" else ""}", "$manque more ${uniteEn(e.unite)}${if (manque > 1) "s" else ""}"), Acier.Secondaire, taille = 12)
                }
            }
        }
        Petit(
            tx("Un jour compte quand ta montre a envoyé une FC au repos ou une nuit à Health Connect. ", "A day counts when your watch has sent a resting HR or a night to Health Connect. ") +
                tx("Cette carte disparaît d'elle-même au bout de $total jours.", "This card goes away by itself after $total days."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        )
        Petit(
            tx("Masquer", "Hide"),
            Acier.GlaceDouce,
            Modifier.padding(top = 6.dp).clickable { Reglages.masquerApprentissage() }.padding(vertical = 4.dp),
            taille = 12,
        )
    }
}
