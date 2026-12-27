package fr.perso.sante.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import fr.perso.sante.ui.tx

/** Une valeur datée, pour les courbes. */
data class Point(val date: LocalDate, val value: Double) : java.io.Serializable

data class SleepNight(
    val start: Instant,
    val end: Instant,
    val deep: Duration,
    val light: Duration,
    val rem: Duration,
    val awake: Duration,
    /** Nombre de réveils (phases d'éveil) pendant la session. */
    val reveils: Int = 0,
) : java.io.Serializable {
    /** Temps endormi : la session moins les éveils. */
    val asleep: Duration get() = Duration.between(start, end).minus(awake)
    val hasStages: Boolean get() = !(deep.isZero && light.isZero && rem.isZero)
}

/** Une pesée Withings : le poids, plus la composition enregistrée au même moment. */
data class BodyMeasure(
    val time: Instant,
    val weightKg: Double,
    val fatPercent: Double? = null,
    val leanKg: Double? = null,
    val boneKg: Double? = null,
    val waterKg: Double? = null,
    val bmrKcal: Double? = null,
) : java.io.Serializable {
    val fatKg: Double? get() = fatPercent?.let { weightKg * it / 100.0 }
}

data class Workout(
    val type: Int,
    val title: String?,
    val start: Instant,
    val end: Instant,
    val distanceM: Double?,
    val avgHr: Long?,
    val maxHr: Long?,
    val calories: Double? = null,
    val pas: Long? = null,
    val source: String? = null,
    val tours: List<Tour> = emptyList(),
    val series: List<Serie> = emptyList(),
    val id: String? = null,
    val notes: String? = null,
) : java.io.Serializable {
    val duration: Duration get() = Duration.between(start, end)
}

/** Un tour (lap) enregistré par la montre. */
data class Tour(val debut: Instant, val fin: Instant, val distanceM: Double?) : java.io.Serializable {
    val duree: Duration get() = Duration.between(debut, fin)
}

/** Un segment de séance (série de renfo, intervalle…) avec ses répétitions éventuelles. */
data class Serie(val debut: Instant, val fin: Instant, val repetitions: Int) : java.io.Serializable {
    val duree: Duration get() = Duration.between(debut, fin)
}

/** Mesures fines d'une séance, lues seulement si l'autorisation facultative est accordée. */
data class ExtrasSeance(
    /** L'autorisation facultative (vitesse, dénivelé, puissance, tracé) est accordée. */
    val autorises: Boolean,
    /** Vitesse en m/s. */
    val vitesse: List<Pair<Instant, Double>> = emptyList(),
    /** Puissance en watts. */
    val puissance: List<Pair<Instant, Double>> = emptyList(),
    /** Cadence : pas/min à pied, tours/min à vélo. */
    val cadence: List<Pair<Instant, Double>> = emptyList(),
    val cadenceVelo: Boolean = false,
    val deniveleM: Double? = null,
    /** Tracé GPS : latitude, longitude, altitude (m) si connue. */
    val trace: List<Triple<Double, Double, Double?>> = emptyList(),
    /** Le tracé existe mais Health Connect demande ton accord pour cette séance. */
    val traceAAutoriser: Boolean = false,
) : java.io.Serializable

/** Chiffres agrégés d'une séance, gardés en mémoire une fois la séance figée. */
data class AggSeance(
    val distanceM: Double?,
    val fcMoy: Long?,
    val fcMax: Long?,
    val calories: Double?,
    val pas: Long?,
) : java.io.Serializable

/** Temps passé dans chacune des 5 zones cardiaques. */
data class HrZones(val zones: List<Duration>) : java.io.Serializable

/** Une valeur placée à une heure de la journée (0 à 24). */
data class PointH(val heure: Float, val valeur: Float) : java.io.Serializable

