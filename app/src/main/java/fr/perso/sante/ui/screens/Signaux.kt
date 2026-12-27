package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.Calories
import fr.perso.sante.data.EtatVfc
import fr.perso.sante.data.EtatFcNuit
import fr.perso.sante.data.NuitFc
import fr.perso.sante.data.RecupNocturne
import fr.perso.sante.data.Point
import fr.perso.sante.data.SignauxNuit
import fr.perso.sante.data.Vigilance
import fr.perso.sante.ui.components.Barres
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.MiniBarres
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.court
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

// ---------------------------------------------------------------- Statut VFC

private fun couleurVfc(e: EtatVfc): Color = when (e) {
    EtatVfc.EQUILIBRE -> Acier.Vert
    EtatVfc.DESEQUILIBRE -> Acier.Orange
    EtatVfc.BAS -> Acier.Coeur
    EtatVfc.CALIBRAGE -> Acier.Glace
}

private fun phraseVfc(e: EtatVfc): String = when (e) {
    EtatVfc.EQUILIBRE -> tx("Ta VFC est dans ta plage habituelle : ton corps récupère bien.", "Your HRV is within your usual range: your body is recovering well.")
    EtatVfc.DESEQUILIBRE -> tx("Ta VFC sort de ta plage habituelle : fatigue, stress, alcool ou grosse charge récente ?", "Your HRV is outside your usual range: tiredness, stress, alcohol or a heavy recent load?")
    EtatVfc.BAS -> tx("Ta VFC est nettement sous ta plage : récupération en retard, privilégie une journée calme.", "Your HRV is well below your range: recovery is lagging, favour a quiet day.")
    EtatVfc.CALIBRAGE -> tx("Il faut environ 3 semaines de nuits avec la VFC pour établir ta plage habituelle.", "It takes about 3 weeks of nights with HRV to set your usual range.")
}

// ---------------------------------------------------------------- Récupération nocturne (sans VFC)

private fun couleurFcNuit(e: EtatFcNuit): Color = when (e) {
    EtatFcNuit.BASSE, EtatFcNuit.EQUILIBRE -> Acier.Vert
    EtatFcNuit.HAUTE -> Acier.Orange
    EtatFcNuit.ELEVEE -> Acier.Coeur
    EtatFcNuit.CALIBRAGE -> Acier.Glace
}

private fun phraseFcNuit(e: EtatFcNuit): String = when (e) {
    EtatFcNuit.BASSE -> tx("Ton cœur est descendu plus bas que d'habitude cette nuit : très bonne récupération.", "Your heart went lower than usual last night: very good recovery.")
    EtatFcNuit.EQUILIBRE -> tx("Ta FC de la nuit est dans ta plage habituelle : ton corps récupère bien.", "Your overnight HR is within your usual range: your body is recovering well.")
    EtatFcNuit.HAUTE -> tx("Ta FC de la nuit est un peu haute : séance tardive, alcool, repas lourd ou fatigue ?", "Your overnight HR is a bit high: late workout, alcohol, heavy meal or tiredness?")
    EtatFcNuit.ELEVEE -> tx("Ta FC de la nuit est nettement au-dessus de ta plage : récupération en retard, journée calme conseillée.", "Your overnight HR is well above your range: recovery is lagging, a quiet day is suggested.")
    EtatFcNuit.CALIBRAGE -> tx("Il faut environ 2 semaines de nuits pour établir ta plage habituelle.", "It takes about 2 weeks of nights to set your usual range.")
}

private fun heureCourte(n: NuitFc): String {
    val z = n.heure.atZone(java.time.ZoneId.systemDefault())
    return "%d h %02d".format(z.hour, z.minute)
}

/** Le moment du point bas : tôt dans la nuit, c'est bon signe. */
private fun phrasePointBas(n: NuitFc): String = when {
    n.fraction <= 0.5 -> tx("Point bas à ${heureCourte(n)}, dans la première moitié de la nuit : bon signe.", "Lowest point at ${heureCourte(n)}, in the first half of the night: a good sign.")
    n.fraction <= 0.75 -> tx("Point bas à ${heureCourte(n)}, plutôt tard dans la nuit.", "Lowest point at ${heureCourte(n)}, rather late in the night.")
    else -> tx("Point bas à ${heureCourte(n)}, juste avant le réveil : le corps a mis du temps à se poser (séance tardive, alcool, repas, maladie ?).", "Lowest point at ${heureCourte(n)}, just before waking: your body took a while to settle (late workout, alcohol, meal, illness?).")
}

