package fr.perso.sante.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.perso.sante.data.BilanSemaine
import fr.perso.sante.data.DaySummary
import fr.perso.sante.data.Forme
import fr.perso.sante.data.SuiviSommeil
import fr.perso.sante.data.Mesure
import fr.perso.sante.data.PointH
import fr.perso.sante.data.Records
import fr.perso.sante.data.SignauxNuit
import fr.perso.sante.data.ScoreNuit
import fr.perso.sante.data.Vue
import fr.perso.sante.data.Workout
import fr.perso.sante.ui.Pictogramme
import fr.perso.sante.ui.Reglages
import fr.perso.sante.ui.components.Anneau
import fr.perso.sante.ui.components.BarreSegments
import fr.perso.sante.ui.components.Carte
import fr.perso.sante.ui.components.EnTete
import fr.perso.sante.ui.components.GrilleTuiles
import fr.perso.sante.ui.components.Icone
import fr.perso.sante.ui.components.Jauge
import fr.perso.sante.ui.components.MiniCourbe
import fr.perso.sante.ui.components.TuileCompacte
import fr.perso.sante.ui.components.Petit
import fr.perso.sante.ui.components.Picto
import fr.perso.sante.ui.components.TitreTuile
import fr.perso.sante.ui.components.TuileDef
import fr.perso.sante.ui.components.Valeur
import fr.perso.sante.ui.entete
import fr.perso.sante.ui.estimationPoids
import fr.perso.sante.ui.fr
import fr.perso.sante.ui.heure
import fr.perso.sante.ui.heures
import fr.perso.sante.ui.jourRelatif
import fr.perso.sante.ui.milliers
import fr.perso.sante.ui.signe
import fr.perso.sante.ui.theme.Acier
import fr.perso.sante.ui.tx
import java.time.Instant
import java.time.LocalDate