data class DaySummary(
    val fcJour: List<PointH>,
    val fcDerniere: Long?,
    val fcDerniereA: Instant?,
    val fcMinJour: Long?,
    val fcMaxJour: Long?,
    val pasCumules: List<PointH>,
    val distanceM: Double?,
    /** Minutes d'activité aujourd'hui (minutes avec des pas, plus les séances). */
    val minutesActives: Int,
    /** Minutes intensives de lundi à dimanche (modérées ×1, soutenues ×2, comme Garmin). */
    val minutesIntensives: List<Int>,
    val restingHr: Long?,
    val restingHrDelta7d: Double?,
    val hrvMs: Double?,
    val spo2Percent: Double?,
    val lastNight: SleepNight?,
    val steps: Long,
    val lastWorkout: Workout?,
    val lastWeight: BodyMeasure?,
    val weightDelta30d: Double?,
    /** Poids lissé (tendance) et son rythme en kg par semaine. */
    val poidsTendance: Double? = null,
    val poidsPenteSemaine: Double? = null,
) : java.io.Serializable

enum class Periode(val jours: Long, private val vf: String, private val ve: String) {
    SEMAINE(7, "Semaine", "Week"),
    MOIS(30, "Mois", "Month"),
    ANNEE(365, "Année", "Year"),
    ;

    val libelle: String get() = tx(vf, ve)
}

data class Trends(
    val periode: Periode,
    val weight: List<Point>,
    val fatPercent: List<Point>,
    val sleepHours: List<Point>,
    val restingHr: List<Point>,
    /** Composition Withings : masse maigre, masse grasse, eau et masse osseuse (kg). */
    val maigre: List<Point> = emptyList(),
    val grasseKg: List<Point> = emptyList(),
    val eau: List<Point> = emptyList(),
    val os: List<Point> = emptyList(),
    /** Poids lissé jour par jour (moyennes par semaine en vue Année). */
    val poidsLisse: List<Point> = emptyList(),
) : java.io.Serializable

data class WeekActivity(val weekStart: LocalDate, val steps: Long, val avgWeightKg: Double?) : java.io.Serializable

/** Une nuit et la FC au repos du lendemain. */
data class SleepVsHr(val sleepHours: Double, val restingHr: Double) : java.io.Serializable

/** Ce que Health Connect contient pour un type de donnée. */
data class SourceInfo(
    val nom: String,
    val jours: Long,
    val nombre: Int,
    val derniere: Instant?,
    val applis: List<String>,
) : java.io.Serializable

/** Une valeur sur la semaine écoulée et la semaine d'avant. */
data class Comparatif(val actuel: Double?, val avant: Double?) : java.io.Serializable

/** Bilan de la semaine précédente (lundi à dimanche) face à celle d'avant. */
data class BilanSemaine(
    val debut: LocalDate,
    val fin: LocalDate,
    val sommeilH: Comparatif,
    val pas: Comparatif,
    val seances: Comparatif,
    val intensives: Comparatif,
    val poids: Comparatif,
) : java.io.Serializable

/** Un record : la valeur et le jour où il a été établi. */
data class Exploit(val valeur: Double, val date: LocalDate) : java.io.Serializable

/** Records sur 12 mois et séries de jours avec l'objectif de pas atteint. */
data class Records(
    val meilleureNuitH: Exploit?,
    val maxPas: Exploit?,
    val fcReposMin: Exploit?,
    val plusLongueSeance: Workout?,
    val serieActuelle: Int,
    val meilleureSerie: Int,
    val finMeilleureSerie: LocalDate?,
) : java.io.Serializable

/** Ce qu'affiche le widget de l'écran d'accueil. */
data class WidgetDonnees(val pas: Long, val fcRepos: Long?, val nuitMin: Long?) : java.io.Serializable

/** Pas, activité et minutes intensives sur la période des Tendances. */
data class TendancesActivite(
    val periode: Periode,
    /** Pas par jour (moyennes par semaine en vue Année). */
    val pas: List<Point>,
    /** Minutes d'activité par jour (moyennes par semaine en vue Année). */
    val activite: List<Point>,
    /** Minutes intensives par jour. */
    val intensivesJour: List<Point>,
    /** Minutes intensives par semaine (date = lundi). */
    val intensivesSemaine: List<Point>,
    /** Jours où l'objectif de pas est atteint, et nombre de jours avec des pas. */
    val joursObjectifPas: Int,
    val joursAvecPas: Int,
) : java.io.Serializable

