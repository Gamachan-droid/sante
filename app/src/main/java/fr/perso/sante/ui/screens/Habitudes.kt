package fr.perso.sante.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.ActiviteSommeil
import fr.perso.sante.data.GroupeNuits
import fr.perso.sante.data.NuitNote
import fr.perso.sante.ui.Journal
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.LocalDate
import kotlin.math.abs

private val COULEUR_JOURNAL = Acier.GlaceDouce

// ---------------------------------------------------------------- Journal (écran Jour)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TuileJournal(modifier: Modifier) {
    var hier by remember { mutableStateOf(false) }
    val d = LocalDate.now().minusDays(if (hier) 1 else 0)
    val coches = Journal.du(d)
    val rempli = Journal.rempli(d)
    Carte(modifier, accent = COULEUR_JOURNAL, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.CRAYON, tx("Journal", "Journal"), COULEUR_JOURNAL, Modifier.weight(1f))
            listOf(false to tx("Aujourd'hui", "Today"), true to tx("Hier", "Yesterday")).forEach { (h, nom) ->
                val choisi = h == hier
                Text(
                    nom,
                    Modifier.padding(start = 6.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (choisi) Acier.Selection else Color.Transparent)
                        .clickable { hier = h }.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = TextStyle(fontSize = 12.sp, color = if (choisi) Acier.Texte else Acier.Secondaire),
                )
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Journal.ETIQUETTES.forEach { e -> Pastille(e, e in coches) { Journal.basculer(d, e) } }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Petit(
                when {
                    coches.isNotEmpty() -> tx("${coches.size} noté${if (coches.size > 1) "s" else ""} · comparé à la nuit suivante", "${coches.size} logged · compared with the following night")
                    rempli -> tx("Journée sans rien de particulier ✓", "Nothing special today ✓")
                    else -> tx("Rien de noté pour l'instant", "Nothing logged yet")
                },
                taille = 11, modifier = Modifier.weight(1f),
            )
            if (!rempli) Text(
                tx("Rien de spécial", "Nothing special"),
                Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, Acier.Bord, RoundedCornerShape(10.dp))
                    .clickable { Journal.rienDeSpecial(d) }.padding(horizontal = 10.dp, vertical = 5.dp),
                style = TextStyle(fontSize = 12.sp, color = Acier.TexteDoux),
            )
        }
        // « Malade » coché aujourd'hui : on propose le mode repos.
        if (!hier && !Reglages.REPOS && coches.any { it.contains("malade", ignoreCase = true) || it.contains("sick", ignoreCase = true) }) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp))
                    .background(Acier.Violet.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Petit(tx("Mettre tes objectifs en pause ?", "Pause your goals?"), Acier.TexteDoux, Modifier.weight(1f), taille = 12)
                Text(
                    tx("Mode repos", "Rest mode"),
                    Modifier.clip(RoundedCornerShape(10.dp)).background(Acier.Selection)
                        .clickable { Reglages.repos(true) }.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = TextStyle(fontSize = 12.sp, color = Acier.Texte),
                )
            }
        }
    }
}

@Composable
private fun Pastille(nom: String, coche: Boolean, onClick: () -> Unit) {
    val forme = RoundedCornerShape(16.dp)
    Text(
        (if (coche) "✓ " else "") + nom,
        Modifier.clip(forme)
            .background(if (coche) COULEUR_JOURNAL.copy(alpha = 0.22f) else Acier.FondBas.copy(alpha = 0.4f))
            .border(1.dp, if (coche) COULEUR_JOURNAL else Acier.Bord, forme)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        style = TextStyle(fontSize = 13.sp, color = if (coche) Acier.Texte else Acier.TexteDoux),
    )
}

@Composable
internal fun JournalCompact(modifier: Modifier) {
    val d = LocalDate.now()
    val coches = Journal.du(d)
    TuileCompacte(
        Picto.CRAYON, COULEUR_JOURNAL, tx("Journal", "Journal"),
        "${coches.size}", if (coches.size > 1) tx("notés", "logged") else tx("noté", "logged"),
        when {
            coches.isNotEmpty() -> coches.joinToString(" · ")
            Journal.rempli(d) -> tx("rien de spécial", "nothing special")
            else -> tx("agrandis pour noter", "expand to log")
        },
        modifier,
    )
}

// ---------------------------------------------------------------- Activité de la journée → nuit suivante