@Composable
fun JourScreen(
    j: DaySummary,
    majA: Instant,
    bilan: BilanSemaine?,
    records: Records?,
    forme: Forme?,
    sommeil: SuiviSommeil?,
    signaux: SignauxNuit?,
    scores: Map<LocalDate, ScoreNuit>?,
    onTuile: (Mesure) -> Unit,
    onJour: (Mesure, Vue, LocalDate) -> Unit,
    onSeance: (Workout) -> Unit,
    onSynchro: () -> Unit,
    onReglages: () -> Unit,
    onAnnee: () -> Unit,
    onPesee: () -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            EnTete(LocalDate.now().entete(), tx("Aujourd'hui", "Today"), Modifier.weight(1f))
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, Acier.Bord, RoundedCornerShape(20.dp))
                    .clickable(onClick = onSynchro).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icone(Picto.SYNCHRO, Acier.Glace, 12.dp)
                Spacer(Modifier.width(6.dp))
                Petit(tx("Lu à ${majA.heure()}", "Read at ${majA.heure()}"), taille = 11)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Acier.Bord, RoundedCornerShape(16.dp))
                    .clickable(onClick = onReglages),
                contentAlignment = Alignment.Center,
            ) {
                Icone(Picto.REGLAGES, Acier.Glace, 16.dp)
            }
        }

        fr.perso.sante.ui.CarteApprentissage()

        GrilleTuiles(
            "jour",
            listOfNotNull(
                if (saisonBilan()) TuileDef(
                    "annee", tx("Bilan de l'année", "Year in review"), Picto.TROPHEE, Acier.Jaune, large = true,
                    compacte = { m -> AnneeCompact(m, onAnnee) },
                ) { m -> TuileAnnee(m, onAnnee) } else null,
                TuileDef(
                    "forme", tx("Forme du jour", "Daily readiness"), Picto.FORME, Acier.Vert, large = true,
                    compacte = { m -> FormeCompact(forme, signaux?.vigilance, m) },
                ) { m -> TuileForme(forme, signaux?.vigilance, m) },
                TuileDef(
                    "fc", tx("Fréquence cardiaque", "Heart rate"), Picto.COEUR, Acier.Coeur, large = true,
                    compacte = { m -> CoeurCompact(j, m) { onTuile(Mesure.FC) } },
                ) { m ->
                    TuileCoeur(j, m) { onTuile(Mesure.FC) }
                },
                TuileDef(
                    "vfc", if (signaux != null && signaux.vfc.nuits.isEmpty() && signaux.recup != null) tx("Récupération nocturne", "Overnight recovery") else tx("Statut VFC", "HRV status"), Picto.VFC, Acier.Vert, large = false,
                    compacte = { m -> VfcCompact(signaux, m) },
                ) { m -> TuileVfc(signaux, m) },
                TuileDef(
                    "respiration", tx("Respiration la nuit", "Overnight breathing"), Picto.POUMONS, Acier.Glace, large = false,
                    compacte = { m -> RespirationCompact(signaux, m) },
                ) { m -> TuileRespiration(signaux, m) },
                TuileDef(
                    "sommeil", tx("Nuit dernière", "Last night"), Picto.LUNE, Acier.Violet, large = true,
                    compacte = { m -> SommeilCompact(j, scores, m) { onTuile(Mesure.SOMMEIL) } },
                ) { m ->
                    TuileSommeil(j, scores, m) { onTuile(Mesure.SOMMEIL) }
                },
                TuileDef(
                    "suivi_sommeil", tx("Dette de sommeil", "Sleep debt"), Picto.LUNE, Acier.Violet, large = false,
                    compacte = { m -> SuiviSommeilCompact(sommeil, m) },
                ) { m -> TuileSuiviSommeil(sommeil, m) },
                TuileDef("pas", tx("Pas", "Steps"), Picto.PAS, Acier.Vert, large = false) { m ->
                    TuilePas(j, m) { onTuile(Mesure.PAS) }
                },
                TuileDef("intensite", tx("Intensité", "Intensity"), Picto.ECLAIR, Acier.Jaune, large = false) { m ->
                    TuileIntensite(j, m) { onTuile(Mesure.INTENSITE) }
                },
                TuileDef(
                    "charge", tx("Charge d'entraînement", "Training load"), Picto.CHARGE, Acier.Jaune, large = false,
                    compacte = { m -> ChargeCompact(forme?.charge, m) },
                ) { m -> TuileCharge(forme?.charge, m) },
                TuileDef("activite", tx("Activité", "Activity"), Picto.CHRONO, Acier.Orange, large = false) { m ->
                    TuileActivite(j, m) { onTuile(Mesure.ACTIVITE) }
                },
                TuileDef("poids", tx("Poids", "Weight"), Picto.BALANCE, Acier.Cyan, large = false) { m ->
                    TuilePoids(j, m, onPesee) { onTuile(Mesure.POIDS) }
                },
                TuileDef(
                    "journal", tx("Journal des habitudes", "Habit journal"), Picto.CRAYON, Acier.GlaceDouce, large = true,
                    compacte = { m -> JournalCompact(m) },
                ) { m -> TuileJournal(m) },
                TuileDef(
                    "bilan", tx("Bilan de la semaine", "Weekly review"), Picto.BILAN, Acier.Bleu, large = true,
                    compacte = { m -> BilanCompact(bilan, m) },
                ) { m ->
                    TuileBilan(bilan, m)
                },
                TuileDef(
                    "records", tx("Records et séries", "Records and streaks"), Picto.TROPHEE, Acier.Jaune, large = true,
                    compacte = { m -> RecordsCompact(records, m) { onJour(Mesure.PAS, Vue.MOIS, LocalDate.now()) } },
                ) { m ->
                    TuileRecords(
                        records, m,
                        onNuit = { d -> onJour(Mesure.SOMMEIL, Vue.JOUR, d) },
                        onPas = { d -> onJour(Mesure.PAS, Vue.JOUR, d) },
                        onFc = { d -> onJour(Mesure.FC, Vue.JOUR, d) },
                        onSeance = onSeance,
                        onSerie = { onJour(Mesure.PAS, Vue.MOIS, LocalDate.now()) },
                        onAnnee = onAnnee,
                    )
                },
            ),
        )
    }
}

// ---------------------------------------------------------------- Versions petites

@Composable
private fun CoeurCompact(j: DaySummary, modifier: Modifier, onClick: () -> Unit) {
    TuileCompacte(
        Picto.COEUR, Acier.Coeur, tx("Cœur ›", "Heart ›"),
        j.fcDerniere?.toString() ?: "–", "bpm",
        listOfNotNull(j.restingHr?.let { tx("repos $it", "resting $it") }, j.fcMaxJour?.let { tx("max $it", "max $it") }).joinToString(" · ").ifEmpty { null },
        modifier, onClick,
    ) {
        MiniCourbe(j.fcJour.map { it.heure / 24f }, j.fcJour.map { it.valeur }, Acier.Coeur)
    }
}

