package fr.perso.sante.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.perso.sante.data.BodyMeasure
import fr.perso.sante.ui.components.BarreSegments
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.jourRelatif
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx

@Composable
fun CompositionScreen(m: BodyMeasure?, delta30j: Double?, onRetour: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Jour", "Today"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(
            m?.let { tx("PESÉE ${it.time.jourRelatif().uppercase()} · ${it.time.heure()}", "WEIGH-IN ${it.time.jourRelatif().uppercase()} · ${it.time.heure()}") } ?: tx("AUCUNE PESÉE", "NO WEIGH-IN"),
            tx("Composition", "Body composition"),
        )
        if (m == null) {
            Carte { Petit(tx("Aucune pesée dans Health Connect sur les 12 derniers mois. La composition (masse grasse, muscle, eau) arrive si l'appli de ta balance l'envoie à Health Connect.", "No weigh-in in Health Connect over the last 12 months. Body composition (fat, muscle, water) arrives if your scale's app sends it to Health Connect.")) }
            return@Column
        }

        CompositionDetail(m, delta30j)
    }
}

/** Poids, répartition et tuiles de composition d'une pesée (réutilisé dans l'historique du poids). */
@Composable
fun CompositionDetail(m: BodyMeasure, delta30j: Double? = null, accent: androidx.compose.ui.graphics.Color? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Carte(relief = true, accent = accent) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Valeur(m.weightKg.fr(1), "kg", taille = 40, modifier = Modifier.weight(1f))
                delta30j?.let { Petit(tx("${signe(it, 1)} kg sur 30 j", "${signe(it, 1)} kg over 30 d"), Acier.GlaceDouce, taille = 13) }
            }
            val gras = m.fatKg
            val os = m.boneKg
            if (gras != null) {
                val reste = m.weightKg - gras - (os ?: 0.0)
                BarreSegments(
                    listOf(
                        gras.toFloat() to Acier.Bleu,
                        reste.toFloat() to Acier.TexteDoux,
                        (os ?: 0.0).toFloat() to Acier.BleuMoyen,
                    ),
                    hauteur = 12.dp, modifier = Modifier.padding(top = 12.dp),
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Petit(tx("Gras ${m.fatPercent!!.fr(1)} %", "Fat ${m.fatPercent!!.fr(1)}%"), taille = 11)
                    Petit(tx("Maigre hors os ${(reste / m.weightKg * 100).fr(1)} %", "Lean excl. bone ${(reste / m.weightKg * 100).fr(1)}%"), taille = 11)
                    if (os != null) Petit(tx("Os ${(os / m.weightKg * 100).fr(1)} %", "Bone ${(os / m.weightKg * 100).fr(1)}%"), taille = 11)
                }
            }
        }

        val tuiles = listOfNotNull(
            m.fatKg?.let { tx("Masse grasse", "Fat mass") to "${it.fr(1)} kg" },
            m.leanKg?.let { tx("Masse maigre", "Lean mass") to "${it.fr(1)} kg" },
            m.boneKg?.let { tx("Masse osseuse", "Bone mass") to "${it.fr(1)} kg" },
            m.waterKg?.let { tx("Eau", "Water") to "${it.fr(1)} kg" },
            m.bmrKcal?.let { tx("Métab. de base", "Basal metab.") to "${it.fr(0)} kcal" },
        )
        tuiles.chunked(3).forEach { ligne ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ligne.forEach { (nom, v) ->
                    Carte(Modifier.weight(1f), rayon = 16.dp, padding = 12.dp) {
                        Petit(nom, taille = 11)
                        Valeur(v, taille = 17, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                repeat(3 - ligne.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