/** Détail du score de forme d'un jour. Chaque note est sur 100, null si la donnée manque. */
data class FormeJour(
    val date: LocalDate,
    val score: Int,
    val noteFc: Int?,
    val noteSommeil: Int?,
    val noteCharge: Int?,
    val fcRepos: Double?,
    val fcReference: Double?,
    val sommeilH: Double?,
    val profondMin: Long?,
    /** Charge lissée de la veille face à ta charge de fond (1 = habituel). */
    val chargeRatio: Double?,
) : java.io.Serializable

/** Charge d'entraînement : 7 derniers jours face à la moyenne hebdomadaire sur 4 semaines. */
data class Charge(
    /** Charge aiguë : moyenne lissée sur 7 jours, en minutes intensives par semaine. */
    val aigue: Int,
    /** Charge chronique : moyenne lissée sur 42 jours, en minutes intensives par semaine. */
    val chronique: Double,
    /** Aiguë ÷ chronique ; null si presque aucune minute intensive sur 6 semaines. */
    val ratio: Double?,
    /** Minutes intensives par jour sur 28 jours. */
    val parJour: List<Point>,
    /** Aiguë − chronique, en minutes par semaine. */
    val ecartSemaine: Double = 0.0,
    /** Effort conseillé aujourd'hui (minutes intensives), null si pas assez d'historique. */
    val effortMin: Int? = null,
    val effortMax: Int? = null,
    /** Minutes intensives déjà faites aujourd'hui. */
    val faitAujourdhui: Int = 0,
) : java.io.Serializable

data class Forme(
    val aujourdHui: FormeJour?,
    /** Score des 30 derniers jours. */
    val historique: List<Point>,
    val charge: Charge,
) : java.io.Serializable

/** Ce mois-ci face aux mêmes dates l'an dernier. */
data class ComparaisonAnnuelle(
    val debut: LocalDate,
    val fin: LocalDate,
    val pas: Comparatif,
    val sommeilH: Comparatif,
    val fcRepos: Comparatif,
    /** Minutes intensives par semaine. */
    val intensives: Comparatif,
    val poids: Comparatif,
) : java.io.Serializable

/** Baisse de la FC après la fin d'une séance (bpm). */
data class Recuperation(val fcFin: Long, val baisse1: Long?, val baisse2: Long?) : java.io.Serializable

/** Une séance vue pour la progression. */
data class PointSeance(
    val date: LocalDate,
    val fcMoy: Double?,
    val fcMax: Long?,
    val zones45Min: Double,
    val recup: Recuperation?,
) : java.io.Serializable

/** Progression sur 12 mois (séances de sport). */
data class Progression(
    val seances: List<PointSeance>,
    /** Minutes en zones 4 et 5 par mois (date = 1er du mois). */
    val zones45ParMois: List<Point>,
    val fcMaxObservee: Long?,
    val dateFcMax: LocalDate?,
) : java.io.Serializable

/** Une nuit pour la vue régularité : heures en « depuis midi la veille » (22 h 30 = 10,5). */
data class NuitBarre(val reveil: LocalDate, val coucher: Double, val lever: Double, val dureeH: Double) : java.io.Serializable

/** Dette de sommeil sur 14 jours (pondérée) et régularité sur 14 nuits. */
data class SuiviSommeil(
    val detteH: Double,
    val nuitsComptees: Int,
    /** Score sur 100, null s'il y a moins de 5 nuits. */
    val regularite: Int?,
    val ecartCoucherMin: Int?,
    val ecartLeverMin: Int?,
    val nuits: List<NuitBarre>,
    /** Dette calculée il y a 7 jours, pour la tendance. */
    val detteAvantH: Double? = null,
    /** Coach : heure de coucher conseillée ce soir et lever prévu demain (heures depuis midi). */
    val coucherConseille: Double? = null,
    val leverPrevu: Double? = null,
) : java.io.Serializable