@Composable
private fun ContenuRecup(r: RecupNocturne, couleur: Color) {
    Text(
        r.etat.libelle, Modifier.padding(top = 6.dp),
        style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = couleur),
    )
    Petit(phraseFcNuit(r.etat), taille = 12, modifier = Modifier.padding(top = 2.dp))
    if (r.etat == EtatFcNuit.CALIBRAGE) {
        val manque = (15 - r.nuits.size).coerceAtLeast(1)
        Petit(fr.perso.sante.ui.phraseArrivee(manque, "nuit"), Acier.Cyan, Modifier.padding(top = 4.dp), taille = 12)
    }
    r.derniere?.let { Petit(phrasePointBas(it), Acier.TexteDoux, Modifier.padding(top = 4.dp), taille = 12) }
    val auj = LocalDate.now()
    CourbeBande(r.nuits, auj.minusDays(29), auj, r.plageBasse, r.plageHaute, couleur, Modifier.padding(top = 10.dp))
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Petit(auj.minusDays(29).court(), taille = 10, modifier = Modifier.weight(1f))
        Petit(auj.court(), taille = 10)
    }
    val b = r.plageBasse
    val h = r.plageHaute
    val plage = if (b != null && h != null) tx("plage habituelle ${b.fr(0)} à ${h.fr(0)} bpm (bande)", "usual range ${b.fr(0)} to ${h.fr(0)} bpm (band)") else tx("plage en cours de calcul", "range being calculated")
    Petit(
        tx("FC la plus basse de chaque nuit (moyenne sur 10 min) · $plage. ", "Lowest HR of each night (10-min average) · $plage. ") +
            tx("Ta montre n'envoie pas de VFC : la FC de la nuit la remplace comme signe de récupération.", "Your watch doesn't send HRV: overnight HR stands in as a recovery sign."),
        taille = 10, modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
internal fun TuileVfc(s: SignauxNuit?, modifier: Modifier) {
    val r = s?.recup
    if (s != null && s.vfc.nuits.isEmpty() && r != null) {
        val couleur = couleurFcNuit(r.etat)
        Carte(modifier, accent = couleur, padding = 14.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TitreTuile(Picto.COEUR, tx("Récupération nocturne", "Overnight recovery"), couleur, Modifier.weight(1f))
                r.derniere?.let { Valeur(it.bas.fr(0), "bpm", taille = 20) }
            }
            ContenuRecup(r, couleur)
        }
        return
    }
    val v = s?.vfc
    val couleur = v?.let { couleurVfc(it.etat) } ?: Acier.Glace
    Carte(modifier, accent = couleur, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.VFC, tx("Statut VFC", "HRV status"), couleur, Modifier.weight(1f))
            v?.moyenne7?.let { Valeur(it.fr(0), "ms", taille = 20) }
        }
        if (v == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        if (v.nuits.isEmpty()) {
            Petit(tx("Pas de VFC dans Health Connect. Toutes les montres ne la mesurent pas, et toutes les applis ne l'envoient pas.", "No HRV in Health Connect. Not every watch measures it, and not every app sends it."), modifier = Modifier.padding(top = 10.dp), taille = 12)
            return@Carte
        }
        Text(
            v.etat.libelle, Modifier.padding(top = 6.dp),
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = couleur),
        )
        Petit(phraseVfc(v.etat), taille = 12, modifier = Modifier.padding(top = 2.dp))
        if (v.etat == EtatVfc.CALIBRAGE) {
            val manque = (21 - v.nuits.size).coerceAtLeast(1)
            Petit(fr.perso.sante.ui.phraseArrivee(manque, "nuit"), Acier.Cyan, Modifier.padding(top = 4.dp), taille = 12)
        }
        val auj = LocalDate.now()
        CourbeBande(v.nuits, auj.minusDays(29), auj, v.plageBasse, v.plageHaute, couleur, Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Petit(auj.minusDays(29).court(), taille = 10, modifier = Modifier.weight(1f))
            Petit(auj.court(), taille = 10)
        }
        val b = v.plageBasse
        val h = v.plageHaute
        val plage = if (b != null && h != null) tx("plage habituelle ${b.fr(0)} à ${h.fr(0)} ms (bande)", "usual range ${b.fr(0)} to ${h.fr(0)} ms (band)") else tx("plage en cours de calcul", "range being calculated")
        Petit(tx("Moyenne des 7 dernières nuits · $plage", "Average of the last 7 nights · $plage"), taille = 10, modifier = Modifier.padding(top = 6.dp))
        r?.derniere?.let { n ->
            Petit(
                tx("FC la plus basse cette nuit : ${n.bas.fr(0)} bpm", "Lowest HR last night: ${n.bas.fr(0)} bpm") + (r?.habituelle?.let { tx(" (habituelle ${it.fr(0)})", " (usual ${it.fr(0)})") } ?: "") +
                    ". " + phrasePointBas(n),
                Acier.TexteDoux, Modifier.padding(top = 6.dp), taille = 11,
            )
        }
    }
}

