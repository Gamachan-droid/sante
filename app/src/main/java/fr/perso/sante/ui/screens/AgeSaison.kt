package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import fr.perso.sante.data.AgePhysio
import fr.perso.sante.data.MoisRecup
import fr.perso.sante.data.SaisonRecup
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val MOIS_COURT: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMM", fr.perso.sante.ui.Langue.locale)
private val MOIS_LONG: DateTimeFormatter get() = DateTimeFormatter.ofPattern("MMMM", fr.perso.sante.ui.Langue.locale)

// ---------------------------------------------------------------- Âge physiologique

private fun profilManquant(): Boolean = Reglages.NAISSANCE == null || Reglages.HOMME == null

@Composable
internal fun TuileAgePhysio(a: AgePhysio?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Cyan, padding = 14.dp) {
        TitreTuile(Picto.FORME, tx("Âge physiologique", "Fitness age"), Acier.Cyan)
        when {
            profilManquant() -> {
                Petit(tx("Renseigne ton année de naissance et ton sexe dans ⚙ pour l'estimer.", "Enter your year of birth and sex in ⚙ to estimate it."), modifier = Modifier.padding(top = 10.dp))
                return@Carte
            }
            a == null -> {
                Petit(tx("Calcul… (il faut une VO2max estimée)", "Calculating… (an estimated VO2max is needed)"), modifier = Modifier.padding(top = 10.dp))
                return@Carte
            }
        }
        val age = a!!
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Text("${age.age}", style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
            Petit(tx(" ans", " yrs"), taille = 14, modifier = Modifier.padding(bottom = 7.dp))
        }
        Petit(tx("âge estimé d'après ta forme physique", "estimated age based on your fitness"), taille = 11)
        // Les critères : vert s'il te rajeunit, orange s'il te vieillit.
        age.criteres.forEach { c ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val couleur = when (c.rajeunit) {
                    true -> Acier.Vert
                    false -> Acier.Orange
                    null -> Acier.Secondaire
                }
                Box(Modifier.size(8.dp).clip(CircleShape).background(couleur))
                Spacer(Modifier.width(8.dp))
                Text(c.nom, Modifier.weight(1f), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
                Petit(c.detail, taille = 12)
            }
        }
        val m = age.parMois
        if (m.size >= 2) {
            MiniCourbe(m.indices.map { it / (m.size - 1f) }, m.map { it.value.toFloat() }, Acier.Cyan, Modifier.padding(top = 10.dp))
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                Petit(MOIS_COURT.format(m.first().date), taille = 10, modifier = Modifier.weight(1f))
                Petit(MOIS_COURT.format(m.last().date), taille = 10)
            }
        }
        Petit(
            tx("Point vert : ce critère te rajeunit · orange : il te vieillit. La VO2max pèse le plus. Estimation indicative.", "Green dot: this factor makes you younger · orange: it ages you. VO2max weighs the most. Indicative estimate."),
            taille = 10, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
internal fun AgePhysioCompact(a: AgePhysio?, modifier: Modifier) {
    TuileCompacte(
        Picto.FORME, Acier.Cyan, tx("Âge physio", "Fitness age"),
        a?.age?.toString() ?: "–", if (a != null) tx("ans", "yrs") else null,
        when {
            profilManquant() -> tx("profil à remplir dans ⚙", "fill in your profile in ⚙")
            a == null -> tx("calcul…", "calculating…")
            else -> tx("âge estimé", "estimated age")
        },
        modifier,
    ) {
        val m = a?.parMois.orEmpty()
        if (m.size >= 2) MiniCourbe(m.indices.map { it / (m.size - 1f) }, m.map { it.value.toFloat() }, Acier.Cyan)
    }
}

// ---------------------------------------------------------------- Saison et récupération

/** La tuile n'apparaît qu'à partir de 3 mois de données. */
internal fun saisonAffichable(s: SaisonRecup?): Boolean = s != null && s.mois.size >= 3

private fun phraseSaison(s: SaisonRecup): String? {
    val pire = s.pire ?: return null
    val meilleur = s.meilleur ?: return null
    fun details(m: MoisRecup): String = listOfNotNull(
        m.fcRepos?.let { f -> s.moyFc?.let { tx("FC repos ${signeEntier(f - it)} bpm", "resting HR ${signeEntier(f - it)} bpm") } },
        m.sommeilH?.let { h -> s.moySommeil?.let { tx("sommeil ${signeEntier((h - it) * 60)} min", "sleep ${signeEntier((h - it) * 60)} min") } },
        m.vfc?.let { v -> s.moyVfc?.let { tx("VFC ${signeEntier(v - it)} ms", "HRV ${signeEntier(v - it)} ms") } },
    ).joinToString(", ")
    return tx("Tu récupères le moins bien en ${MOIS_LONG.format(pire.mois)} (${details(pire)}), ", "You recover least well in ${MOIS_LONG.format(pire.mois)} (${details(pire)}), ") +
        tx("le mieux en ${MOIS_LONG.format(meilleur.mois)}.", "best in ${MOIS_LONG.format(meilleur.mois)}.")
}

private fun signeEntier(v: Double): String {
    val n = Math.round(v)
    return if (n > 0) "+$n" else if (n < 0) "−${abs(n)}" else "±0"
}

/** Une ligne de barres autour de la moyenne : au-dessus ou au-dessous, vert si c'est mieux, orange si c'est moins bien. */
@Composable
private fun LigneEcarts(nom: String, valeurs: List<Double?>, moyenne: Double, plusHautEstMieux: Boolean, unite: String) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Petit(nom, Acier.TexteDoux, Modifier.weight(1f), taille = 12)
            Petit(tx("moyenne $unite", "average $unite"), taille = 11)
        }
        val ecartMax = valeurs.filterNotNull().maxOfOrNull { abs(it - moyenne) }?.takeIf { it > 0 } ?: 1.0
        Canvas(Modifier.fillMaxWidth().height(36.dp).padding(top = 4.dp)) {
            val n = valeurs.size.coerceAtLeast(1)
            val pas = size.width / n
            val l = pas * 0.6f
            val milieu = size.height / 2
            drawLine(Acier.Piste, Offset(0f, milieu), Offset(size.width, milieu), 1.dp.toPx())
            valeurs.forEachIndexed { i, v ->
                if (v == null) return@forEachIndexed
                val e = v - moyenne
                val h = (abs(e) / ecartMax * (milieu - 2)).toFloat().coerceAtLeast(2f)
                val mieux = if (plusHautEstMieux) e >= 0 else e <= 0
                val c = if (mieux) Acier.Vert else Acier.Orange
                val y = if (e >= 0) milieu - h else milieu
                drawRoundRect(c.copy(alpha = 0.8f), Offset(i * pas + (pas - l) / 2, y), Size(l, h), CornerRadius(2.dp.toPx()))
            }
        }
    }
}