/** Un critère de l'âge physiologique : [rajeunit] true s'il fait baisser l'âge, false s'il le fait monter, null s'il est neutre. */
data class CritereAge(val nom: String, val detail: String, val rajeunit: Boolean?) : java.io.Serializable

/** Âge physiologique estimé, et son évolution mois par mois (date = 1er du mois). */
data class AgePhysio(val age: Int, val criteres: List<CritereAge>, val parMois: List<Point>) : java.io.Serializable

/** Les indicateurs suivis par les tendances du moment ([cle] sert aux réglages). */
enum class Indicateur(val cle: String, private val vf: String, private val ve: String, val mesure: Mesure?) {
    FC_REPOS("fc", "FC au repos", "Resting HR", Mesure.FC),
    RECUP("recup", "VFC ou FC nocturne", "HRV or overnight HR", null),
    SOMMEIL("sommeil", "Durée de sommeil", "Sleep duration", Mesure.SOMMEIL),
    REGULARITE("regularite", "Régularité du sommeil", "Sleep regularity", null),
    PAS("pas", "Pas par jour", "Steps per day", Mesure.PAS),
    POIDS("poids", "Poids", "Weight", Mesure.POIDS),
    VO2("vo2", "VO2max", "VO2max", null),
    ;

    val nom: String get() = tx(vf, ve)
}

/**
 * Une tendance nette : la moyenne des 4 dernières semaines face à celle de la période de référence.
 * [positive] : true si c'est une bonne nouvelle, false sinon, null si neutre (poids sans objectif).
 * [semaines] : moyennes des 12 dernières semaines, la plus ancienne d'abord.
 */
data class TendanceMoment(
    val indicateur: Indicateur,
    val actuelle: Double,
    val reference: Double,
    val positive: Boolean?,
    val titre: String,
    val phrase: String,
    val semaines: List<Double?>,
    /** Écart rapporté au seuil, pour classer les tendances. */
    val force: Double,
    val hausse: Boolean,
) : java.io.Serializable

/** Un mois de récupération : moyennes de la FC au repos, du sommeil et de la VFC. */
data class MoisRecup(val mois: LocalDate, val fcRepos: Double?, val sommeilH: Double?, val vfc: Double?) : java.io.Serializable

/** Saison et récupération sur 12 mois, avec les moyennes de la période et le meilleur et le pire mois. */
data class SaisonRecup(
    val mois: List<MoisRecup>,
    val moyFc: Double?,
    val moySommeil: Double?,
    val moyVfc: Double?,
    val meilleur: MoisRecup?,
    val pire: MoisRecup?,
) : java.io.Serializable

/** Régularité du sommeil sur une période (écran Tendances). */
data class RegulariteSommeil(
    val periode: Periode,
    val score: Int?,
    val ecartCoucherMin: Int?,
    val ecartLeverMin: Int?,
    /** Heures en décimal depuis midi (11,5 = 23 h 30). */
    val coucherMoyen: Double?,
    val leverMoyen: Double?,
    val nuits: List<NuitBarre>,
    /** Score de régularité semaine par semaine (date = lundi). */
    val parSemaine: List<Point>,
) : java.io.Serializable

/**
 * VO2max estimée d'un mois (ml/kg/min).
 * [uth] : 15,3 × FC max ÷ FC au repos. [jackson] : âge, sexe, % de graisse (ou IMC) et activité.
 * [seances] : d'après la vitesse et la FC des marches et footings du mois (équations ACSM et réserve cardiaque).
 */
data class Vo2Mois(
    val date: LocalDate,
    val uth: Double?,
    val jackson: Double?,
    /** true si Jackson a utilisé le % de graisse, false s'il a utilisé l'IMC. */
    val parGraisse: Boolean = false,
    val seances: Double? = null,
    val nbSeances: Int = 0,
) : java.io.Serializable {
    /** Séances 50 %, Uth et Jackson 25 % chacune ; sans séance, moyenne d'Uth et de Jackson. */
    val valeur: Double get() {
        val formules = listOfNotNull(uth, jackson)
        return when {
            seances != null && formules.isNotEmpty() -> seances * 0.5 + formules.average() * 0.5
            seances != null -> seances
            else -> formules.average()
        }
    }
}