@Composable
internal fun TuileActiviteSommeil(a: ActiviteSommeil?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Vert, padding = 14.dp) {
        TitreTuile(Picto.PAS, tx("Activité du jour et nuit suivante", "Daily activity and following night"), Acier.Vert)
        if (a == null) {
            Petit(tx("Calcul en cours… (90 jours de nuits)", "Calculating… (90 days of nights)"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        Petit(tx("Score moyen de la nuit qui suit, sur 90 jours", "Average score of the following night, over 90 days"), taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        if (a.parActivite.isEmpty()) {
            Petit(tx("Il faut au moins 9 journées avec une nuit notée.", "At least 9 days with a scored night are needed."), modifier = Modifier.padding(top = 6.dp))
        } else {
            a.parActivite.forEachIndexed { i, g ->
                LigneGroupe(
                    g, listOf(Acier.Glace, Acier.Vert.copy(alpha = 0.7f), Acier.Vert)[i],
                    listOfNotNull(
                        g.pasMoy?.let { tx("≈ ${it.toLong().milliers()} pas", "≈ ${it.toLong().milliers()} steps") },
                        g.activiteMoy?.let { tx("${it.toInt()} min actives", "${it.toInt()} active min") },
                    ).joinToString(" · "),
                )
            }
            val calme = a.parActivite.first().score
            val actif = a.parActivite.last().score
            if (calme != null && actif != null) ConstatH(
                if (abs(actif - calme) < 3) tx("Ton niveau d'activité de la journée change peu la qualité de ta nuit.", "Your activity level during the day barely changes how well you sleep.")
                else tx(
                    "Après une journée active, ton score de nuit est de ${actif.toInt()} contre ${calme.toInt()} après une journée calme " +
                        "(${signe(actif - calme, 0)} points).",
                    "After an active day, your night score is ${actif.toInt()} versus ${calme.toInt()} after a quiet day " +
                        "(${signe(actif - calme, 0)} points).",
                )
            )
        }
        if (a.parSeance.isNotEmpty()) {
            Petit(tx("Et selon les séances", "And by workout"), taille = 12, modifier = Modifier.padding(top = 14.dp))
            a.parSeance.forEach { g ->
                LigneGroupe(
                    g,
                    when (g.nom) { tx("Séance le soir", "Evening workout") -> Acier.Orange; tx("Séance en journée", "Daytime workout") -> Acier.Jaune; else -> Acier.Glace },
                    null,
                )
            }
            val soir = a.parSeance.firstOrNull { it.nom == tx("Séance le soir", "Evening workout") }?.score
            val sans = a.parSeance.firstOrNull { it.nom == tx("Pas de séance", "No workout") }?.score
            if (soir != null && sans != null) ConstatH(
                if (abs(soir - sans) < 3) tx("Une séance le soir ne change presque pas ton score de nuit.", "An evening workout barely changes your night score.")
                else tx(
                    "Après une séance le soir, ton score de nuit est ${if (soir < sans) "plus bas" else "plus haut"} " +
                        "de ${abs(soir - sans).toInt()} points en moyenne.",
                    "After an evening workout, your night score is ${abs(soir - sans).toInt()} points " +
                        "${if (soir < sans) "lower" else "higher"} on average.",
                )
            )
        }
    }
}

/** Un groupe : nom, nombre de jours, barre du score, durée et profond. */
@Composable
private fun LigneGroupe(g: GroupeNuits, couleur: Color, detail: String?) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.nom, Modifier.weight(1f), style = TextStyle(fontSize = 13.sp, color = Acier.TexteDoux))
            Petit(tx("${g.jours} j", "${g.jours} d"), taille = 11)
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Acier.Piste)) {
                Box(
                    Modifier.fillMaxWidth(((g.score ?: 0.0) / 100).toFloat().coerceIn(0f, 1f)).fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp)).background(couleur),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                g.score?.toInt()?.toString() ?: "–", Modifier.width(30.dp),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
            )
        }
        val infos = listOfNotNull(
            detail?.takeIf { it.isNotBlank() },
            g.dureeH?.let { val m = (it * 60).toInt(); tx("nuit ", "night ") + "${m / 60} h ${"%02d".format(m % 60)}" },
            g.profondMin?.let { tx("profond ${it.toInt()} min", "deep ${it.toInt()} min") },
        )
        if (infos.isNotEmpty()) Petit(infos.joinToString(" · "), taille = 11)
    }
}

@Composable
internal fun ActiviteSommeilCompact(a: ActiviteSommeil?, modifier: Modifier) {
    val calme = a?.parActivite?.firstOrNull()?.score
    val actif = a?.parActivite?.lastOrNull()?.score
    val ecart = if (calme != null && actif != null) actif - calme else null
    TuileCompacte(
        Picto.PAS, Acier.Vert, tx("Activité × nuit", "Activity × night"),
        ecart?.let { signe(it, 0) } ?: "–", if (ecart != null) "pts" else null,
        if (ecart != null) tx("score après une journée active", "score after an active day") else if (a == null) tx("calcul…", "calculating…") else tx("pas assez de nuits", "not enough nights"),
        modifier,
    ) {
        val s = a?.parActivite.orEmpty().map { (it.score ?: 0.0).toFloat() }
        if (s.isNotEmpty()) MiniBarres(s, Acier.Vert)
    }
}

// ---------------------------------------------------------------- Habitudes → nuit suivante

/** L'effet d'une habitude sur la nuit suivante : écart de score et de VFC (en %). */
private data class Impact(val nom: String, val avec: Int, val sans: Int, val ecartScore: Double, val ecartVfcPct: Double?)