@Composable
private fun SommeilCompact(j: DaySummary, scores: Map<LocalDate, ScoreNuit>?, modifier: Modifier, onClick: () -> Unit) {
    val n = j.lastNight
    val sc = n?.let { scores?.get(it.end.atZone(java.time.ZoneId.systemDefault()).toLocalDate()) }
    if (n != null && sc != null) {
        // Avec un score : le score en grand, la durée en détail, et les scores des 14 dernières nuits.
        val recents = scores.orEmpty().values.sortedBy { it.date }.takeLast(14)
        TuileCompacte(
            Picto.LUNE, couleurScore(sc.score), tx("Nuit ›", "Night ›"),
            "${sc.score}", "/ 100",
            "${sc.libelle} · ${n.asleep.heures()}",
            modifier, onClick,
        ) {
            if (recents.size >= 2) MiniCourbe(recents.indices.map { it / (recents.size - 1f) }, recents.map { it.score.toFloat() }, Acier.Violet)
        }
        return
    }
    TuileCompacte(
        Picto.LUNE, Acier.Violet, tx("Nuit ›", "Night ›"),
        n?.asleep?.heures() ?: "–", null,
        when {
            n == null -> tx("pas de nuit", "no night")
            n.hasStages -> tx("profond ${n.deep.heures()}", "deep ${n.deep.heures()}")
            else -> "${n.start.heure()} → ${n.end.heure()}"
        },
        modifier, onClick,
    ) {
        if (n != null && n.hasStages) BarreSegments(
            listOf(
                n.deep.toMinutes().toFloat() to Acier.VioletProfond,
                n.light.toMinutes().toFloat() to Acier.Glace,
                n.rem.toMinutes().toFloat() to Acier.Violet,
                n.awake.toMinutes().toFloat() to Acier.Orange,
            ),
        )
    }
}

// ---------------------------------------------------------------- Activité et poids

/** « en pause (repos) » en mode repos, « adaptatif » si l'objectif suit tes dernières semaines. */
private fun mentionObjectif(adaptatif: Boolean): String? = when {
    Reglages.REPOS -> tx("en pause (repos)", "paused (rest)")
    adaptatif -> tx("adaptatif", "adaptive")
    else -> null
}

@Composable
private fun TuileActivite(j: DaySummary, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, accent = Acier.Orange, onClick = onClick) {
        TitreTuile(Picto.CHRONO, tx("Activité ›", "Activity ›"), Acier.Orange)
        val min = j.minutesActives
        Valeur(if (min < 60) "$min" else "${min / 60} h ${"%02d".format(min % 60)}", if (min < 60) "min" else null,
            modifier = Modifier.padding(top = 8.dp))
        Jauge(min.toFloat() / Reglages.OBJECTIF_ACTIVITE_MIN, Acier.Orange, Modifier.padding(top = 10.dp))
        Petit(
            tx("objectif ${Reglages.OBJECTIF_ACTIVITE_MIN} min", "goal ${Reglages.OBJECTIF_ACTIVITE_MIN} min") + (mentionObjectif(Reglages.ACTIVITE_ADAPTATIF)?.let { " · $it" } ?: ""),
            taille = 11, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun TuilePoids(j: DaySummary, modifier: Modifier, onPesee: () -> Unit, onClick: () -> Unit) {
    Carte(modifier, accent = Acier.Cyan, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.BALANCE, tx("Poids ›", "Weight ›"), Acier.Cyan, Modifier.weight(1f))
            BoutonPesee(onPesee)
        }
        val w = j.lastWeight
        if (w == null) {
            Petit(tx("Aucune pesée récente. Ajoute-la avec « + Pesée », ou vérifie que l'appli de ta balance envoie le poids à Health Connect.", "No recent weigh-in. Add one with \"+ Weigh-in\", or check that your scale's app sends weight to Health Connect."), modifier = Modifier.padding(top = 10.dp), taille = 11)
        } else {
            // En gros : la tendance lissée ; en petit : la dernière pesée.
            val tendance = j.poidsTendance ?: w.weightKg
            Valeur(tendance.fr(1), "kg", modifier = Modifier.padding(top = 8.dp))
            Petit(tx("tendance", "trend"), taille = 10)
            val rythme = j.poidsPenteSemaine
            if (rythme != null) {
                Petit(tx("${signe(rythme, 2)} kg / semaine", "${signe(rythme, 2)} kg / week"), Acier.Cyan, Modifier.padding(top = 6.dp))
            } else j.weightDelta30d?.let {
                Petit(tx("${signe(it, 1)} kg sur 30 j", "${signe(it, 1)} kg over 30 d"), Acier.Cyan, Modifier.padding(top = 6.dp))
            }
            Petit(
                listOfNotNull(tx("pesée ${w.weightKg.fr(1)} kg", "weigh-in ${w.weightKg.fr(1)} kg"), w.fatPercent?.let { tx("MG ${it.fr(1)} %", "BF ${it.fr(1)}%") }, w.time.jourRelatif()).joinToString(" · "),
                taille = 11, modifier = Modifier.padding(top = 2.dp),
            )
            Reglages.OBJECTIF_POIDS?.let { cible ->
                Petit(tx("objectif ${cible.fr(1)} kg", "goal ${cible.fr(1)} kg"), Acier.Cyan, Modifier.padding(top = 8.dp), taille = 11)
                Petit(estimationPoids(tendance, cible, rythme?.div(7) ?: j.weightDelta30d?.div(30)), taille = 10)
            }
        }
    }
}