@Composable
internal fun VfcCompact(s: SignauxNuit?, modifier: Modifier) {
    val r = s?.recup
    if (s != null && s.vfc.nuits.isEmpty() && r != null) {
        val couleur = couleurFcNuit(r.etat)
        TuileCompacte(
            Picto.COEUR, couleur, tx("Récup. nuit", "Night recov."),
            r.derniere?.bas?.fr(0) ?: "–", "bpm",
            if (r.etat == EtatFcNuit.CALIBRAGE) tx("encore ${(15 - r.nuits.size).coerceAtLeast(1)} nuit(s)", "${(15 - r.nuits.size).coerceAtLeast(1)} more night(s)")
            else r.etat.libelle + (r.derniere?.let { tx(" · point bas ${heureCourte(it)}", " · low at ${heureCourte(it)}") } ?: ""),
            modifier,
        ) {
            val n = r.nuits
            if (n.size >= 2) MiniCourbe(n.indices.map { it / (n.size - 1f) }, n.map { it.value.toFloat() }, couleur)
        }
        return
    }
    val v = s?.vfc
    val couleur = v?.let { couleurVfc(it.etat) } ?: Acier.Glace
    TuileCompacte(
        Picto.VFC, couleur, tx("VFC", "HRV"),
        v?.moyenne7?.fr(0) ?: "–", "ms",
        if (v == null) tx("calcul…", "calculating…") else if (v.nuits.isEmpty()) tx("pas de données", "no data") else v.etat.libelle,
        modifier,
    ) {
        val n = v?.nuits.orEmpty()
        if (n.size >= 2) MiniCourbe(n.indices.map { it / (n.size - 1f) }, n.map { it.value.toFloat() }, couleur)
    }
}

