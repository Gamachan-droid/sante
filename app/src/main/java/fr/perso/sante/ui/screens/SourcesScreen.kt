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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.SourceInfo
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.jourRelatif
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx

/** Diagnostic : ce que Health Connect contient vraiment, type par type, et qui l'a écrit. */
@Composable
fun SourcesScreen(sources: List<SourceInfo>?, onRelire: () -> Unit, onRetour: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.heightIn(min = 44.dp).clickable(onClick = onRetour),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icone(Picto.RETOUR, Acier.GlaceDouce, 18.dp)
            Spacer(Modifier.width(4.dp))
            Petit(tx("Réglages", "Settings"), Acier.GlaceDouce, taille = 13)
        }
        EnTete(tx("CONTENU DE HEALTH CONNECT", "HEALTH CONNECT CONTENTS"), "Sources")

        Button(
            onClick = onRelire,
            enabled = sources != null,
            colors = ButtonDefaults.buttonColors(containerColor = Acier.Selection, contentColor = Acier.Texte),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icone(Picto.SYNCHRO, Acier.Texte, 16.dp)
            Spacer(Modifier.width(8.dp))
            Text(tx("Relire maintenant", "Read again now"), fontSize = 14.sp)
        }

        if (sources == null) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Acier.Glace)
            }
            return@Column
        }

        Carte(rayon = 18.dp, padding = 0.dp) {
            sources.forEachIndexed { i, s ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Acier.Piste))
                LigneSource(s)
            }
        }
        Petit(
            tx("Poids et composition : sur 12 mois. Autres données : sur 30 jours. ", "Weight and composition: over 12 months. Other data: over 30 days. ") +
                tx("Une ligne à 0 veut dire que la donnée n'arrive pas dans Health Connect : ", "A line at 0 means the data isn't reaching Health Connect: ") +
                tx("le réglage est à faire dans l'appli de l'appareil (montre, balance…).", "the setting is in the device's app (watch, scale…)."),
            taille = 12,
        )
    }
}

@Composable
private fun LigneSource(s: SourceInfo) {
    val vide = s.nombre == 0
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (vide) Acier.Coeur else Acier.Glace))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.nom, style = TextStyle(fontSize = 14.sp, color = if (vide) Acier.Secondaire else Acier.Texte))
            Petit(
                if (vide) tx("aucune donnée sur ", "no data over ") + (if (s.jours > 30) tx("12 mois", "12 months") else tx("30 jours", "30 days"))
                else listOfNotNull(
                    s.derniere?.let { tx("dernière : ${it.jourRelatif()} ${it.heure()}", "latest: ${it.jourRelatif()} ${it.heure()}") },
                    s.applis.joinToString(", ").takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                taille = 11,
            )
        }
        if (!vide) {
            Text(s.nombre.toLong().milliers(), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
        }
    }
}