// ---------------------------------------------------------------- Poids lissé

/**
 * Tendance du poids : moyenne mobile exponentielle, 10 % par jour.
 * Quand il y a plusieurs jours sans pesée, la pesée suivante compte davantage (1 − 0,9^écart),
 * pour que la tendance ne traîne pas si tu te pèses peu souvent.
 */
fun tendancePoids(pesees: List<Point>, alpha: Double = 0.1): List<Point> {
    if (pesees.isEmpty()) return emptyList()
    val parJour = pesees.groupBy { it.date }.mapValues { (_, p) -> p.map { it.value }.average() }.toSortedMap()
    var t = parJour.getValue(parJour.firstKey())
    var precedent = parJour.firstKey()
    val res = mutableListOf<Point>()
    var d = parJour.firstKey()
    while (d <= parJour.lastKey()) {
        parJour[d]?.let { w ->
            val ecart = java.time.temporal.ChronoUnit.DAYS.between(precedent, d).coerceIn(1, 30).toInt()
            t += (1 - Math.pow(1 - alpha, ecart.toDouble())) * (w - t)
            precedent = d
        }
        res += Point(d, t)
        d = d.plusDays(1)
    }
    return res
}

/** Rythme de la tendance en kg par semaine, sur les [jours] derniers jours (au moins 7). */
fun penteSemaine(tendance: List<Point>, jours: Long = 28): Double? {
    val dernier = tendance.lastOrNull() ?: return null
    val avant = tendance.lastOrNull { it.date <= dernier.date.minusDays(jours) } ?: tendance.first()
    val n = java.time.temporal.ChronoUnit.DAYS.between(avant.date, dernier.date)
    if (n < 7) return null
    return (dernier.value - avant.value) / n * 7
}

// ---------------------------------------------------------------- Signaux de la nuit

enum class EtatVfc(private val vf: String, private val ve: String) {
    CALIBRAGE("Calibrage", "Calibrating"),
    EQUILIBRE("Équilibré", "Balanced"),
    DESEQUILIBRE("Déséquilibré", "Unbalanced"),
    BAS("Bas", "Low"),
    ;

    val libelle: String get() = tx(vf, ve)
}

/** VFC des nuits, moyenne des 7 dernières et plage habituelle (moyennes sur 7 nuits des 2 mois d'avant). */
data class StatutVfc(
    val nuits: List<Point>,
    val moyenne7: Double?,
    val plageBasse: Double?,
    val plageHaute: Double?,
    val etat: EtatVfc,
) : java.io.Serializable

/** Fréquence respiratoire moyenne de chaque nuit (respirations par minute). */
data class Respiration(val nuits: List<Point>, val derniere: Point?, val habituelle: Double?) : java.io.Serializable

/** [compte] : false pour un signal seulement indicatif (SpO2 au poignet), qui ne déclenche pas l'alerte. */
data class Signal(val nom: String, val detail: String, val anormal: Boolean, val compte: Boolean = true) : java.io.Serializable

/** Les signaux de la nuit face à ta normale : à partir de 2 anormaux (hors indicatifs), tu couves peut-être quelque chose. */
data class Vigilance(val signaux: List<Signal>) : java.io.Serializable {
    val anormaux: List<Signal> get() = signaux.filter { it.anormal }
    val alerte: Boolean get() = signaux.count { it.anormal && it.compte } >= 2
}

/** FC la plus basse d'une nuit (moyenne sur 10 min) et le moment où elle est atteinte. */
data class NuitFc(
    val date: LocalDate,
    val bas: Double,
    val heure: java.time.Instant,
    /** Position du point bas dans la nuit : 0 au coucher, 1 au réveil. */
    val fraction: Double,
) : java.io.Serializable

/**
 * Où en est l'appli dans l'apprentissage de ta normale (nouvel utilisateur ou nouvelle montre).
 * [joursFc] et [nuits] comptent les 30 derniers jours, [joursPas] les 28 derniers (plus de 1 000 pas),
 * [depuis] est la première FC au repos des 100 derniers jours.
 */