@Composable
internal fun TuileSaison(s: SaisonRecup?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Glace, padding = 14.dp) {
        TitreTuile(Picto.TENDANCES, tx("Saison et récupération", "Season and recovery"), Acier.Glace)
        if (s == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        phraseSaison(s)?.let {
            Text(it, Modifier.padding(top = 8.dp), style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.Texte))
        }
        val mois = s.mois
        s.moyFc?.let { LigneEcarts(tx("FC au repos", "Resting HR"), mois.map { m -> m.fcRepos }, it, false, "${it.fr(0)} bpm") }
        s.moySommeil?.let { moy ->
            val min = (moy * 60).toInt()
            LigneEcarts(tx("Sommeil", "Sleep"), mois.map { m -> m.sommeilH }, moy, true, "${min / 60} h ${"%02d".format(min % 60)}")
        }
        s.moyVfc?.let { LigneEcarts(tx("VFC", "HRV"), mois.map { m -> m.vfc }, it, true, "${it.fr(0)} ms") }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            mois.forEach { m ->
                Text(
                    MOIS_COURT.format(m.mois).take(1).uppercase(), Modifier.weight(1f),
                    style = TextStyle(fontSize = 10.sp, color = Acier.Secondaire, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                )
            }
        }
        Petit(
            tx("Chaque mois face à ta moyenne sur la période : vert quand tu récupères mieux, orange quand c'est moins bien.", "Each month versus your average over the period: green when you recover better, orange when it's worse."),
            taille = 10, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
internal fun SaisonCompact(s: SaisonRecup?, modifier: Modifier) {
    TuileCompacte(
        Picto.TENDANCES, Acier.Glace, tx("Saison", "Season"),
        s?.meilleur?.let { MOIS_COURT.format(it.mois) } ?: "–", null,
        s?.pire?.let { tx("meilleur mois · le moins bon : ${MOIS_COURT.format(it.mois)}", "best month · worst: ${MOIS_COURT.format(it.mois)}") } ?: tx("calcul…", "calculating…"),
        modifier,
    ) {
        val n = s?.mois.orEmpty().mapNotNull { it.fcRepos }
        if (n.size >= 2) MiniCourbe(n.indices.map { it / (n.size - 1f) }, n.map { it.toFloat() }, Acier.Glace)
    }
}
