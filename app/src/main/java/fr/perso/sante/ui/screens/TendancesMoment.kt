package fr.perso.sante.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Mesure
import fr.perso.sante.data.TendanceMoment
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx

private fun couleurTendance(t: TendanceMoment): Color = when (t.positive) {
    true -> Acier.Vert
    false -> Acier.Orange
    null -> Acier.Glace
}

@Composable
internal fun TuileTendancesMoment(liste: List<TendanceMoment>?, modifier: Modifier, onMesure: (Mesure) -> Unit) {
    Carte(modifier, accent = Acier.Glace, padding = 14.dp) {
        TitreTuile(Picto.TENDANCES, tx("Tendances du moment", "Current trends"), Acier.Glace)
        when {
            liste == null -> Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            liste.isEmpty() -> Petit(
                tx("Rien de marquant : tu es dans tes habitudes. Les tendances comparent tes 4 dernières semaines à ton année ", "Nothing notable: you're in your usual range. Trends compare your last 4 weeks with your year ") +
                    tx("(il faut au moins 3 mois de données).", "(at least 3 months of data are needed)."),
                modifier = Modifier.padding(top = 10.dp), taille = 12,
            )
            else -> liste.take(3).forEach { t ->
                val couleur = couleurTendance(t)
                val mesure = t.indicateur.mesure
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp)
                        .then(if (mesure != null) Modifier.clickable { onMesure(mesure) } else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (t.hausse) "↗" else "↘",
                        style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = couleur),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            t.titre + if (mesure != null) " ›" else "",
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                        )
                        Petit(t.phrase.substringAfter(": "), taille = 12)
                    }
                    Spacer(Modifier.width(10.dp))
                    val pts = t.semaines.mapIndexedNotNull { i, v -> v?.let { i to it } }
                    if (pts.size >= 2) {
                        Column(Modifier.width(64.dp)) {
                            MiniCourbe(
                                pts.map { it.first / (t.semaines.size - 1f).coerceAtLeast(1f) },
                                pts.map { it.second.toFloat() }, couleur,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TendancesMomentCompact(liste: List<TendanceMoment>?, modifier: Modifier) {
    val premiere = liste?.firstOrNull()
    TuileCompacte(
        Picto.TENDANCES, premiere?.let { couleurTendance(it) } ?: Acier.Glace, tx("Du moment", "Current"),
        liste?.size?.toString() ?: "–", if (liste != null) (if (liste.size > 1) tx("tendances", "trends") else tx("tendance", "trend")) else null,
        when {
            liste == null -> tx("calcul…", "calculating…")
            premiere == null -> tx("rien de marquant", "nothing notable")
            else -> premiere.titre
        },
        modifier,
    )
}