data class Demarrage(
    val joursFc: Int,
    val nuits: Int,
    val joursPas: Int,
    val depuis: LocalDate?,
) : java.io.Serializable {
    /** Jours écoulés depuis la première donnée. */
    fun anciennete(auj: LocalDate): Int =
        depuis?.let { java.time.temporal.ChronoUnit.DAYS.between(it, auj).toInt() + 1 } ?: 0

    /** Jours de normale déjà acquis, sur [JOURS_NORMALE]. */
    val acquis: Int get() = minOf(maxOf(joursFc, nuits), JOURS_NORMALE)

    val enApprentissage: Boolean get() = acquis < JOURS_NORMALE

    companion object {
        const val JOURS_NORMALE = 14
    }
}

enum class EtatFcNuit(private val vf: String, private val ve: String) {
    CALIBRAGE("Calibrage", "Calibrating"),
    BASSE("FC bien basse", "HR nicely low"),
    EQUILIBRE("FC équilibrée", "HR balanced"),
    HAUTE("FC plus haute que d'habitude", "HR higher than usual"),
    ELEVEE("FC élevée", "HR high"),
    ;

    val libelle: String get() = tx(vf, ve)
}

/** Récupération nocturne d'après la FC, utilisée quand la montre n'envoie pas de VFC. */
data class RecupNocturne(
    /** FC basse de chaque nuit, 30 dernières nuits. */
    val nuits: List<Point>,
    val derniere: NuitFc?,
    /** Plage habituelle : 10e et 90e centiles des 60 nuits d'avant. */
    val plageBasse: Double?,
    val plageHaute: Double?,
    val habituelle: Double?,
    val etat: EtatFcNuit,
) : java.io.Serializable

data class SignauxNuit(
    val vfc: StatutVfc,
    val respiration: Respiration,
    val vigilance: Vigilance,
    val recup: RecupNocturne? = null,
) : java.io.Serializable

// ---------------------------------------------------------------- Calories

/** Dépense par jour face à la tendance du poids, et l'apport qu'on peut en déduire. */
data class Calories(
    /** Dépense moyenne par jour, semaine par semaine (12 semaines). */
    val semaines: List<Point>,
    /** Dépense moyenne par jour sur 28 jours. */
    val depenseMoy: Double?,
    val penteKgSemaine: Double?,
    /** Dépense + variation de poids × 7 700 kcal/kg. */
    val apportEstime: Double?,
    val tendancePoids: List<Point>,
) : java.io.Serializable

// ---------------------------------------------------------------- Bilan de l'année

data class BilanAnnee(
    val annee: Int,
    val debut: LocalDate,
    val fin: LocalDate,
    val pasTotal: Long,
    val pasMoyen: Double?,
    val joursObjectif: Int,
    val joursAvecPas: Int,
    val meilleurJour: Exploit?,
    /** Pas moyens par jour, mois par mois. */
    val pasParMois: List<Point>,
    val km: Double?,
    val seances: List<Workout>,
    val sommeilMoyH: Double?,
    val meilleureNuit: Exploit?,
    val nuits: Int,
    val fcReposDebut: Double?,
    val fcReposFin: Double?,
    val fcReposMin: Exploit?,
    val poidsDebut: Double?,
    val poidsFin: Double?,
) : java.io.Serializable

// ---------------------------------------------------------------- Score de la nuit

/**
 * Qualité d'une nuit sur 100, et la note (0 à 100) de chaque critère.
 * Poids : durée 35, phases 25, continuité 15, récupération 15, régularité 10.
 * Un critère sans données vaut null et ne compte pas.
 */
data class ScoreNuit(
    val date: LocalDate,
    val score: Int,
    val duree: Int?,
    val phases: Int?,
    val continuite: Int?,
    val recuperation: Int?,
    val regularite: Int?,
) : java.io.Serializable {
    val libelle: String get() = when {
        score >= 90 -> tx("Excellent", "Excellent")
        score >= 75 -> tx("Bon", "Good")
        score >= 50 -> tx("Moyen", "Fair")
        else -> tx("Médiocre", "Poor")
    }
}