// ---------------------------------------------------------------- Cœur

@Composable
private fun TuileCoeur(j: DaySummary, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, accent = Acier.Coeur, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.COEUR, tx("Fréquence cardiaque ›", "Heart rate ›"), Acier.Coeur, Modifier.weight(1f))
            j.fcDerniereA?.let { Petit(tx("à ${it.heure()}", "at ${it.heure()}"), taille = 11) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Valeur(j.fcDerniere?.toString() ?: "–", "bpm", taille = 40, modifier = Modifier.weight(1f))
            ChiffreFc(tx("Repos", "Resting"), j.restingHr, Acier.Glace)
            Spacer(Modifier.width(16.dp))
            ChiffreFc("Min", j.fcMinJour, Acier.TexteDoux)
            Spacer(Modifier.width(16.dp))
            ChiffreFc("Max", j.fcMaxJour, Acier.Coeur)
        }
        CourbeJour(j.fcJour, j.restingHr?.toFloat(), Modifier.padding(top = 10.dp))
        AxeHeures()
        val details = listOfNotNull(
            j.restingHrDelta7d?.let { tx("Repos ${signe(it, 0)} bpm sur 7 j", "Resting ${signe(it, 0)} bpm over 7 d") },
            j.hrvMs?.let { tx("VFC ${it.fr(0)} ms", "HRV ${it.fr(0)} ms") },
            j.spo2Percent?.let { "SpO2 ${it.fr(0)} %" },
        )
        if (details.isNotEmpty()) Petit(details.joinToString(" · "), modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ChiffreFc(nom: String, v: Long?, couleur: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v?.toString() ?: "–", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = couleur))
        Petit(nom, taille = 11)
    }
}