private const val MIN_JOURS = 3

private fun impacts(journal: Map<LocalDate, Set<String>>, notes: Map<LocalDate, NuitNote>): List<Impact> {
    // Journées remplies dont la nuit suivante a un score.
    val jours = journal.filterKeys { notes[it.plusDays(1)] != null }
    val noms = (Journal.ETIQUETTES + jours.values.flatten()).distinct()
    return noms.mapNotNull { nom ->
        val avec = jours.filterValues { nom in it }.keys.mapNotNull { notes[it.plusDays(1)] }
        val sans = jours.filterValues { nom !in it }.keys.mapNotNull { notes[it.plusDays(1)] }
        if (avec.size < MIN_JOURS || sans.size < MIN_JOURS) return@mapNotNull null
        val vA = avec.mapNotNull { it.vfc }
        val vS = sans.mapNotNull { it.vfc }
        Impact(
            nom, avec.size, sans.size,
            avec.map { it.score }.average() - sans.map { it.score }.average(),
            if (vA.size >= MIN_JOURS && vS.size >= MIN_JOURS && vS.average() > 0) (vA.average() / vS.average() - 1) * 100 else null,
        )
    }.sortedBy { it.ecartScore }
}

@Composable
internal fun TuileHabitudes(notes: Map<LocalDate, NuitNote>?, modifier: Modifier) {
    Carte(modifier, accent = COULEUR_JOURNAL, padding = 14.dp) {
        TitreTuile(Picto.CRAYON, tx("Habitudes et nuit suivante", "Habits and following night"), COULEUR_JOURNAL)
        if (notes == null) {
            Petit(tx("Calcul en cours…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        val journal = Journal.tout()
        val liste = impacts(journal, notes)
        Petit(
            tx(
                "${journal.size} journée${if (journal.size > 1) "s" else ""} notée${if (journal.size > 1) "s" else ""} dans le journal · " +
                    "score de la nuit et VFC, avec et sans chaque habitude",
                "${journal.size} day${if (journal.size > 1) "s" else ""} logged in the journal · " +
                    "night score and HRV, with and without each habit",
            ),
            taille = 13, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        )
        if (liste.isEmpty()) {
            Petit(
                tx("Note ton journal quelques jours (tuile Journal sur l'écran Jour). ", "Log your journal for a few days (Journal tile on the Today screen). ") +
                    tx("Il faut au moins $MIN_JOURS jours avec et $MIN_JOURS jours sans une habitude pour la comparer.", "At least $MIN_JOURS days with and $MIN_JOURS days without a habit are needed to compare it."),
                modifier = Modifier.padding(top = 6.dp), taille = 12,
            )
            return@Carte
        }
        liste.forEach { i ->
            val couleur = when {
                i.ecartScore <= -5 -> Acier.Coeur
                i.ecartScore < -2 -> Acier.Orange
                i.ecartScore >= 3 -> Acier.Vert
                else -> Acier.Glace
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(i.nom, style = TextStyle(fontSize = 14.sp, color = Acier.Texte))
                    Petit(tx("${i.avec} j avec · ${i.sans} j sans", "${i.avec} d with · ${i.sans} d without"), taille = 11)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${signe(i.ecartScore, 0)} pts",
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = couleur),
                    )
                    i.ecartVfcPct?.let { Petit(tx("VFC ${signe(it, 0)} %", "HRV ${signe(it, 0)}%"), taille = 11) }
                }
            }
        }
        val pire = liste.first()
        if (pire.ecartScore <= -3) ConstatH(
            tx("${pire.nom} est l'habitude qui pèse le plus sur ta nuit : ${abs(pire.ecartScore).toInt()} points de moins en moyenne.", "${pire.nom} is the habit that weighs most on your night: ${abs(pire.ecartScore).toInt()} points lower on average.")
        )
        Petit(
            tx("À lire comme une tendance : plus tu notes de jours, plus c'est fiable.", "Read it as a trend: the more days you log, the more reliable it gets."),
            taille = 10, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
internal fun HabitudesCompact(notes: Map<LocalDate, NuitNote>?, modifier: Modifier) {
    val liste = if (notes == null) emptyList() else impacts(Journal.tout(), notes)
    val pire = liste.firstOrNull()
    TuileCompacte(
        Picto.CRAYON, COULEUR_JOURNAL, tx("Habitudes", "Habits"),
        pire?.let { signe(it.ecartScore, 0) } ?: "–", if (pire != null) "pts" else null,
        pire?.nom ?: if (notes == null) tx("calcul…", "calculating…") else tx("journal à remplir", "journal to fill in"),
        modifier,
    ) {
        if (liste.isNotEmpty()) MiniBarres(liste.map { abs(it.ecartScore).toFloat() }, COULEUR_JOURNAL)
    }
}

@Composable
private fun ConstatH(texte: String) {
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(Acier.FondBas.copy(alpha = 0.45f)).padding(12.dp),
    ) {
        Text(texte, style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp, color = Acier.TexteDoux))
    }
}