/** Valeurs par nuit sur une période, avec la plage habituelle en bande. */
@Composable
private fun CourbeBande(
    pts: List<Point>,
    debut: LocalDate,
    fin: LocalDate,
    basse: Double?,
    haute: Double?,
    couleur: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.fillMaxWidth().height(70.dp)) {
        if (pts.isEmpty()) return@Canvas
        val tout = pts.map { it.value } + listOfNotNull(basse, haute)
        val min = tout.min() * 0.95
        val max = maxOf(tout.max() * 1.05, min + 1)
        val jours = maxOf(ChronoUnit.DAYS.between(debut, fin).toFloat(), 1f)
        fun y(v: Double) = (size.height * (1 - (v - min) / (max - min))).toFloat()
        fun x(d: LocalDate) = ChronoUnit.DAYS.between(debut, d) / jours * size.width
        if (basse != null && haute != null) {
            drawRect(Acier.Vert.copy(alpha = 0.12f), Offset(0f, y(haute)), Size(size.width, y(basse) - y(haute)))
        }
        val o = pts.map { Offset(x(it.date), y(it.value)) }
        val ligne = Path().apply { o.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(ligne, couleur.copy(alpha = 0.8f), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
        o.forEach { drawCircle(couleur, 2.5.dp.toPx(), it) }
    }
}

// ---------------------------------------------------------------- Respiration

@Composable
internal fun TuileRespiration(s: SignauxNuit?, modifier: Modifier) {
    val r = s?.respiration
    Carte(modifier, accent = Acier.Glace, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.POUMONS, tx("Respiration la nuit", "Overnight breathing"), Acier.Glace, Modifier.weight(1f))
            r?.derniere?.let { Valeur(it.value.fr(1), "/min", taille = 20) }
        }
        if (r == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        if (r.nuits.isEmpty()) {
            Petit(
                tx("Pas de fréquence respiratoire dans Health Connect : l'appli de ta montre ne l'envoie peut-être pas.", "No breathing rate in Health Connect: your watch's app may not send it."),
                modifier = Modifier.padding(top = 10.dp), taille = 12,
            )
            return@Carte
        }
        val d = r.derniere
        val ecart = r.habituelle?.let { hab -> d?.let { it.value - hab } }
        Petit(
            when {
                d == null -> tx("Pas de mesure la nuit dernière.", "No reading last night.")
                ecart == null -> tx("Nuit dernière : ${d.value.fr(1)} respirations par minute.", "Last night: ${d.value.fr(1)} breaths per minute.")
                ecart >= 1.0 -> tx("Plus rapide que d'habitude (${signe(ecart, 1)}) : fatigue ou début d'infection ?", "Faster than usual (${signe(ecart, 1)}): tiredness or an infection starting?")
                else -> tx("Dans ta normale (${signe(ecart, 1)} par rapport à d'habitude).", "Within your normal (${signe(ecart, 1)} versus usual).")
            },
            if (ecart != null && ecart >= 1.0) Acier.Orange else Acier.Glace, Modifier.padding(top = 6.dp), taille = 12,
        )
        val n = r.nuits
        val debut = n.first().date
        val total = maxOf(ChronoUnit.DAYS.between(debut, n.last().date).toFloat(), 1f)
        MiniCourbe(n.map { ChronoUnit.DAYS.between(debut, it.date) / total }, n.map { it.value.toFloat() }, Acier.Glace, Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Petit(debut.court(), taille = 10, modifier = Modifier.weight(1f))
            r.habituelle?.let { Petit(tx("habituelle ${it.fr(1)}", "usual ${it.fr(1)}"), taille = 10, modifier = Modifier.weight(1f)) }
            Petit(n.last().date.court(), taille = 10)
        }
    }
}

@Composable
internal fun RespirationCompact(s: SignauxNuit?, modifier: Modifier) {
    val r = s?.respiration
    val d = r?.derniere
    val ecart = r?.habituelle?.let { hab -> d?.let { it.value - hab } }
    TuileCompacte(
        Picto.POUMONS, if (ecart != null && ecart >= 1.0) Acier.Orange else Acier.Glace, tx("Respiration", "Breathing"),
        d?.value?.fr(1) ?: "–", "/min",
        if (r == null) tx("calcul…", "calculating…")
        else if (r.nuits.isEmpty()) tx("pas de données", "no data")
        else if (ecart != null) tx("${signe(ecart, 1)} vs habitude", "${signe(ecart, 1)} vs usual")
        else tx("la nuit", "overnight"),
        modifier,
    ) {
        val n = r?.nuits.orEmpty()
        if (n.size >= 2) MiniCourbe(n.indices.map { it / (n.size - 1f) }, n.map { it.value.toFloat() }, Acier.Glace)
    }
}

// ---------------------------------------------------------------- Vigilance

/** Bandeau affiché dans la tuile Forme quand au moins 2 signaux de la nuit sont inhabituels. */
@Composable
internal fun BandeauVigilance(v: Vigilance?, modifier: Modifier = Modifier) {
    if (v == null || !v.alerte) return
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Acier.Orange.copy(alpha = 0.14f)).padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icone(Picto.THERMO, Acier.Orange, 18.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                tx("Tu couves peut-être quelque chose", "You may be coming down with something"),
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Acier.Orange),
            )
            v.anormaux.forEach { Petit("${it.nom} : ${it.detail}", Acier.TexteDoux, taille = 12) }
            Petit(tx("Journée tranquille conseillée, et surveille comment tu te sens.", "A quiet day is suggested, and keep an eye on how you feel."), taille = 11, modifier = Modifier.padding(top = 2.dp))
            if (!Reglages.REPOS) Text(
                tx("Activer le mode repos", "Turn on rest mode"),
                Modifier.padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(Acier.Orange.copy(alpha = 0.22f))
                    .clickable { Reglages.repos(true) }.padding(horizontal = 10.dp, vertical = 5.dp),
                style = TextStyle(fontSize = 12.sp, color = Acier.Texte),
            ) else Petit(tx("Mode repos actif ✓", "Rest mode on ✓"), Acier.Orange, Modifier.padding(top = 6.dp), taille = 11)
        }
    }
}