/** Courbe de FC sur 24 h, colorée du bleu (calme) au rouge (effort). */
@Composable
internal fun CourbeJour(points: List<PointH>, repos: Float?, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(90.dp)) {
        // Repères verticaux toutes les 6 h
        listOf(6f, 12f, 18f).forEach { h ->
            val x = h / 24f * size.width
            drawLine(Acier.Piste, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f)))
        }
        if (points.size < 2) return@Canvas
        val min = (points.minOf { it.valeur } - 5).coerceAtLeast(30f)
        val max = (points.maxOf { it.valeur } + 5).coerceAtLeast(min + 20)
        fun xy(p: PointH) = Offset(p.heure / 24f * size.width, size.height * (1 - (p.valeur - min) / (max - min)))
        repos?.let {
            val y = size.height * (1 - (it - min) / (max - min))
            drawLine(Acier.Glace.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
        // Une coupure dans la courbe quand la montre n'a rien mesuré pendant plus de 20 min
        val path = Path()
        points.forEachIndexed { i, p ->
            val o = xy(p)
            if (i == 0 || p.heure - points[i - 1].heure > 20f / 60f) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        val degrade = Brush.verticalGradient(
            0f to Acier.Coeur, 0.45f to Acier.Orange, 0.75f to Acier.Glace, 1f to Acier.BleuMoyen,
        )
        drawPath(path, degrade, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
        val dernier = xy(points.last())
        drawCircle(Acier.Coeur.copy(alpha = 0.25f), 8.dp.toPx(), dernier)
        drawCircle(Acier.Coeur, 4.dp.toPx(), dernier)
    }
}

@Composable
internal fun AxeHeures() {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        listOf("00", "06", "12", "18", "24").forEachIndexed { i, h ->
            Text(
                h, Modifier.weight(1f),
                style = TextStyle(
                    fontSize = 10.sp, color = Acier.Secondaire,
                    textAlign = when (i) { 0 -> TextAlign.Start; 4 -> TextAlign.End; else -> TextAlign.Center },
                ),
            )
        }
    }
}

// ---------------------------------------------------------------- Sommeil

/** Couleur d'un score de nuit : vert, bleu glace, orange ou rouge. */
internal fun couleurScore(s: Int): Color = when {
    s >= 90 -> Acier.Vert
    s >= 75 -> Acier.Glace
    s >= 50 -> Acier.Orange
    else -> Acier.Coeur
}

@Composable
private fun TuileSommeil(j: DaySummary, scores: Map<LocalDate, ScoreNuit>?, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, accent = Acier.Violet, onClick = onClick) {
        val n = j.lastNight
        val sc = n?.let { scores?.get(it.end.atZone(java.time.ZoneId.systemDefault()).toLocalDate()) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TitreTuile(Picto.LUNE, tx("Nuit dernière ›", "Last night ›"), Acier.Violet, Modifier.weight(1f))
            if (n != null) Petit("${n.start.heure()} → ${n.end.heure()}")
        }
        if (n == null) {
            Petit(tx("Pas de nuit enregistrée : synchro pas encore faite, ou l'appli de ta montre n'envoie pas le sommeil à Health Connect.", "No night recorded: not synced yet, or your watch's app doesn't send sleep to Health Connect."), modifier = Modifier.padding(top = 8.dp), taille = 11)
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Valeur(n.asleep.heures(), taille = 32)
                    if (sc != null) Text(
                        sc.libelle,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = couleurScore(sc.score)),
                    )
                }
                if (sc != null) Anneau(sc.score / 100f, couleurScore(sc.score), 64.dp, epaisseur = 6.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${sc.score}", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Light, color = Acier.Texte))
                        Petit("/ 100", taille = 9)
                    }
                }
            }
            if (n.hasStages) {
                BarreSegments(
                    listOf(
                        n.deep.toMinutes().toFloat() to Acier.VioletProfond,
                        n.light.toMinutes().toFloat() to Acier.Glace,
                        n.rem.toMinutes().toFloat() to Acier.Violet,
                        n.awake.toMinutes().toFloat() to Acier.Orange,
                    ),
                    modifier = Modifier.padding(top = 10.dp),
                )
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Phase(Acier.VioletProfond, tx("Profond", "Deep"), n.deep.heures())
                    Phase(Acier.Glace, tx("Léger", "Light"), n.light.heures())
                    Phase(Acier.Violet, tx("Paradoxal", "REM"), n.rem.heures())
                    Phase(Acier.Orange, tx("Éveil", "Awake"), "${n.awake.toMinutes()} min")
                }
            }
            if (sc != null) {
                Spacer(Modifier.height(12.dp))
                Critere(tx("Durée", "Duration"), sc.duree)
                Critere(tx("Phases", "Stages"), sc.phases)
                Critere(tx("Continuité", "Continuity"), sc.continuite)
                Critere(tx("Récupération", "Recovery"), sc.recuperation)
                Critere(tx("Régularité", "Regularity"), sc.regularite)
            }
        }
    }
}

/** Un critère du score de la nuit : nom, jauge et note sur 100. */
@Composable
private fun Critere(nom: String, note: Int?) {
    Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(nom, Modifier.width(96.dp), style = TextStyle(fontSize = 12.sp, color = Acier.TexteDoux))
        if (note == null) {
            Petit(tx("pas de données", "no data"), taille = 11, modifier = Modifier.weight(1f))
        } else {
            Jauge(note / 100f, couleurScore(note), Modifier.weight(1f))
            Text(
                "$note", Modifier.width(30.dp),
                style = TextStyle(fontSize = 12.sp, color = Acier.Texte, textAlign = TextAlign.End),
            )
        }
    }
}

@Composable
internal fun Phase(couleur: Color, nom: String, valeur: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(couleur))
            Spacer(Modifier.width(5.dp))
            Petit(nom, taille = 11)
        }
        Text(valeur, style = TextStyle(fontSize = 13.sp, color = Acier.Texte))
    }
}

// ---------------------------------------------------------------- Pas

@Composable
private fun TuilePas(j: DaySummary, modifier: Modifier, onClick: () -> Unit) {
    Carte(modifier, accent = Acier.Vert, onClick = onClick) {
        TitreTuile(Picto.PAS, tx("Pas ›", "Steps ›"), Acier.Vert)
        Anneau(
            j.steps.toFloat() / Reglages.OBJECTIF_PAS, Acier.Vert, 104.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(j.steps.milliers(), style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                Petit("/ ${Reglages.OBJECTIF_PAS.toLong().milliers()}", taille = 10)
            }
        }
        mentionObjectif(Reglages.PAS_ADAPTATIF)?.let {
            Petit(it, taille = 10, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
        }
        Spacer(Modifier.weight(1f))
        // Pas cumulés dans la journée
        Canvas(Modifier.fillMaxWidth().height(34.dp).padding(top = 8.dp)) {
            val pts = j.pasCumules
            drawLine(Acier.Piste, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (pts.size < 2) return@Canvas
            val max = maxOf(pts.maxOf { it.valeur }, 1f)
            val o = pts.map { Offset(it.heure / 24f * size.width, size.height * (1 - it.valeur / max)) }
            val ligne = Path().apply { o.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            val aire = Path().apply {
                addPath(ligne); lineTo(o.last().x, size.height); lineTo(o.first().x, size.height); close()
            }
            drawPath(aire, Acier.Vert.copy(alpha = 0.18f))
            drawPath(ligne, Acier.Vert, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            drawCircle(Acier.Vert, 3.5.dp.toPx(), o.last())
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Petit("00", taille = 10, modifier = Modifier.weight(1f))
            Petit("12", taille = 10, modifier = Modifier.weight(1f))
            Petit("24", taille = 10)
        }
    }
}

// ---------------------------------------------------------------- Intensité

@Composable
private fun TuileIntensite(j: DaySummary, modifier: Modifier, onClick: () -> Unit) {
    val total = j.minutesIntensives.sum()
    val aujourdHui = LocalDate.now().dayOfWeek.value - 1
    Carte(modifier, accent = Acier.Jaune, onClick = onClick) {
        TitreTuile(Picto.ECLAIR, tx("Intensité ›", "Intensity ›"), Acier.Jaune)
        Anneau(
            total.toFloat() / Reglages.OBJECTIF_MINUTES_INTENSIVES, Acier.Jaune, 104.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$total", style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Acier.Texte))
                Petit("/ ${Reglages.OBJECTIF_MINUTES_INTENSIVES} min", taille = 10)
            }
        }
        Spacer(Modifier.weight(1f))
        Petit(
            tx("+${j.minutesIntensives.getOrElse(aujourdHui) { 0 }} min aujourd'hui", "+${j.minutesIntensives.getOrElse(aujourdHui) { 0 }} min today"),
            taille = 11, modifier = Modifier.padding(top = 8.dp),
        )
        // Barres de lundi à dimanche
        val max = maxOf(j.minutesIntensives.maxOrNull() ?: 0, 30)
        Canvas(Modifier.fillMaxWidth().height(26.dp).padding(top = 4.dp)) {
            val pas = size.width / 7
            val l = pas * 0.5f
            j.minutesIntensives.forEachIndexed { i, m ->
                val h = (m.toFloat() / max * size.height).coerceAtLeast(2.dp.toPx())
                drawRoundRect(
                    when {
                        i == aujourdHui -> Acier.Jaune
                        i < aujourdHui -> Acier.Jaune.copy(alpha = 0.45f)
                        else -> Acier.Piste
                    },
                    topLeft = Offset(i * pas + (pas - l) / 2, size.height - h),
                    size = Size(l, h),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { i, jour ->
                Text(
                    jour, Modifier.weight(1f),
                    style = TextStyle(
                        fontSize = 10.sp, textAlign = TextAlign.Center,
                        color = if (i == aujourdHui) Acier.Jaune else Acier.Secondaire,
                    ),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Pastille (écran Séances)

@Composable
fun PastilleSport(p: Pictogramme) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF24406B), Color(0xFF16294A)))),
        contentAlignment = Alignment.Center,
    ) {
        Icone(
            when (p) {
                Pictogramme.COURSE -> Picto.COURSE
                Pictogramme.VELO -> Picto.VELO
                Pictogramme.MARCHE -> Picto.MARCHE
                Pictogramme.MUSCU -> Picto.MUSCU
                Pictogramme.NAGE -> Picto.NAGE
                Pictogramme.RAQUETTE -> Picto.RAQUETTE
                Pictogramme.FRACTIONNE -> Picto.ECLAIR
                Pictogramme.CARDIO -> Picto.COEUR
            },
            Acier.Glace, 22.dp,
        )
    }
}