// ---------------------------------------------------------------- Calories

private fun kcal(v: Double): String = ((v / 10).roundToLong() * 10).milliers()

@Composable
internal fun TuileCalories(c: Calories?, modifier: Modifier) {
    Carte(modifier, accent = Acier.Orange, padding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.FLAMME, "Calories", Acier.Orange, Modifier.weight(1f))
            c?.depenseMoy?.let { Valeur(kcal(it), tx("kcal / jour", "kcal / day"), taille = 20) }
        }
        if (c == null) {
            Petit(tx("Calcul…", "Calculating…"), modifier = Modifier.padding(top = 10.dp))
            return@Carte
        }
        if (c.semaines.isEmpty()) {
            Petit(
                tx("Pas de calories dans Health Connect. Regarde l'écran Sources pour voir si l'appli de ta montre en envoie.", "No calories in Health Connect. Check the Sources screen to see whether your watch's app sends them."),
                modifier = Modifier.padding(top = 10.dp), taille = 12,
            )
            return@Carte
        }
        Petit(tx("Dépense moyenne par jour, semaine par semaine", "Average daily burn, week by week"), taille = 11, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        val fin = LocalDate.now()
        val debut = c.semaines.first().date
        Barres(c.semaines, debut, fin, couleur = Acier.Orange)
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Petit(debut.court(), taille = 10, modifier = Modifier.weight(1f))
            Petit(fin.court(), taille = 10)
        }
        val pente = c.penteKgSemaine
        if (pente != null) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Petit(tx("Tendance du poids", "Weight trend"), taille = 11)
                    Text(signe(pente, 2, tx(" kg/sem.", " kg/wk")), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Acier.Cyan))
                }
                Column(Modifier.weight(1f)) {
                    Petit(tx("Apport estimé", "Estimated intake"), taille = 11)
                    Text(
                        c.apportEstime?.let { "≈ ${kcal(it)} kcal" } ?: "–",
                        style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Acier.Texte),
                    )
                }
            }
            val bilanJour = pente / 7 * 7700
            Petit(
                when {
                    bilanJour < -50 -> tx("Déficit d'environ ${kcal(-bilanJour)} kcal par jour.", "Deficit of about ${kcal(-bilanJour)} kcal a day.")
                    bilanJour > 50 -> tx("Surplus d'environ ${kcal(bilanJour)} kcal par jour.", "Surplus of about ${kcal(bilanJour)} kcal a day.")
                    else -> tx("Apport et dépense sont à l'équilibre.", "Intake and burn are balanced.")
                } + tx(" Estimation sur 4 semaines (1 kg ≈ 7 700 kcal), à prendre comme un ordre de grandeur.", " 4-week estimate (1 kg ≈ 7,700 kcal), to take as a rough order of magnitude."),
                taille = 10, modifier = Modifier.padding(top = 6.dp),
            )
        } else {
            Petit(tx("Il faut quelques pesées sur 4 semaines pour estimer l'apport.", "A few weigh-ins over 4 weeks are needed to estimate intake."), taille = 11, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
internal fun CaloriesCompact(c: Calories?, modifier: Modifier) {
    TuileCompacte(
        Picto.FLAMME, Acier.Orange, "Calories",
        c?.depenseMoy?.let { kcal(it) } ?: "–", tx("kcal/j", "kcal/d"),
        if (c == null) tx("calcul…", "calculating…")
        else c.apportEstime?.let { tx("apport ≈ ${kcal(it)}", "intake ≈ ${kcal(it)}") }
            ?: if (c.semaines.isEmpty()) tx("pas de données", "no data") else tx("dépense moyenne", "average burn"),
        modifier,
    ) {
        if (c != null && c.semaines.isNotEmpty()) MiniBarres(c.semaines.takeLast(12).map { it.value.toFloat() }, Acier.Orange)
    }
}
